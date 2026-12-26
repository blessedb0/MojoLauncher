package git.artdeell.voidlauncher;

import android.os.Build;

import java.util.Locale;

/**
 * Resolves Android device ABI information used by the launcher and runtime selector.
 *
 * The resolver is kept independent of Android's static Build fields so its decision
 * rules can be unit-tested on the host JVM.
 */
public final class VoidArchitecture {
    public static final int UNSUPPORTED_ARCH = -1;
    public static final int ARCH_ARM64 = 0x1;
    public static final int ARCH_ARM = 0x2;
    public static final int ARCH_X86 = 0x4;
    public static final int ARCH_X86_64 = 0x8;

    /* Highest user-space address used by the launcher's existing 32-bit/64-bit limits. */
    public static final long ADDRESS_SPACE_LIMIT_32_BIT = 0xbfffffffL;
    public static final long ADDRESS_SPACE_LIMIT_64_BIT = 0x7fffffffffL;

    private VoidArchitecture() {
        // Static utility.
    }

    /** Returns the highest byte accessible under the launcher's address-space policy. */
    public static long getAddressSpaceLimit() {
        return is64BitsDevice() ? ADDRESS_SPACE_LIMIT_64_BIT : ADDRESS_SPACE_LIMIT_32_BIT;
    }

    /** Returns whether Android reports at least one 64-bit ABI for this device. */
    public static boolean is64BitsDevice() {
        return hasAbis(Build.SUPPORTED_64_BIT_ABIS);
    }

    /**
     * Preserves the launcher's historical meaning: a device is considered 32-bit only
     * when Android reports no 64-bit ABI, even if it also supports 32-bit applications.
     */
    public static boolean is32BitsDevice() {
        return !is64BitsDevice();
    }

    /**
     * Resolves the device architecture from Android's supported ABI lists.
     *
     * On 64-bit devices, the 64-bit ABI list is authoritative. On 32-bit devices,
     * the 32-bit list is used. All entries are inspected because some devices expose
     * compatibility ABIs before their native ABI.
     *
     * @return one of ARCH_ARM64, ARCH_ARM, ARCH_X86_64, ARCH_X86, or UNSUPPORTED_ARCH
     */
    public static int getDeviceArchitecture() {
        return resolveDeviceArchitecture(
                Build.SUPPORTED_64_BIT_ABIS,
                Build.SUPPORTED_32_BIT_ABIS
        );
    }

    /** Returns whether the resolved device ABI is x86 or x86_64. */
    public static boolean isx86Device() {
        int architecture = getDeviceArchitecture();
        return architecture == ARCH_X86 || architecture == ARCH_X86_64;
    }

    /**
     * Resolves an architecture using supplied Android ABI lists.
     * This method is public so the selection rules can be verified without an Android device.
     */
    public static int resolveDeviceArchitecture(String[] supported64BitAbis,
                                                String[] supported32BitAbis) {
        boolean supports64Bit = hasAbis(supported64BitAbis);
        String[] candidates = supports64Bit ? supported64BitAbis : supported32BitAbis;
        if (!hasAbis(candidates)) {
            return UNSUPPORTED_ARCH;
        }

        int x86Architecture = supports64Bit ? ARCH_X86_64 : ARCH_X86;
        int armArchitecture = supports64Bit ? ARCH_ARM64 : ARCH_ARM;
        boolean foundArm = false;

        for (String abi : candidates) {
            int architecture = archAsInt(abi);
            if (architecture == x86Architecture) {
                // Preserve the previous behavior of checking the full ABI list.
                return x86Architecture;
            }
            if (architecture == armArchitecture) {
                foundArm = true;
            }
        }

        return foundArm ? armArchitecture : UNSUPPORTED_ARCH;
    }

    private static boolean hasAbis(String[] abis) {
        return abis != null && abis.length > 0;
    }

    /** Converts a known Android ABI/architecture name to the launcher's architecture ID. */
    public static int archAsInt(String architectureName) {
        if (architectureName == null) {
            return UNSUPPORTED_ARCH;
        }

        String architecture = architectureName.trim().toLowerCase(Locale.ROOT);
        if (architecture.isEmpty()) {
            return UNSUPPORTED_ARCH;
        }

        if (architecture.contains("arm64") || architecture.equals("aarch64")) {
            return ARCH_ARM64;
        }
        if (architecture.contains("arm") || architecture.equals("aarch32")) {
            return ARCH_ARM;
        }
        if (architecture.contains("x86_64") || architecture.contains("amd64")) {
            return ARCH_X86_64;
        }
        if (architecture.equals("x86")
                || (architecture.startsWith("i") && architecture.endsWith("86"))) {
            return ARCH_X86;
        }
        return UNSUPPORTED_ARCH;
    }

    /** Converts a launcher architecture ID to its canonical ABI label. */
    public static String archAsString(int architecture) {
        if (architecture == ARCH_ARM64) return "arm64";
        if (architecture == ARCH_ARM) return "arm";
        if (architecture == ARCH_X86_64) return "x86_64";
        if (architecture == ARCH_X86) return "x86";
        return "UNSUPPORTED_ARCH";
    }
}
