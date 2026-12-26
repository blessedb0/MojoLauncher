import argparse, json, subprocess, tempfile, unittest, zipfile
from pathlib import Path
from shutil import which
import package_mesa_aar as packager
import inspect_mesa_aar as inspector

class MesaAarPackagerTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.cc=which("cc"); cls.readelf=which("readelf") or which("llvm-readelf")
        if not cls.cc or not cls.readelf: raise unittest.SkipTest("cc and readelf are required")
        cls.temp=tempfile.TemporaryDirectory(prefix="void-mesa-package-tests-"); cls.root=Path(cls.temp.name)
        src=cls.root/"fixture.c"; src.write_text("int void_mesa_fixture(void) { return 11; }\n")
        cls.library=cls.root/"libEGL_mesa.so"
        subprocess.run([cls.cc,"-shared","-fPIC","-Wl,-soname,libEGL_mesa.so",str(src),"-o",str(cls.library)],check=True)
        for abi in ("x86_64","arm64-v8a"):
            dest=cls.root/"input"/abi; dest.mkdir(parents=True)
            (dest/cls.library.name).write_bytes(cls.library.read_bytes())
        cls.license=cls.root/"LICENSE-Mesa"; cls.license.write_text("Mesa license fixture\n")
        cls.provenance=cls.root/"provenance.json"
        cls.provenance.write_text(json.dumps({"mesa_version":"test-fixture",
            "source_revision":"0123456789abcdef0123456789abcdef01234567","ndk_version":"test-ndk",
            "android_api":29,"meson_options":["-Dplatforms=android"]}))
    @classmethod
    def tearDownClass(cls):
        if hasattr(cls,"temp"): cls.temp.cleanup()
    def args(self,output,licenses=None,provenance=None,abis=None):
        return argparse.Namespace(input_dir=self.root/"input",output=output,abi=abis or ["x86_64"],
            library=["libEGL_mesa.so"],license=licenses if licenses is not None else [self.license],
            provenance=provenance or self.provenance,package_name="git.artdeell.voidmesa",readelf=self.readelf)
    def test_build_is_byte_reproducible(self):
        a=self.root/"one.aar"; b=self.root/"two.aar"
        packager.build(self.args(a)); packager.build(self.args(b)); self.assertEqual(a.read_bytes(),b.read_bytes())
    def test_aar_contents_and_inspector_round_trip(self):
        output=self.root/"valid.aar"; packager.build(self.args(output))
        with zipfile.ZipFile(output) as z:
            names=set(z.namelist()); self.assertIn("jni/x86_64/libEGL_mesa.so",names)
            self.assertIn("META-INF/void-mesa-build.json",names); self.assertIn("META-INF/LICENSES/LICENSE-Mesa",names)
            audit=json.loads(z.read("META-INF/void-mesa-build.json"))
            self.assertEqual(audit["source_revision"],"0123456789abcdef0123456789abcdef01234567")
        inspected=inspector.inspect_archive(argparse.Namespace(aar=output,readelf=self.readelf,
            require_abi=["x86_64"],require_library=["libEGL_mesa.so"]))
        self.assertEqual(inspected["errors"],[]); self.assertEqual(inspected["missing_libraries_by_abi"],{})
    def test_missing_abi_library_fails(self):
        with self.assertRaisesRegex(ValueError,"missing regular library"):
            packager.build(self.args(self.root/"missing.aar",abis=["x86_64","armeabi-v7a"]))
    def test_wrong_abi_machine_fails(self):
        with self.assertRaisesRegex(ValueError,"ELF machine mismatch"):
            packager.build(self.args(self.root/"wrong.aar",abis=["arm64-v8a"]))
    def test_license_is_mandatory(self):
        with self.assertRaisesRegex(ValueError,"at least one --license"):
            packager.build(self.args(self.root/"no-license.aar",licenses=[]))
    def test_provenance_is_mandatory_and_complete(self):
        bad=self.root/"bad-provenance.json"; bad.write_text('{"mesa_version":"unknown"}')
        with self.assertRaisesRegex(ValueError,"missing required fields"):
            packager.build(self.args(self.root/"bad-provenance.aar",provenance=bad))
    def test_invalid_package_name_is_rejected(self):
        args=self.args(self.root/"bad-package.aar"); args.package_name="../bad/name"
        with self.assertRaisesRegex(ValueError,"invalid Android package name"): packager.build(args)
    def test_symlink_input_is_rejected(self):
        d=self.root/"input"/"arm64-v8a"; target=d/"libEGL_mesa.so"; target.unlink(); target.symlink_to(self.library)
        with self.assertRaisesRegex(ValueError,"missing regular library"):
            packager.build(self.args(self.root/"symlink.aar",abis=["arm64-v8a"]))
        target.unlink(); target.write_bytes(self.library.read_bytes())
if __name__=="__main__": unittest.main(verbosity=2)
