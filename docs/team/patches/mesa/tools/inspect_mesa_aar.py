#!/usr/bin/env python3
"""Read-only inspection of a Mesa Android AAR and its ELF shared libraries."""
from __future__ import annotations
import argparse, hashlib, json, re, shutil, subprocess, sys, tempfile, zipfile
from pathlib import Path, PurePosixPath

ABI_MACHINES = {
    "arm64-v8a": ("AArch64", "ARM aarch64"),
    "armeabi-v7a": ("ARM",),
    "x86": ("Intel 80386", "80386"),
    "x86_64": ("Advanced Micro Devices X86-64", "x86-64"),
}

def sha256(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()

def readelf_output(tool: str, args: list[str], path: Path) -> str:
    p = subprocess.run([tool, *args, str(path)], text=True, capture_output=True)
    if p.returncode:
        raise RuntimeError(p.stderr.strip() or f"{tool} failed")
    return p.stdout

def inspect_elf(data: bytes, name: str, abi: str, tool: str) -> dict:
    with tempfile.NamedTemporaryFile(prefix="void-mesa-", suffix=".so") as tmp:
        tmp.write(data); tmp.flush(); path = Path(tmp.name)
        header = readelf_output(tool, ["-h"], path)
        dynamic = readelf_output(tool, ["-d"], path)
    machine = re.search(r"^\s*Machine:\s*(.+)$", header, re.M)
    soname = re.search(r"\(SONAME\).*?\[(.*?)\]", dynamic)
    needed = re.findall(r"\(NEEDED\).*?\[(.*?)\]", dynamic)
    paths = re.findall(r"\((?:RPATH|RUNPATH)\).*?\[(.*?)\]", dynamic)
    machine_name = machine.group(1).strip() if machine else None
    expected = ABI_MACHINES.get(abi, ())
    return {
        "name": name, "abi": abi, "size": len(data), "sha256": sha256(data),
        "elf_machine": machine_name,
        "abi_machine_match": bool(machine_name and any(x.lower() in machine_name.lower() for x in expected)),
        "soname": soname.group(1) if soname else None,
        "needed": needed, "rpath_runpath": paths,
    }

def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("aar", type=Path)
    ap.add_argument("--readelf")
    ap.add_argument("--require-abi", action="append", default=[])
    ap.add_argument("--require-library", action="append", default=[])
    ap.add_argument("--json", dest="json_path", type=Path)
    args = ap.parse_args()
    aar = args.aar.resolve()
    if not aar.is_file(): ap.error(f"AAR does not exist: {aar}")
    tool = args.readelf or shutil.which("llvm-readelf") or shutil.which("readelf")
    if not tool:
        print("ERROR: llvm-readelf or readelf is required", file=sys.stderr); return 2
    required = args.require_library or ["libEGL_mesa.so"]
    report = {
        "archive": str(aar), "archive_size": aar.stat().st_size,
        "archive_sha256": sha256(aar.read_bytes()), "readelf": tool,
        "members": [], "abis": {}, "libraries": [],
        "missing_libraries": [], "missing_required_abis": [], "errors": [],
    }
    try:
        with zipfile.ZipFile(aar) as zf:
            bad = zf.testzip()
            if bad: raise RuntimeError(f"ZIP CRC failure in {bad}")
            report["members"] = zf.namelist()
            found: dict[str, set[str]] = {}
            for member in zf.infolist():
                p = PurePosixPath(member.filename)
                if p.suffix != ".so" or len(p.parts) < 3 or p.parts[0] != "jni":
                    continue
                abi, name = p.parts[1], p.name
                found.setdefault(name, set()).add(abi)
                try:
                    item = inspect_elf(zf.read(member), name, abi, tool)
                    item["archive_path"] = member.filename
                    report["libraries"].append(item)
                    report["abis"].setdefault(abi, []).append(name)
                    if not item["abi_machine_match"]:
                        report["errors"].append(f"ELF machine mismatch: {member.filename}: {item['elf_machine']}")
                except Exception as exc:
                    report["errors"].append(f"{member.filename}: {exc}")
            report["missing_libraries"] = [n for n in required if n not in found]
            report["missing_required_abis"] = [
                abi for abi in args.require_abi if not any(abi in abis for abis in found.values())
            ]
    except (zipfile.BadZipFile, OSError, RuntimeError) as exc:
        report["errors"].append(str(exc))
    output = json.dumps(report, indent=2, sort_keys=True)
    print(output)
    if args.json_path: args.json_path.write_text(output + "\n", encoding="utf-8")
    failed = bool(report["errors"] or report["missing_libraries"] or report["missing_required_abis"])
    print("Mesa AAR inspection: " + ("FAILED" if failed else "structurally valid; runtime compatibility NOT established"), file=sys.stderr)
    return 1 if failed else 0

if __name__ == "__main__":
    raise SystemExit(main())
