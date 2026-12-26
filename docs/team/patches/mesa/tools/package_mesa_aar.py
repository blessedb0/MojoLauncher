#!/usr/bin/env python3
"""Build a deterministic Mesa AAR from audited Android ELF libraries."""
from __future__ import annotations
import argparse, hashlib, io, json, re, sys, zipfile
from pathlib import Path, PurePosixPath
from inspect_mesa_aar import ABI_MACHINES, inspect_elf, sha256

AAR_METADATA = ("aarFormatVersion=1.0\naarMetadataVersion=1.0\nminCompileSdk=1\nminCompileSdkExtension=0\nminAndroidGradlePluginVersion=1.0.0\n").encode()
PACKAGE_RE = re.compile(r"[A-Za-z_][A-Za-z0-9_]*(?:\.[A-Za-z_][A-Za-z0-9_]*)+")

def zip_write(zf, name, data):
    info = zipfile.ZipInfo(name, date_time=(1980, 1, 1, 0, 0, 0))
    info.compress_type = zipfile.ZIP_DEFLATED
    info.create_system = 3
    info.external_attr = 0o100644 << 16
    info.flag_bits |= 0x800
    zf.writestr(info, data, compress_type=zipfile.ZIP_DEFLATED, compresslevel=9)

def empty_classes_jar():
    output = io.BytesIO()
    with zipfile.ZipFile(output, "w") as jar:
        zip_write(jar, "META-INF/MANIFEST.MF", b"Manifest-Version: 1.0\n\n")
    return output.getvalue()

def parse_library_matrix(abis, common_libraries, per_abi_specs):
    if not abis:
        raise ValueError("at least one --abi is required")
    selected = sorted(set(abis))
    for abi in selected:
        if abi not in ABI_MACHINES:
            raise ValueError(f"unsupported Android ABI: {abi}")
    matrix = {abi: set(common_libraries) for abi in selected}
    for spec in per_abi_specs:
        if ":" not in spec:
            raise ValueError(f"invalid --library-for value {spec!r}; expected ABI:LIBRARY.so")
        abi, name = spec.split(":", 1)
        if abi not in selected:
            raise ValueError(f"--library-for ABI {abi!r} was not declared with --abi")
        matrix[abi].add(name)
    for abi, names in matrix.items():
        if not names:
            raise ValueError(f"no required libraries declared for ABI {abi}")
        for name in names:
            if PurePosixPath(name).name != name or not name.endswith(".so"):
                raise ValueError(f"invalid library filename for {abi}: {name}")
    return {abi: sorted(names) for abi, names in matrix.items()}

def build(args):
    root = args.input_dir.resolve()
    if not root.is_dir():
        raise ValueError(f"input directory does not exist: {root}")
    if not args.license:
        raise ValueError("at least one --license file is required")
    if not PACKAGE_RE.fullmatch(args.package_name):
        raise ValueError(f"invalid Android package name: {args.package_name}")
    if not args.provenance.is_file():
        raise ValueError("a build provenance JSON file is required")

    matrix = parse_library_matrix(args.abi, args.library, getattr(args, "library_for", []))
    provenance = json.loads(args.provenance.read_bytes())
    required = ("mesa_version", "source_revision", "ndk_version", "android_api", "meson_options")
    missing = [key for key in required if key not in provenance]
    if missing:
        raise ValueError(f"provenance JSON missing required fields: {', '.join(missing)}")

    libraries = []
    for abi, names in matrix.items():
        for name in names:
            source = root / abi / name
            if source.is_symlink() or not source.is_file():
                raise ValueError(f"missing regular library file: {source}")
            data = source.read_bytes()
            record = inspect_elf(data, name, abi, args.readelf)
            if not record["abi_machine_match"]:
                raise ValueError(f"ELF machine mismatch for {source}: {record['elf_machine']}")
            record["source_path"] = f"{abi}/{name}"
            libraries.append((f"jni/{abi}/{name}", data, record))

    license_entries, seen = [], set()
    for path in args.license:
        path = path.resolve()
        if not path.is_file():
            raise ValueError(f"license file does not exist: {path}")
        if path.name in seen:
            raise ValueError(f"duplicate license filename: {path.name}")
        seen.add(path.name)
        license_entries.append((f"META-INF/LICENSES/{path.name}", path.read_bytes()))

    manifest = (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<manifest xmlns:android="http://schemas.android.com/apk/res/android" '
        f'package="{args.package_name}"/>\n'
    ).encode()
    audit = {
        "format": 1,
        "mesa_version": provenance["mesa_version"],
        "source_revision": provenance["source_revision"],
        "ndk_version": provenance["ndk_version"],
        "android_api": provenance["android_api"],
        "meson_options": provenance["meson_options"],
        "library_matrix": matrix,
        "libraries": [record for _, _, record in libraries],
        "licenses": [{"path": name, "sha256": sha256(data)} for name, data in license_entries],
        "provenance": provenance,
    }
    output = args.output.resolve()
    output.parent.mkdir(parents=True, exist_ok=True)
    entries = [
        ("AndroidManifest.xml", manifest),
        ("classes.jar", empty_classes_jar()),
        ("META-INF/com/android/build/gradle/aar-metadata.properties", AAR_METADATA),
        ("R.txt", b""),
        ("META-INF/void-mesa-build.json", (json.dumps(audit, sort_keys=True, indent=2) + "\n").encode()),
    ]
    entries.extend((name, data) for name, data, _ in libraries)
    entries.extend(license_entries)
    with zipfile.ZipFile(output, "w") as zf:
        for name, data in sorted(entries, key=lambda item: item[0]):
            zip_write(zf, name, data)

    return {
        "output": str(output),
        "size": output.stat().st_size,
        "sha256": hashlib.sha256(output.read_bytes()).hexdigest(),
        "library_matrix": matrix,
        "license_files": [name for name, _ in license_entries],
    }

def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("input_dir", type=Path, help="directory containing <abi>/<library>.so files")
    ap.add_argument("output", type=Path)
    ap.add_argument("--abi", action="append", default=[], help="target Android ABI; repeat per ABI")
    ap.add_argument("--library", action="append", default=[], help="library required in every selected ABI")
    ap.add_argument("--library-for", action="append", default=[], metavar="ABI:NAME.so",
                    help="library required only for one selected ABI; repeat as needed")
    ap.add_argument("--license", action="append", type=Path, default=[])
    ap.add_argument("--provenance", required=True, type=Path)
    ap.add_argument("--package-name", default="git.artdeell.voidmesa")
    ap.add_argument("--readelf", default="readelf")
    args = ap.parse_args()
    try:
        result = build(args)
    except (OSError, ValueError, RuntimeError, json.JSONDecodeError) as exc:
        print(f"ERROR: {exc}", file=sys.stderr)
        return 1
    print(json.dumps(result, indent=2, sort_keys=True))
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
