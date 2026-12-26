#!/usr/bin/env bash
# Package only artifacts produced by the pinned official Mesa Zink+Turnip build.
set -euo pipefail
TOOLS_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
LOCK="$TOOLS_DIR/../UPSTREAM-BUILD-LOCK.json"
ARTIFACT_DIR="${1:?Usage: package_mesa_android_upstream_aar.sh ARTIFACT_DIR OUTPUT_AAR}"
OUTPUT_AAR="${2:?Usage: package_mesa_android_upstream_aar.sh ARTIFACT_DIR OUTPUT_AAR}"
WORK_BASE="${RUNNER_TEMP:-${TMPDIR:-/tmp}}"
WORK="$(mktemp -d "$WORK_BASE/void-mesa-upstream-package.XXXXXX")"
trap 'rm -rf "$WORK"' EXIT
EXTRACT="$WORK/extract"
STAGE="$WORK/stage"
mkdir -p "$EXTRACT" "$STAGE"

python3 - "$LOCK" "$ARTIFACT_DIR" "$EXTRACT" "$STAGE" "$WORK/provenance.json" "$WORK/mesa-upstream-licenses.tar.gz" <<'PY'
import hashlib, json, sys, tarfile
from pathlib import Path, PurePosixPath

lock_path, artifact_dir, extract_dir, stage_dir, provenance_path, license_bundle = map(Path, sys.argv[1:])
lock=json.loads(lock_path.read_text(encoding="utf-8"))
abis=lock["abis"]
required_common=lock["expected_core_libraries"]["all"]
required_arm64=lock["expected_core_libraries"]["arm64-v8a"]
infos={}
archive_hashes={}

def validate_members(tf, archive):
    for member in tf.getmembers():
        p=PurePosixPath(member.name)
        if p.is_absolute() or ".." in p.parts or "\\" in member.name:
            raise SystemExit(f"{archive}: unsafe archive path {member.name!r}")
        if not (member.isfile() or member.isdir()):
            raise SystemExit(f"{archive}: unsupported tar member type {member.name!r}")

for abi in abis:
    archive=artifact_dir/f"mesa-upstream-{lock['mesa_version']}-android-{abi}.tar.gz"
    if not archive.is_file():
        raise SystemExit(f"Missing ABI artifact: {archive}")
    archive_hashes[abi]=hashlib.sha256(archive.read_bytes()).hexdigest()
    dest=extract_dir/abi
    dest.mkdir(parents=True,exist_ok=True)
    with tarfile.open(archive,"r:gz") as tf:
        validate_members(tf,archive)
        tf.extractall(dest, filter="data")
    info_path=dest/"share/void-mesa/build-info.json"
    if not info_path.is_file():
        raise SystemExit(f"{abi}: missing build-info.json")
    info=json.loads(info_path.read_text(encoding="utf-8"))
    expected={
        "strategy":"official-mesa-zink-turnip-kgsl",
        "source_repository":lock["source_repository"],
        "source_tag":lock["source_tag"],
        "source_tag_object":lock["source_tag_object"],
        "source_revision":lock["source_commit"],
        "mesa_version":lock["mesa_version"],
        "android_abi":abi,
        "ndk_version":lock["ndk_version"],
        "android_api":lock["android_api"],
        "meson_version":lock["meson_version"],
        "ninja_version":lock["ninja_version"],
        "python_version":lock["python_version"],
        "libdrm_version":lock["libdrm"]["version"],
        "libdrm_sha256":lock["libdrm"]["source_sha256"],
        "glslang_version":lock["glslang"]["version"] if abi=="arm64-v8a" else "not-required",
        "glslang_source_commit":lock["glslang"]["source_commit"] if abi=="arm64-v8a" else "not-required",
        "meson_options":lock["meson_options_by_abi"][abi],
    }
    if abi=="arm64-v8a":
        expected["vulkan_drivers"]="freedreno"
    else:
        expected["vulkan_drivers"]="[]"
    for key,value in expected.items():
        if info.get(key)!=value:
            raise SystemExit(f"{abi}: {key} mismatch: expected {value!r}, got {info.get(key)!r}")
    libdir=dest/"lib"
    names=list(required_common)+(required_arm64 if abi=="arm64-v8a" else [])
    for name in names:
        src=libdir/name
        if src.is_symlink() or not src.is_file():
            raise SystemExit(f"{abi}: missing regular library {src}")
        target=stage_dir/abi/name
        target.parent.mkdir(parents=True,exist_ok=True)
        target.write_bytes(src.read_bytes())
    infos[abi]=info

# Preserve the complete upstream license tree, including per-component license files.
arm64=extract_dir/"arm64-v8a"
license_root=arm64/"share/licenses/mesa"
license_file=license_root/"license.rst"
license_dir=license_root/"licenses"
libdrm_license=license_root/"libdrm-license.txt"
if not license_file.is_file() or not license_dir.is_dir() or not libdrm_license.is_file():
    raise SystemExit("Mesa license.rst, licenses/ tree, or libdrm MIT notice missing from arm64 artifact")
with tarfile.open(license_bundle,"w:gz") as tf:
    tf.add(license_file,arcname="mesa/docs/license.rst",recursive=False)
    tf.add(license_dir,arcname="mesa/licenses",recursive=True)
    tf.add(libdrm_license,arcname="libdrm/LICENSE.txt",recursive=False)

provenance={
    "strategy":lock["strategy"],
    "source_repository":lock["source_repository"],
    "source_tag":lock["source_tag"],
    "source_tag_object":lock["source_tag_object"],
    "mesa_version":lock["mesa_version"],
    "source_revision":lock["source_commit"],
    "ndk_version":lock["ndk_version"],
    "android_api":lock["android_api"],
    "meson_version":lock["meson_version"],
    "ninja_version":lock["ninja_version"],
    "python_version":lock["python_version"],
    "meson_options":{abi:infos[abi]["meson_options"] for abi in abis},
    "meson_options_by_abi":{abi:infos[abi]["meson_options"] for abi in abis},
    "vulkan_driver_by_abi":{abi:infos[abi]["vulkan_drivers"] for abi in abis},
    "abi_artifact_sha256":archive_hashes,
    "license_bundle_sha256":hashlib.sha256(license_bundle.read_bytes()).hexdigest(),
    "runtime_validation":"not_performed"
}
provenance_path.write_text(json.dumps(provenance,sort_keys=True,indent=2)+"\n",encoding="utf-8")
PY

LICENSE_ARGS=(--license "$WORK/mesa-upstream-licenses.tar.gz")
python3 "$TOOLS_DIR/package_mesa_aar.py" "$STAGE" "$OUTPUT_AAR" \
  --abi armeabi-v7a --abi arm64-v8a --abi x86 --abi x86_64 \
  --library libEGL_mesa.so --library libgallium_dri.so \
  --library-for arm64-v8a:libvulkan_freedreno.so \
  --provenance "$WORK/provenance.json" "${LICENSE_ARGS[@]}"

python3 "$TOOLS_DIR/inspect_mesa_aar.py" "$OUTPUT_AAR" \
  --require-abi armeabi-v7a --require-abi arm64-v8a --require-abi x86 --require-abi x86_64 \
  --require-library libEGL_mesa.so --require-library libgallium_dri.so --require-library libglapi.so \
  --require-library-for arm64-v8a:libvulkan_freedreno.so \
  --json "$OUTPUT_AAR.audit.json"
echo "Official Mesa candidate AAR: $OUTPUT_AAR"
