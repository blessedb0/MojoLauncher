#!/usr/bin/env python3
"""Generate the pinned Android NDK Meson cross file used by the VOID Mesa candidate."""
from __future__ import annotations
import argparse
import os
from pathlib import Path

TARGETS = {
    "arm64-v8a": ("aarch64-linux-android", "aarch64", "armv8-a"),
    "armeabi-v7a": ("armv7a-linux-androideabi", "arm", "armv7-a"),
    "x86": ("i686-linux-android", "x86", "i686"),
    "x86_64": ("x86_64-linux-android", "x86_64", "x86_64"),
}

def meson_string(value: str) -> str:
    return "'" + value.replace("\\", "\\\\").replace("'", "\\'") + "'"

def render_cross_file(abi: str, ndk: Path, api: int = 29) -> str:
    if abi not in TARGETS:
        raise ValueError(f"unsupported Android ABI: {abi}")
    if api < 21:
        raise ValueError("Android API must be at least 21")
    triple, family, cpu = TARGETS[abi]
    toolchain = ndk.resolve() / "toolchains/llvm/prebuilt/linux-x86_64"
    required = ("clang", "clang++", "llvm-ar", "llvm-strip", "llvm-nm")
    missing = [name for name in required if not (toolchain / "bin" / name).is_file() or not os.access(toolchain / "bin" / name, os.X_OK)]
    if missing:
        raise FileNotFoundError(f"NDK toolchain missing: {', '.join(missing)} under {toolchain}")
    args = ["-fPIC"]
    if abi == "armeabi-v7a":
        args += ["-march=armv7-a", "-mfpu=neon", "-mfloat-abi=softfp"]
    cpp_args = args + ["-fno-exceptions", "-fno-rtti"]
    return f"""[constants]
ndk = {meson_string(str(toolchain))}

[binaries]
c = [ndk / 'bin/clang', '--target={triple}{api}']
cpp = [ndk / 'bin/clang++', '--target={triple}{api}']
ar = ndk / 'bin/llvm-ar'
strip = ndk / 'bin/llvm-strip'
nm = ndk / 'bin/llvm-nm'
pkg-config = 'pkg-config'
c_ld = 'lld'
cpp_ld = 'lld'

[host_machine]
system = 'android'
cpu_family = '{family}'
cpu = '{cpu}'
endian = 'little'

[properties]
needs_exe_wrapper = true

[built-in options]
c_args = {args!r}
cpp_args = {cpp_args!r}
c_link_args = ['-Wl,-z,max-page-size=16384']
cpp_link_args = ['-static-libstdc++', '-Wl,-z,max-page-size=16384']
"""

def main() -> int:
    ap=argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--abi",required=True,choices=sorted(TARGETS))
    ap.add_argument("--ndk",required=True,type=Path)
    ap.add_argument("--api",type=int,default=29)
    ap.add_argument("--output",required=True,type=Path)
    args=ap.parse_args()
    try:
        content=render_cross_file(args.abi,args.ndk,args.api)
        args.output.parent.mkdir(parents=True,exist_ok=True)
        args.output.write_text(content,encoding="utf-8")
    except (ValueError,FileNotFoundError,OSError) as exc:
        ap.error(str(exc))
    return 0

if __name__=="__main__":
    raise SystemExit(main())
