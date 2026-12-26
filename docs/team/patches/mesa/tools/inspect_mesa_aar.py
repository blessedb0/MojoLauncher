#!/usr/bin/env python3
"""Read-only structural inspection of an Android Mesa AAR and packaged ELF files."""
from __future__ import annotations
import argparse, hashlib, json, re, shutil, subprocess, sys, tempfile, zipfile
from collections import defaultdict
from pathlib import Path, PurePosixPath

ABI_MACHINES = {
    "arm64-v8a": ("AArch64",), "armeabi-v7a": ("ARM",),
    "x86": ("Intel 80386",), "x86_64": ("Advanced Micro Devices X86-64",),
}
ELF_MAGIC = b"\x7fELF"

def sha256(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()

def readelf_output(tool: str, args: list[str], path: Path) -> str:
    p = subprocess.run([tool, *args, str(path)], text=True, capture_output=True)
    if p.returncode:
        raise RuntimeError(p.stderr.strip() or f"{tool} failed with exit code {p.returncode}")
    return p.stdout

def inspect_elf(data: bytes, name: str, abi: str, tool: str) -> dict:
    if len(data) < 20 or not data.startswith(ELF_MAGIC):
        raise ValueError("file is not a valid ELF object (missing ELF magic/header)")
    with tempfile.NamedTemporaryFile(prefix="void-mesa-", suffix=".so") as tmp:
        tmp.write(data); tmp.flush(); path = Path(tmp.name)
        header = readelf_output(tool, ["-h"], path)
        dynamic = readelf_output(tool, ["-d"], path)
    m = re.search(r"^\s*Machine:\s*(.+)$", header, re.M)
    soname = re.search(r"\(SONAME\).*?\[(.*?)\]", dynamic)
    needed = re.findall(r"\(NEEDED\).*?\[(.*?)\]", dynamic)
    paths = re.findall(r"\((?:RPATH|RUNPATH)\).*?\[(.*?)\]", dynamic)
    machine = m.group(1).strip() if m else None
    return {"name":name,"abi":abi,"size":len(data),"sha256":sha256(data),
            "elf_machine":machine,"abi_machine_match":bool(machine and machine in ABI_MACHINES.get(abi,())),
            "soname":soname.group(1) if soname else None,"needed":needed,"rpath_runpath":paths}

def safe_archive_path(name: str) -> bool:
    p = PurePosixPath(name)
    return not p.is_absolute() and ".." not in p.parts and "\\" not in name

def parse_required_library_matrix(args: argparse.Namespace) -> tuple[list[str], dict[str, set[str]], list[str]]:
    global_libraries = set(args.require_library or ["libEGL_mesa.so"])
    per_abi = defaultdict(set)
    for spec in getattr(args, "require_library_for", []):
        if ":" not in spec:
            raise ValueError(f"invalid --require-library-for value {spec!r}; expected ABI:LIBRARY.so")
        abi, name = spec.split(":", 1)
        if abi not in ABI_MACHINES:
            raise ValueError(f"unsupported Android ABI in --require-library-for: {abi}")
        if PurePosixPath(name).name != name or not name.endswith(".so"):
            raise ValueError(f"invalid required library filename for {abi}: {name}")
        if args.require_abi and abi not in args.require_abi:
            raise ValueError(f"--require-library-for ABI {abi!r} was not declared with --require-abi")
        per_abi[abi].add(name)
    required_abis = sorted(set(args.require_abi) | set(per_abi))
    return sorted(global_libraries), per_abi, required_abis

def inspect_archive(args: argparse.Namespace) -> dict:
    aar=args.aar.resolve()
    if not aar.is_file(): raise FileNotFoundError(f"AAR does not exist: {aar}")
    tool=args.readelf or shutil.which("llvm-readelf") or shutil.which("readelf")
    if not tool: raise RuntimeError("llvm-readelf or readelf is required")
    required_libraries, required_for_abi, required_abis = parse_required_library_matrix(args)
    raw=aar.read_bytes()
    report={"archive":str(aar),"archive_size":len(raw),"archive_sha256":sha256(raw),"readelf":tool,
            "members":[],"metadata":{},"abis":{},"libraries":[],
            "required_libraries":required_libraries,"required_abis":required_abis,
            "required_libraries_by_abi":{},"missing_libraries":[],"missing_required_abis":[],
            "missing_libraries_by_abi":{},"errors":[]}
    try:
        with zipfile.ZipFile(aar) as zf:
            bad=zf.testzip()
            if bad: report["errors"].append(f"ZIP CRC failure in {bad}")
            infos=zf.infolist(); names=[x.filename for x in infos]; report["members"]=names
            seen=set()
            for name in names:
                if name in seen: report["errors"].append(f"duplicate ZIP member: {name}")
                seen.add(name)
                if not safe_archive_path(name): report["errors"].append(f"unsafe ZIP member path: {name}")
            for name in ("AndroidManifest.xml","META-INF/com/android/build/gradle/aar-metadata.properties"):
                if name in names: report["metadata"][name]=zf.read(name).decode("utf-8",errors="replace")
            report["metadata"]["license_files"]=[n for n in names if any(x in n.lower() for x in ("license","notice","copying"))]
            found=defaultdict(set); byabi=defaultdict(set)
            for item in infos:
                p=PurePosixPath(item.filename)
                if len(p.parts)!=3 or p.parts[0]!="jni" or p.suffix!=".so": continue
                abi,name=p.parts[1],p.name; byabi[abi].add(name); found[name].add(abi)
                try:
                    rec=inspect_elf(zf.read(item),name,abi,tool); rec["archive_path"]=item.filename
                    report["libraries"].append(rec)
                    if not rec["abi_machine_match"]: report["errors"].append(f"ELF machine mismatch: {item.filename}: {rec['elf_machine']}")
                except Exception as exc: report["errors"].append(f"{item.filename}: {exc}")
            report["abis"]={abi:sorted(names) for abi,names in sorted(byabi.items())}
            report["missing_libraries"]=sorted(n for n in required_libraries if n not in found)
            report["missing_required_abis"]=sorted(a for a in required_abis if a not in byabi)
            for abi in required_abis:
                required_for_abi_names=set(required_libraries) | required_for_abi.get(abi,set())
                report["required_libraries_by_abi"][abi]=sorted(required_for_abi_names)
                missing=sorted(n for n in required_for_abi_names if n not in byabi.get(abi,set()))
                if missing: report["missing_libraries_by_abi"][abi]=missing
    except (zipfile.BadZipFile,OSError,RuntimeError) as exc: report["errors"].append(str(exc))
    return report

def main() -> int:
    ap=argparse.ArgumentParser(description=__doc__); ap.add_argument("aar",type=Path)
    ap.add_argument("--readelf"); ap.add_argument("--require-abi",action="append",default=[])
    ap.add_argument("--require-library",action="append",default=[])
    ap.add_argument("--require-library-for",action="append",default=[],metavar="ABI:NAME.so",
                    help="require a library only for one ABI; repeat as needed")
    ap.add_argument("--json",dest="json_path",type=Path)
    args=ap.parse_args()
    try: report=inspect_archive(args)
    except (FileNotFoundError,RuntimeError,ValueError) as exc:
        print(f"ERROR: {exc}",file=sys.stderr); return 2
    out=json.dumps(report,indent=2,sort_keys=True); print(out)
    if args.json_path: args.json_path.write_text(out+"\n",encoding="utf-8")
    failed=bool(report["errors"] or report["missing_libraries"] or report["missing_required_abis"] or report["missing_libraries_by_abi"])
    print("Mesa AAR inspection: "+("FAILED" if failed else "structurally valid; runtime compatibility NOT established"),file=sys.stderr)
    return 1 if failed else 0

if __name__=="__main__": raise SystemExit(main())
