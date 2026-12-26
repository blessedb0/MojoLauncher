package git.artdeell.mojo;

import git.artdeell.voidlauncher.VoidArchitecture;

/**
 * Compatibility facade for callers that still use the historical package.
 *
 * @deprecated Use {@link VoidArchitecture}; all architecture decisions are owned there.
 */
@Deprecated
public class Architecture {
    public static final int UNSUPPORTED_ARCH = VoidArchitecture.UNSUPPORTED_ARCH;
    public static final int ARCH_ARM64 = VoidArchitecture.ARCH_ARM64;
    public static final int ARCH_ARM = VoidArchitecture.ARCH_ARM;
    public static final int ARCH_X86 = VoidArchitecture.ARCH_X86;
    public static final int ARCH_X86_64 = VoidArchitecture.ARCH_X86_64;
    public static final long ADDRESS_SPACE_LIMIT_32_BIT = VoidArchitecture.ADDRESS_SPACE_LIMIT_32_BIT;
    public static final long ADDRESS_SPACE_LIMIT_64_BIT = VoidArchitecture.ADDRESS_SPACE_LIMIT_64_BIT;

    public static long getAddressSpaceLimit() { return VoidArchitecture.getAddressSpaceLimit(); }
    public static boolean is64BitsDevice() { return VoidArchitecture.is64BitsDevice(); }
    public static boolean is32BitsDevice() { return VoidArchitecture.is32BitsDevice(); }
    public static int getDeviceArchitecture() { return VoidArchitecture.getDeviceArchitecture(); }
    public static boolean isx86Device() { return VoidArchitecture.isx86Device(); }
    public static int archAsInt(String name) { return VoidArchitecture.archAsInt(name); }
    public static String archAsString(int architecture) { return VoidArchitecture.archAsString(architecture); }
}
