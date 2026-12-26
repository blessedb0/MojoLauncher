#!/usr/bin/env bash
# Assemble and audit a candidate VOID Mesa AAR from one tarball per Android ABI.
set -euo pipefail
TOOLS_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
LOCK="$TOOLS_DIR/../SOURCE-CANDIDATE-LOCK.json"
ARTIFACT_DIR="${1:?Usage: package_mesa_aar_candidate.sh ARTIFACT_DIR OUTPUT_AAR}"
OUTPUT_AAR="${2:?Usage: package_mesa_aar_candidate.sh ARTIFACT_DIR OUTPUT_AAR}"
BASE_WORK_ROOT="${WORK_ROOT:-${RUNNER_TEMP:-${TMPDIR:-/tmp}}}"
mkdir -p "$BASE_WORK_ROOT" "$(dirname "$OUTPUT_AAR")"
WORK_ROOT="$(mktemp -d "$BASE_WORK_ROOT/void-mesa-package.XXXXXX")"
STAGE="$WORK_ROOT/stage"
EXTRACT="$WORK_ROOT/extracted"
LICENSES="$WORK_ROOT/licenses"
mkdir -p "$STAGE" "$EXTRACT" "$LICENSES"

ABIS=(armeabi-v7a arm64-v8a x86 x86_64)
for abi in "${ABIS[@]}"; do
  archive="$ARTIFACT_DIR/mesa-26.3.2-android-$abi.tar.gz"
  [[ -f "$archive" ]] || { echo "Missing ABI artifact: $archive" >&2; exit 2; }
  python3 - "$archive" <<'PY'
import sys, tarfile
from pathlib import PurePosixPath
with tarfile.open(sys.argv[1], "r:gz") as tf:
    for member in tf.getmembers():
        path = PurePosixPath(member.name)
        if path.is_absolute() or ".." in path.parts or "\\" in member.name or member.issym() or member.islnk() or member.isdev():
            raise SystemExit(f"unsafe tar member: {member.name}")
PY
  mkdir -p "$EXTRACT/$abi" "$STAGE/$abi"
  tar -xzf "$archive" -C "$EXTRACT/$abi"
  [[ -f "$EXTRACT/$abi/share/void-mesa/build-info.json" ]] || {
    echo "Missing build-info.json in $archive; refusing an unproven/mixed artifact" >&2; exit 2;
  }
  cp "$EXTRACT/$abi/lib/libEGL_mesa.so" "$STAGE/$abi/"
  cp "$EXTRACT/$abi/lib/libgallium_dri.so" "$STAGE/$abi/"
  if [[ "$abi" == "arm64-v8a" ]]; then
    cp "$EXTRACT/$abi/lib/libvulkan_freedreno.so" "$STAGE/$abi/"
  fi
done

BUILD_INFOS="$WORK_ROOT/build-info-by-abi.json"
python3 - "$LOCK" "$EXTRACT" "$BUILD_INFOS" <<'PY'
import json, sys
from pathlib import Path
lock=json.loads(Path(sys.argv[1]).read_text(encoding="utf-8"))
root=Path(sys.argv[2])
infos={}
for abi in ("armeabi-v7a","arm64-v8a","x86","x86_64"):
    info=json.loads((root/abi/"share/void-mesa/build-info.json").read_text(encoding="utf-8"))
    checks={
        "source_repository":lock["repository"],
        "source_revision":lock["source_revision"],
        "kgsl_patch_commit":lock["kgsl_android_patch_commit"],
        "mesa_version":lock["mesa_version"],
        "meson_version":lock["meson_version"],
        "ninja_version":lock["ninja_version"],
        "python_version":lock["python_version"],
        "ndk_version":lock["ndk_version"],
        "android_api":lock["android_api"],
        "libdrm_version":lock["libdrm"]["version"],
        "libdrm_sha256":lock["libdrm"]["sha256"],
    }
    for key,expected in checks.items():
        if info.get(key)!=expected:
            raise SystemExit(f"{abi}: {key} mismatch: expected {expected!r}, got {info.get(key)!r}")
    if info.get("android_abi")!=abi:
        raise SystemExit(f"{abi}: build-info ABI mismatch")
    if info.get("meson_options")!=lock["build_options_by_abi"][abi]:
        raise SystemExit(f"{abi}: Meson option list differs from pinned ABI recipe")
    infos[abi]=info
Path(sys.argv[3]).write_text(json.dumps(infos,sort_keys=True,indent=2)+"\n",encoding="utf-8")
PY

cp -a "$EXTRACT/arm64-v8a/share/licenses/mesa/." "$LICENSES/"
PROVENANCE="$WORK_ROOT/provenance.json"
python3 - "$LOCK" "$ARTIFACT_DIR" "$BUILD_INFOS" "$PROVENANCE" <<'PY'
import hashlib, json, sys
from pathlib import Path
lock=json.loads(Path(sys.argv[1]).read_text(encoding="utf-8"))
artifact_dir=Path(sys.argv[2])
build_infos=json.loads(Path(sys.argv[3]).read_text(encoding="utf-8"))
hashes={}
for abi in ("armeabi-v7a","arm64-v8a","x86","x86_64"):
    data=(artifact_dir/f"mesa-26.3.2-android-{abi}.tar.gz").read_bytes()
    hashes[abi]=hashlib.sha256(data).hexdigest()
provenance={
    "mesa_version":lock["mesa_version"],
    "source_revision":lock["source_revision"],
    "ndk_version":lock["ndk_version"],
    "android_api":lock["android_api"],
    "meson_options":lock["build_options_common"],
    "meson_options_by_abi":{abi:info["meson_options"] for abi,info in build_infos.items()},
    "source_repository":lock["repository"],
    "kgsl_patch_commit":lock["kgsl_android_patch_commit"],
    "meson_version":lock["meson_version"],
    "ninja_version":lock["ninja_version"],
    "python_version":lock["python_version"],
    "libdrm":lock["libdrm"],
    "abi_artifact_sha256":hashes
}
Path(sys.argv[4]).write_text(json.dumps(provenance,sort_keys=True,indent=2)+"\n",encoding="utf-8")
PY

args=("$STAGE" "$OUTPUT_AAR" --abi armeabi-v7a --abi arm64-v8a --abi x86 --abi x86_64 \
  --library libEGL_mesa.so --library libgallium_dri.so \
  --library-for arm64-v8a:libvulkan_freedreno.so --provenance "$PROVENANCE")
for f in "$LICENSES/license.rst" "$LICENSES/libdrm-license.txt" \
  "$LICENSES/licenses/MIT" "$LICENSES/licenses/Apache-2.0" \
  "$LICENSES/licenses/BSL-1.0" "$LICENSES/licenses/GPL-1.0-or-later" \
  "$LICENSES/licenses/GPL-2.0-only" "$LICENSES/licenses/SGI-B-2.0" \
  "$LICENSES/licenses/exceptions/Linux-Syscall-Note"; do
  [[ -f "$f" ]] || { echo "Missing license notice: $f" >&2; exit 2; }
  args+=(--license "$f")
done

python3 "$TOOLS_DIR/package_mesa_aar.py" "${args[@]}"
python3 "$TOOLS_DIR/inspect_mesa_aar.py" "$OUTPUT_AAR" \
  --require-abi armeabi-v7a --require-abi arm64-v8a --require-abi x86 --require-abi x86_64 \
  --require-library libEGL_mesa.so --require-library libgallium_dri.so \
  --require-library-for arm64-v8a:libvulkan_freedreno.so \
  --json "$OUTPUT_AAR.audit.json"
echo "Candidate AAR and audit: $OUTPUT_AAR"
