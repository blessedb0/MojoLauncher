import tempfile, unittest
from pathlib import Path
from android_cross import render_cross_file

class AndroidCrossTests(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory(prefix="void-ndk-fixture-")
        self.ndk=Path(self.tmp.name)
        self.bin=self.ndk/"toolchains/llvm/prebuilt/linux-x86_64/bin"
        self.bin.mkdir(parents=True)
        for tool in ("clang","clang++","llvm-ar","llvm-strip","llvm-nm"):
            (self.bin/tool).write_text("fixture"); (self.bin/tool).chmod(0o755)
    def tearDown(self):
        self.tmp.cleanup()
    def test_all_abi_target_triples_and_16k_alignment(self):
        expected={
            "arm64-v8a":"aarch64-linux-android29",
            "armeabi-v7a":"armv7a-linux-androideabi29",
            "x86":"i686-linux-android29",
            "x86_64":"x86_64-linux-android29",
        }
        for abi,target in expected.items():
            with self.subTest(abi=abi):
                text=render_cross_file(abi,self.ndk)
                self.assertIn(target,text)
                self.assertIn("max-page-size=16384",text)
                self.assertIn("system = 'android'",text)
    def test_armv7_neon_softfp_flags(self):
        text=render_cross_file("armeabi-v7a",self.ndk)
        self.assertIn("-mfpu=neon",text)
        self.assertIn("-mfloat-abi=softfp",text)
    def test_invalid_abi_rejected(self):
        with self.assertRaisesRegex(ValueError,"unsupported Android ABI"):
            render_cross_file("mips",self.ndk)
    def test_missing_ndk_tool_rejected(self):
        (self.bin/"clang++").unlink()
        with self.assertRaisesRegex(FileNotFoundError,"clang\+\+"):
            render_cross_file("arm64-v8a",self.ndk)
    def test_api_below_minimum_rejected(self):
        with self.assertRaisesRegex(ValueError,"at least 21"):
            render_cross_file("arm64-v8a",self.ndk,20)

if __name__=="__main__": unittest.main(verbosity=2)
