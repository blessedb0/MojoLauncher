#!/usr/bin/env bash
# Candidate-only build of official Mesa 26.3.2 for Zink + Turnip/KGSL.
# This does not modify the production Android workflow or Gradle dependencies.
set -euo pipefail

TOOLS_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
: "${MESA_SOURCE_DIR:?Set MESA_SOURCE_DIR to the official Mesa checkout}"
: "${ANDROID_ABI:?Set ANDROID_ABI to one supported NDK ABI}"

SOURCE_REPOSITORY="https://android.googlesource.com/platform/external/mesa3d"
SOURCE_TAG="upstream-mesa-26.3.2"
SOURCE_TAG_OBJECT="836d3e166a4ca671463fb12fd4d1370e68032863"
SOURCE_COMMIT="959338a325b2ef29977b68cd67fd34df39a97093"
MESA_VERSION="26.3.2"
GLSLANG_VERSION_REQUIRED="15.1.0"
GLSLANG_SOURCE_COMMIT_REQUIRED="1062752a891c95b2bfeed9e356562d88f9df84ac"
NDK_VERSION="${ANDROID_NDK_VERSION:-29.0.14206865}"
ANDROID_API=29
NDK_HOME="${NDK_HOME:-${ANDROID_NDK_HOME:-${ANDROID_HOME:-}/ndk/$NDK_VERSION}}"
WORK_ROOT="${WORK_ROOT:-${RUNNER_TEMP:-$PWD/.mesa-upstream-work}}"
OUTPUT_DIR="${OUTPUT_DIR:-$PWD/dist}"
BUILD_JOBS="${BUILD_JOBS:-$(nproc)}"

case "$ANDROID_ABI" in
  arm64-v8a|armeabi-v7a|x86|x86_64) ;;
  *) echo "Unsupported Android ABI: $ANDROID_ABI" >&2; exit 2 ;;
esac

if ! git -C "$MESA_SOURCE_DIR" remote -v | grep -Fq "$SOURCE_REPOSITORY"; then
  echo "Mesa checkout does not have the expected official remote $SOURCE_REPOSITORY" >&2
  exit 2
fi
actual_commit="$(git -C "$MESA_SOURCE_DIR" rev-parse HEAD)"
tag_commit="$(git -C "$MESA_SOURCE_DIR" rev-parse "refs/tags/$SOURCE_TAG^{commit}")"
tag_object="$(git -C "$MESA_SOURCE_DIR" rev-parse "refs/tags/$SOURCE_TAG")"
if [[ "$actual_commit" != "$SOURCE_COMMIT" || "$tag_commit" != "$SOURCE_COMMIT" || "$tag_object" != "$SOURCE_TAG_OBJECT" ]]; then
  echo "Official Mesa source pin mismatch: expected commit $SOURCE_COMMIT and tag object $SOURCE_TAG_OBJECT; HEAD=$actual_commit peeled-tag=$tag_commit tag-object=$tag_object" >&2
  exit 2
fi
if [[ -n "$(git -C "$MESA_SOURCE_DIR" status --porcelain)" ]]; then
  echo "Mesa source checkout is not clean; use a clean pinned checkout" >&2
  exit 2
fi
if [[ "$(tr -d '\r\n' < "$MESA_SOURCE_DIR/VERSION")" != "$MESA_VERSION" ]]; then
  echo "Mesa VERSION does not match $MESA_VERSION" >&2
  exit 2
fi

if [[ "$(meson --version)" != "1.10.2" ]]; then
  echo "Meson 1.10.2 required; found $(meson --version)" >&2; exit 2
fi
ninja_version="$(ninja --version)"
# The pinned PyPI Ninja release can append its Kitware jobserver build suffix.
if [[ "${ninja_version%%.git.*}" != "1.13.0" ]]; then
  echo "Ninja 1.13.0 required; found $ninja_version" >&2; exit 2
fi
python3 - <<'PY'
import sys
if sys.version_info[:2] != (3, 12):
    raise SystemExit(f"Python 3.12 required; found {sys.version.split()[0]}")
PY

GLSLANG_VERSION="${GLSLANG_VERSION:-not-required}"
GLSLANG_SOURCE_COMMIT="${GLSLANG_SOURCE_COMMIT:-not-required}"
if [[ "$ANDROID_ABI" == "arm64-v8a" ]]; then
  command -v glslangValidator >/dev/null || { echo "Pinned host glslangValidator is required for Turnip" >&2; exit 2; }
  if ! glslangValidator --version | grep -Fq "$GLSLANG_VERSION_REQUIRED"; then
    echo "glslang $GLSLANG_VERSION_REQUIRED required for Mesa Turnip; found:" >&2
    glslangValidator --version >&2 || true
    exit 2
  fi
  if [[ "${GLSLANG_SOURCE_COMMIT:-}" != "$GLSLANG_SOURCE_COMMIT_REQUIRED" ]]; then
    echo "glslang source pin mismatch: expected $GLSLANG_SOURCE_COMMIT_REQUIRED, got ${GLSLANG_SOURCE_COMMIT:-unset}" >&2
    exit 2
  fi
  GLSLANG_VERSION="$GLSLANG_VERSION_REQUIRED"
  GLSLANG_SOURCE_COMMIT="$GLSLANG_SOURCE_COMMIT_REQUIRED"
fi
if [[ ! -d "$NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64" || ! -f "$NDK_HOME/source.properties" ]]; then
  echo "Android NDK $NDK_VERSION not found at $NDK_HOME" >&2; exit 2
fi
ndk_revision="$(awk -F= '/Pkg.Revision/ {gsub(/[[:space:]]/, "", $2); print $2}' "$NDK_HOME/source.properties")"
if [[ "$ndk_revision" != "$NDK_VERSION" ]]; then
  echo "NDK revision mismatch: expected $NDK_VERSION, got $ndk_revision" >&2
  exit 2
fi

# Turnip/KGSL is only shipped for arm64 in this candidate. Other ABIs build
# Zink against their platform Vulkan loader, if available on the target device.
if [[ "$ANDROID_ABI" == "arm64-v8a" ]]; then
  VULKAN_DRIVERS="freedreno"
else
  VULKAN_DRIVERS="[]"
fi

mkdir -p "$WORK_ROOT" "$OUTPUT_DIR"
ABI_WORK="$(mktemp -d "$WORK_ROOT/$ANDROID_ABI.XXXXXX")"
MESA_BUILD="$ABI_WORK/mesa-build"
MESA_INSTALL="$ABI_WORK/mesa-install"
CROSS_FILE="$ABI_WORK/android.ini"

python3 "$TOOLS_DIR/android_cross.py" --abi "$ANDROID_ABI" --ndk "$NDK_HOME" --api "$ANDROID_API" --output "$CROSS_FILE"

# Build the exact libdrm wrap pinned by this official Mesa source as a static
# dependency. This keeps libdrm out of the runtime AAR and its linker namespace.
LIBDRM_WRAP="$MESA_SOURCE_DIR/subprojects/libdrm.wrap"
readarray -t LIBDRM_PIN < <(python3 - "$LIBDRM_WRAP" <<'PY'
import configparser, re, sys
from pathlib import Path
p=Path(sys.argv[1])
cfg=configparser.ConfigParser()
if not cfg.read(p):
    raise SystemExit(f"Cannot read Mesa libdrm wrap: {p}")
section=cfg["wrap-file"]
filename=section.get("source_filename", "")
match=re.fullmatch(r"libdrm-(\d+\.\d+\.\d+)\.tar\.(?:xz|gz|bz2)", filename)
if not match:
    raise SystemExit(f"Unexpected libdrm source filename in {p}: {filename!r}")
print(section.get("directory", ""))
print(match.group(1))
print(section.get("source_hash", ""))
PY
)
LIBDRM_DIRECTORY="${LIBDRM_PIN[0]}"
LIBDRM_VERSION="${LIBDRM_PIN[1]}"
LIBDRM_SHA256="${LIBDRM_PIN[2]}"
if [[ "$LIBDRM_VERSION" != "2.4.133" || "$LIBDRM_SHA256" != "fc68f9d0ba2ea63c9432a299e14fea09fad7a8a66e8039fcd7802ca59f77b4f5" ]]; then
  echo "Official Mesa libdrm wrap pin mismatch: version=$LIBDRM_VERSION sha256=$LIBDRM_SHA256" >&2
  exit 2
fi
test -f "$MESA_SOURCE_DIR/meson.build"
meson subprojects download --sourcedir "$MESA_SOURCE_DIR" --types file
LIBDRM_SOURCE="$MESA_SOURCE_DIR/subprojects/$LIBDRM_DIRECTORY"
test -f "$LIBDRM_SOURCE/meson.build"

DRM_BUILD="$ABI_WORK/libdrm-build"
DRM_INSTALL="$ABI_WORK/libdrm-install"
meson setup "$DRM_BUILD" "$LIBDRM_SOURCE" \
  --cross-file "$CROSS_FILE" --prefix / --libdir lib \
  --buildtype release --default-library static --auto-features disabled \
  -Dtests=false -Dudev=false
meson compile -C "$DRM_BUILD" -j "$BUILD_JOBS"
meson install -C "$DRM_BUILD" --destdir "$DRM_INSTALL" --no-rebuild

# Expose only the freshly cross-built target libdrm to Mesa's dependency lookup.
export PKG_CONFIG_LIBDIR="$DRM_INSTALL/lib/pkgconfig:$DRM_INSTALL/share/pkgconfig"
export PKG_CONFIG_PATH="$PKG_CONFIG_LIBDIR"
export PKG_CONFIG_SYSROOT_DIR="$DRM_INSTALL"
test -f "$DRM_INSTALL/lib/pkgconfig/libdrm.pc"

# Official Mesa documents KGSL through Turnip and recommends Zink for GL.
# Do not enable Gallium 'freedreno': upstream explicitly does not support KGSL.
MESON_OPTIONS=(
  -Dplatforms=android
  -Dplatform-sdk-version="$ANDROID_API"
  -Dandroid-stub=true
  -Dandroid-libbacktrace=disabled
  -Dandroid-strict=false
  -Dgallium-drivers=zink
  "-Dvulkan-drivers=$VULKAN_DRIVERS"
  -Dfreedreno-kmds=kgsl
  -Degl=enabled
  -Degl-lib-suffix=_mesa
  -Dgles1=enabled
  -Dgles2=enabled
  -Dopengl=true
  -Dglx=disabled
  -Dgbm=disabled
  -Dllvm=disabled
  -Dexpat=disabled
  -Dxmlconfig=disabled
  -Dzstd=disabled
  -Dlmsensors=disabled
  -Dbuild-tests=false
  '-Dvideo-codecs=[]'
)

meson setup "$MESA_BUILD" "$MESA_SOURCE_DIR" \
  --cross-file "$CROSS_FILE" --prefix / --libdir lib \
  --buildtype release --wrap-mode=default "${MESON_OPTIONS[@]}"
meson compile -C "$MESA_BUILD" -j "$BUILD_JOBS"
meson install -C "$MESA_BUILD" --destdir "$MESA_INSTALL" --no-rebuild --strip

# These names are the launcher's EGL and Gallium DRI loader contract.
test -f "$MESA_INSTALL/lib/libEGL_mesa.so"
test -f "$MESA_INSTALL/lib/libgallium_dri.so"
if [[ "$ANDROID_ABI" == "arm64-v8a" ]]; then
  test -f "$MESA_INSTALL/lib/libvulkan_freedreno.so"
else
  test ! -f "$MESA_INSTALL/lib/libvulkan_freedreno.so"
fi

LICENSE_DIR="$MESA_INSTALL/share/licenses/mesa"
mkdir -p "$LICENSE_DIR"
cp "$MESA_SOURCE_DIR/docs/license.rst" "$LICENSE_DIR/"
cp -a "$MESA_SOURCE_DIR/licenses" "$LICENSE_DIR/"
# libdrm is statically linked, but its MIT copyright/license notice must remain
# in the AAR's license bundle even though no libdrm shared object is shipped.
python3 - "$LIBDRM_SOURCE/xf86drm.c" "$LICENSE_DIR/libdrm-license.txt" <<'PY'
import sys
from pathlib import Path
source = Path(sys.argv[1]).read_text(encoding="utf-8")
header = source.split("#include", 1)[0]
if "Permission is hereby granted" not in header and "MIT" not in header:
    raise SystemExit("Could not identify libdrm's MIT notice in xf86drm.c")
Path(sys.argv[2]).write_text(header, encoding="utf-8")
PY

python3 - "$MESA_INSTALL/share/void-mesa/build-info.json" "$ANDROID_ABI" "$VULKAN_DRIVERS" "${MESON_OPTIONS[@]}" <<'PY'
import json, os, sys
from pathlib import Path
path, abi, vulkan, *options = sys.argv[1:]
info = {
    "strategy": "official-mesa-zink-turnip-kgsl",
    "source_repository": "https://android.googlesource.com/platform/external/mesa3d",
    "source_tag": "upstream-mesa-26.3.2",
    "source_tag_object": "836d3e166a4ca671463fb12fd4d1370e68032863",
    "source_revision": "959338a325b2ef29977b68cd67fd34df39a97093",
    "mesa_version": "26.3.2",
    "android_abi": abi,
    "vulkan_drivers": vulkan,
    "ndk_version": "29.0.14206865",
    "android_api": 29,
    "meson_version": "1.10.2",
    "ninja_version": "1.13.0",
    "python_version": ".".join(map(str, sys.version_info[:2])),
    "python_full_version": sys.version.split()[0],
    "libdrm_version": "2.4.133",
    "libdrm_sha256": "fc68f9d0ba2ea63c9432a299e14fea09fad7a8a66e8039fcd7802ca59f77b4f5",
    "glslang_version": os.environ.get("GLSLANG_VERSION", "not-required"),
    "glslang_source_commit": os.environ.get("GLSLANG_SOURCE_COMMIT", "not-required"),
    "meson_options": options,
    "vulkan_loader_contract": "MojoExec direct library override; no ICD JSON required for this custom path"
}
path = Path(path)
path.parent.mkdir(parents=True, exist_ok=True)
path.write_text(json.dumps(info, sort_keys=True, indent=2) + "\n", encoding="utf-8")
PY

artifact="$OUTPUT_DIR/mesa-upstream-$MESA_VERSION-android-$ANDROID_ABI.tar.gz"
tar -czf "$artifact" -C "$MESA_INSTALL" .
sha256sum "$artifact"
echo "Official Mesa candidate artifact: $artifact"
