package git.artdeell.voidlauncher;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class VoidArchitectureTest {
    @Test
    public void resolvesArm64From64BitAbiList() {
        assertEquals(VoidArchitecture.ARCH_ARM64,
                VoidArchitecture.resolveDeviceArchitecture(
                        new String[]{"arm64-v8a"}, new String[]{"armeabi-v7a"}));
    }

    @Test
    public void resolvesX8664EvenWhenArmAbiAppearsFirst() {
        assertEquals(VoidArchitecture.ARCH_X86_64,
                VoidArchitecture.resolveDeviceArchitecture(
                        new String[]{"arm64-v8a", "x86_64"}, new String[]{"x86"}));
    }

    @Test
    public void resolves32BitArmWhenNo64BitAbiExists() {
        assertEquals(VoidArchitecture.ARCH_ARM,
                VoidArchitecture.resolveDeviceArchitecture(
                        new String[0], new String[]{"armeabi-v7a", "armeabi"}));
    }

    @Test
    public void resolves32BitX86WhenNo64BitAbiExists() {
        assertEquals(VoidArchitecture.ARCH_X86,
                VoidArchitecture.resolveDeviceArchitecture(
                        null, new String[]{"armeabi-v7a", "x86"}));
    }

    @Test
    public void reportsUnsupportedWhenAbiListsAreMissingOrUnknown() {
        assertEquals(VoidArchitecture.UNSUPPORTED_ARCH,
                VoidArchitecture.resolveDeviceArchitecture(null, null));
        assertEquals(VoidArchitecture.UNSUPPORTED_ARCH,
                VoidArchitecture.resolveDeviceArchitecture(
                        new String[]{"riscv64"}, new String[]{"mips"}));
    }

    @Test
    public void handlesNullAndWhitespaceArchitectureNames() {
        assertEquals(VoidArchitecture.UNSUPPORTED_ARCH, VoidArchitecture.archAsInt(null));
        assertEquals(VoidArchitecture.UNSUPPORTED_ARCH, VoidArchitecture.archAsInt("   "));
    }

    @Test
    public void recognizesAndroidAbiNamesAndLegacyX86Names() {
        assertEquals(VoidArchitecture.ARCH_ARM64, VoidArchitecture.archAsInt("arm64-v8a"));
        assertEquals(VoidArchitecture.ARCH_ARM, VoidArchitecture.archAsInt("armeabi-v7a"));
        assertEquals(VoidArchitecture.ARCH_X86_64, VoidArchitecture.archAsInt("AMD64"));
        assertEquals(VoidArchitecture.ARCH_X86, VoidArchitecture.archAsInt("i686"));
    }

    @Test
    public void convertsArchitectureIdsToCanonicalLabels() {
        assertEquals("arm64", VoidArchitecture.archAsString(VoidArchitecture.ARCH_ARM64));
        assertEquals("arm", VoidArchitecture.archAsString(VoidArchitecture.ARCH_ARM));
        assertEquals("x86_64", VoidArchitecture.archAsString(VoidArchitecture.ARCH_X86_64));
        assertEquals("x86", VoidArchitecture.archAsString(VoidArchitecture.ARCH_X86));
        assertEquals("UNSUPPORTED_ARCH", VoidArchitecture.archAsString(-99));
    }

    @Test
    public void identifiesX86Variants() {
        int x86 = VoidArchitecture.resolveDeviceArchitecture(null, new String[]{"x86"});
        int x86_64 = VoidArchitecture.resolveDeviceArchitecture(new String[]{"x86_64"}, null);
        assertTrue(x86 == VoidArchitecture.ARCH_X86);
        assertTrue(x86_64 == VoidArchitecture.ARCH_X86_64);
        assertFalse(VoidArchitecture.ARCH_ARM == x86);
    }

    @Test
    public void legacyArchitectureFacadeDelegatesToVoidImplementation() {
        assertEquals(VoidArchitecture.ARCH_X86,
                git.artdeell.mojo.Architecture.archAsInt("x86"));
        assertEquals(VoidArchitecture.ARCH_ARM64,
                git.artdeell.mojo.Architecture.ARCH_ARM64);
        assertEquals(VoidArchitecture.archAsString(VoidArchitecture.ARCH_ARM),
                git.artdeell.mojo.Architecture.archAsString(VoidArchitecture.ARCH_ARM));
    }
}
