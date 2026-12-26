#!/usr/bin/env bash
# Candidate-only build recipe derived from the audited Mesa 26.3.2 Android configuration.
# It does not alter VOID's production Gradle or CI workflow.
set -euo pipefail

TOOLS_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
: "${MESA_SOURCE_DIR:?Set MESA_SOURCE_DIR to the pinned Mesa source checkout}"
: "${ANDROID_ABI:?Set ANDROID_ABI to one supported NDK ABI}"

SOURCE_REPOSITORY="https://github.com/Vera-Firefly/Mesa26.3.2"
SOURCE_COMMIT="5952a76beeecdf2d1f0c2b5b99af5733645f5a00"
MESA_VERSION="26.3.2"
KGSL_PATCH_COMMIT="361d3b693107cb54553a844984e1ac4241503def"
NDK_VERSION="${ANDROID_NDK_VERSION:-29.0.14206865}"
ANDROID_API=29
NDK_HOME="${ANDROID_NDK_HOME:-${ANDROID_HOME:-}/ndk/$NDK_VERSION}"
WORK_ROOT="${WORK_ROOT:-${RUNNER_TEMP:-$PWD/.mesa-work}}"
OUTPUT_DIR="${OUTPUT_DIR:-$PWD/dist}"
BUILD_JOBS="${BUILD_JOBS:-$(nproc)}"

case "$ANDROID_ABI" in
  arm64-v8a|armeabi-v7a|x86|x86_64) ;;
  *) echo "Unsupported Android ABI: $ANDROID_ABI" >&2; exit 2 ;;
esac

actual_commit="$(git -C "$MESA_SOURCE_DIR" rev-parse HEAD)"
if ! git -C "$MESA_SOURCE_DIR" diff --quiet HEAD --; then
  echo "Mesa source checkout has tracked modifications; use a clean pinned checkout" >&2; exit 2
fi
if ! git -C "$MESA_SOURCE_DIR" merge-base --is-ancestor "$KGSL_PATCH_COMMIT" HEAD; then
  echo "Pinned KGSL patch commit is not an ancestor of the source checkout" >&2; exit 2
fi
if [[ "$actual_commit" != "$SOURCE_COMMIT" ]]; then
  echo "Mesa source pin mismatch: expected $SOURCE_COMMIT, got $actual_commit" >&2
  exit 2
fi
if [[ "$(tr -d '\r\n' < "$MESA_SOURCE_DIR/VERSION")" != "$MESA_VERSION" ]]; then
  echo "Mesa VERSION does not match $MESA_VERSION" >&2
  exit 2
fi
grep -q 'droid_open_device_kgsl' "$MESA_SOURCE_DIR/src/egl/drivers/dri2/platform_android.c"
grep -q 'KGSL_GPUOBJ_SYNC' "$MESA_SOURCE_DIR/src/freedreno/vulkan/msm_kgsl.h"
grep -q 'source_hash = fc68f9d0ba2ea63c9432a299e14fea09fad7a8a66e8039fcd7802ca59f77b4f5' "$MESA_SOURCE_DIR/subprojects/libdrm.wrap"

if [[ "$(meson --version)" != "1.10.2" ]]; then
  echo "Meson 1.10.2 required; found $(meson --version)" >&2; exit 2
fi
if [[ "$(ninja --version)" != "1.13.0" ]]; then
  echo "Ninja 1.13.0 required; found $(ninja --version)" >&2; exit 2
fi
python3 - <<'PY'
import sys
if sys.version_info[:2] != (3, 12):
    raise SystemExit(f"Python 3.12 required; found {sys.version.split()[0]}")
PY
if [[ ! -d "$NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64" || ! -f "$NDK_HOME/source.properties" ]]; then
  echo "Android NDK $NDK_VERSION not found at $NDK_HOME" >&2; exit 2
fi
ndk_revision="$(awk -F= '/Pkg.Revision/ {gsub(/[[:space:]]/, "", $2); print $2}' "$NDK_HOME/source.properties")"
if [[ "$ndk_revision" != "$NDK_VERSION" ]]; then
  echo "NDK revision mismatch: expected $NDK_VERSION, got $ndk_revision" >&2; exit 2
fi

if [[ "$ANDROID_ABI" == "arm64-v8a" ]]; then
  VULKAN_DRIVERS="freedreno"
else
  VULKAN_DRIVERS="[]"
fi

mkdir -p "$WORK_ROOT" "$OUTPUT_DIR"
ABI_WORK="$(mktemp -d "$WORK_ROOT/$ANDROID_ABI.XXXXXX")"
DRM_BUILD="$ABI_WORK/libdrm-build"
DRM_INSTALL="$ABI_WORK/libdrm-install"
MESA_BUILD="$ABI_WORK/mesa-build"
MESA_INSTALL="$ABI_WORK/mesa-install"
CROSS_FILE="$ABI_WORK/android.ini"

python3 "$TOOLS_DIR/android_cross.py" --abi "$ANDROID_ABI" --ndk "$NDK_HOME" --api "$ANDROID_API" --output "$CROSS_FILE"

(
  cd "$MESA_SOURCE_DIR"
  meson subprojects download libdrm
)
test -f "$MESA_SOURCE_DIR/subprojects/libdrm-2.4.133/xf86drm.c"

meson setup "$DRM_BUILD" "$MESA_SOURCE_DIR/subprojects/libdrm-2.4.133" \
  --cross-file "$CROSS_FILE" --prefix / --libdir lib \
  --buildtype release --default-library static --auto-features disabled \
  -Dtests=false -Dudev=false
meson compile -C "$DRM_BUILD" -j "$BUILD_JOBS"
meson install -C "$DRM_BUILD" --destdir "$DRM_INSTALL" --no-rebuild

export PKG_CONFIG_LIBDIR="$DRM_INSTALL/lib/pkgconfig"
export PKG_CONFIG_SYSROOT_DIR="$DRM_INSTALL"

meson setup "$MESA_BUILD" "$MESA_SOURCE_DIR" --cross-file "$CROSS_FILE" \
  --prefix / --libdir lib --buildtype release --wrap-mode nofallback \
  -Dplatforms=android -Dplatform-sdk-version="$ANDROID_API" \
  -Dandroid-stub=true -Dandroid-libbacktrace=disabled -Dandroid-strict=false \
  -Dgallium-drivers=zink,virgl,freedreno,softpipe \
  -Dvulkan-drivers="$VULKAN_DRIVERS" -Dfreedreno-kmds=kgsl \
  -Degl=enabled -Degl-lib-suffix=_mesa -Dgles1=enabled -Dgles2=enabled \
  -Dopengl=true -Dglx=disabled -Dgbm=disabled -Dllvm=disabled \
  -Dexpat=disabled -Dxmlconfig=disabled -Dzstd=disabled \
  -Dlmsensors=disabled -Dbuild-tests=false '-Dvideo-codecs=[]'
meson compile -C "$MESA_BUILD" -j "$BUILD_JOBS"
meson install -C "$MESA_BUILD" --destdir "$MESA_INSTALL" --no-rebuild --strip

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
python3 - "$MESA_SOURCE_DIR/subprojects/libdrm-2.4.133/xf86drm.c" "$LICENSE_DIR/libdrm-license.txt" <<'PY'
import sys
from pathlib import Path
source = Path(sys.argv[1]).read_text(encoding="utf-8")
Path(sys.argv[2]).write_text(source.split("#include", 1)[0], encoding="utf-8")
PY

python3 - "$MESA_INSTALL/share/void-mesa/build-info.json" "$ANDROID_ABI" "$VULKAN_DRIVERS" <<'PY'
import json, sys
from pathlib import Path
path, abi, vulkan = Path(sys.argv[1]), sys.argv[2], sys.argv[3]
options = [
    "-Dplatforms=android", "-Dplatform-sdk-version=29", "-Dandroid-stub=true",
    "-Dandroid-libbacktrace=disabled", "-Dandroid-strict=false",
    "-Dgallium-drivers=zink,virgl,freedreno,softpipe",
    f"-Dvulkan-drivers={vulkan}", "-Dfreedreno-kmds=kgsl", "-Degl=enabled",
    "-Degl-lib-suffix=_mesa", "-Dgles1=enabled", "-Dgles2=enabled",
    "-Dopengl=true", "-Dglx=disabled", "-Dgbm=disabled", "-Dllvm=disabled",
    "-Dexpat=disabled", "-Dxmlconfig=disabled", "-Dzstd=disabled",
    "-Dlmsensors=disabled", "-Dbuild-tests=false", "-Dvideo-codecs=[]"
]
info = {
    "source_repository": "https://github.com/Vera-Firefly/Mesa26.3.2",
    "source_revision": "5952a76beeecdf2d1f0c2b5b99af5733645f5a00",
    "kgsl_patch_commit": "361d3b693107cb54553a844984e1ac4241503def",
    "mesa_version": "26.3.2", "android_abi": abi,
    "ndk_version": "29.0.14206865", "android_api": 29,
    "meson_version": "1.10.2", "ninja_version": "1.13.0",
    "python_version": sys.version.split()[0],
    "libdrm_version": "2.4.133",
    "libdrm_sha256": "fc68f9d0ba2ea63c9432a299e14fea09fad7a8a66e8039fcd7802ca59f77b4f5",
    "meson_options": options
}
path.parent.mkdir(parents=True, exist_ok=True)
path.write_text(json.dumps(info, sort_keys=True, indent=2) + "\n", encoding="utf-8")
PY

version="$(tr -d '\r\n' < "$MESA_SOURCE_DIR/VERSION")"
artifact="$OUTPUT_DIR/mesa-$version-android-$ANDROID_ABI.tar.gz"
tar -czf "$artifact" -C "$MESA_INSTALL" .
sha256sum "$artifact"
echo "Candidate Mesa artifact: $artifact"
