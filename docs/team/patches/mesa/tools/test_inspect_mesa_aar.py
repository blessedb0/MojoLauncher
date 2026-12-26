import argparse, subprocess, tempfile, unittest, zipfile, struct
from pathlib import Path
from shutil import which
import inspect_mesa_aar as inspector

class MesaAarInspectorTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.cc=which("cc"); cls.readelf=which("readelf") or which("llvm-readelf")
        if not cls.cc or not cls.readelf: raise unittest.SkipTest("cc and readelf are required")
        cls.temp=tempfile.TemporaryDirectory(prefix="void-mesa-tests-"); cls.root=Path(cls.temp.name)
        src=cls.root/"fixture.c"; src.write_text("int void_mesa_fixture(void) { return 7; }\n")
        cls.library=cls.root/"libEGL_mesa.so"
        cls.vulkan=cls.root/"libvulkan_freedreno.so"
        subprocess.run([cls.cc,"-shared","-fPIC","-Wl,-soname,libEGL_mesa.so",str(src),"-o",str(cls.library)],check=True)
        subprocess.run([cls.cc,"-shared","-fPIC","-Wl,-soname,libvulkan_freedreno.so",str(src),"-o",str(cls.vulkan)],check=True)
        cls.arm64_library=cls.patch_arm64(cls.library.read_bytes())
        cls.arm64_vulkan=cls.patch_arm64(cls.vulkan.read_bytes())
    @staticmethod
    def patch_arm64(data):
        data=bytearray(data)
        if data[:4]!=b"\x7fELF" or data[5]!=1: raise RuntimeError("test fixture must be little-endian ELF")
        data[18:20]=struct.pack("<H",183)
        return bytes(data)
    @classmethod
    def tearDownClass(cls):
        if hasattr(cls,"temp"): cls.temp.cleanup()
    def make_aar(self,entries,name="fixture.aar"):
        path=self.root/name
        with zipfile.ZipFile(path,"w") as z:
            for member,data in entries: z.writestr(member,data)
        return path
    def inspect(self,path,abis=(),libraries=("libEGL_mesa.so",),library_for=()):
        return inspector.inspect_archive(argparse.Namespace(aar=path,readelf=self.readelf,
            require_abi=list(abis),require_library=list(libraries),require_library_for=list(library_for)))
    def test_valid_elf_and_soname(self):
        p=self.make_aar([("AndroidManifest.xml",b"<manifest/>"),("jni/x86_64/libEGL_mesa.so",self.library.read_bytes())])
        r=self.inspect(p,["x86_64"]); self.assertEqual(r["errors"],[])
        self.assertEqual(r["libraries"][0]["soname"],"libEGL_mesa.so")
    def test_required_library_in_each_abi(self):
        p=self.make_aar([("jni/x86_64/libEGL_mesa.so",self.library.read_bytes()),("jni/arm64-v8a/libsoftpipe.so",self.arm64_library)])
        r=self.inspect(p,["x86_64","arm64-v8a"])
        self.assertEqual(r["missing_libraries_by_abi"],{"arm64-v8a":["libEGL_mesa.so"]})
    def test_required_library_for_specific_abi_passes(self):
        p=self.make_aar([("jni/x86_64/libEGL_mesa.so",self.library.read_bytes()),
                         ("jni/arm64-v8a/libEGL_mesa.so",self.arm64_library),
                         ("jni/arm64-v8a/libvulkan_freedreno.so",self.arm64_vulkan)])
        r=self.inspect(p,["x86_64","arm64-v8a"],library_for=["arm64-v8a:libvulkan_freedreno.so"])
        self.assertEqual(r["missing_libraries_by_abi"],{})
        self.assertEqual(r["required_libraries_by_abi"]["arm64-v8a"],["libEGL_mesa.so","libvulkan_freedreno.so"])
    def test_missing_library_for_specific_abi_is_reported(self):
        p=self.make_aar([("jni/arm64-v8a/libEGL_mesa.so",self.arm64_library)])
        r=self.inspect(p,["arm64-v8a"],library_for=["arm64-v8a:libvulkan_freedreno.so"])
        self.assertEqual(r["missing_libraries_by_abi"],{"arm64-v8a":["libvulkan_freedreno.so"]})
    def test_malformed_elf_rejected(self):
        p=self.make_aar([("jni/x86_64/libEGL_mesa.so",b"\x7fELF"+b"\0"*20)])
        r=self.inspect(p,["x86_64"]); self.assertTrue(any("not a valid ELF" in e or "readelf" in e for e in r["errors"]))
    def test_wrong_machine_rejected(self):
        p=self.make_aar([("jni/arm64-v8a/libEGL_mesa.so",self.library.read_bytes())])
        r=self.inspect(p,["arm64-v8a"]); self.assertTrue(any("ELF machine mismatch" in e for e in r["errors"]))
    def test_nested_library_does_not_satisfy_abi(self):
        p=self.make_aar([("jni/x86_64/nested/libEGL_mesa.so",self.library.read_bytes())])
        r=self.inspect(p,["x86_64"]); self.assertEqual(r["missing_required_abis"],["x86_64"])
        self.assertEqual(r["missing_libraries"],["libEGL_mesa.so"])
    def test_duplicate_members_rejected(self):
        p=self.root/"duplicate.aar"
        with zipfile.ZipFile(p,"w") as z:
            z.writestr("jni/x86_64/libEGL_mesa.so",self.library.read_bytes())
            z.writestr("jni/x86_64/libEGL_mesa.so",self.library.read_bytes())
        r=self.inspect(p,["x86_64"]); self.assertTrue(any("duplicate ZIP member" in e for e in r["errors"]))
    def test_unsafe_member_path_rejected(self):
        p=self.make_aar([("../escape.txt",b"nope")]); r=self.inspect(p)
        self.assertTrue(any("unsafe ZIP member path" in e for e in r["errors"]))

if __name__=="__main__": unittest.main(verbosity=2)
