package git.artdeell.voidlauncher.storage;

import android.content.Context;
import android.os.Build;
import android.os.Environment;

import java.io.File;

/**
 * Owns the launcher's game-storage location policy.
 *
 * Modern Android uses app-specific external storage. Older Android releases retain the
 * historical shared-storage directory so existing instances and worlds remain discoverable.
 */
public final class VoidStoragePaths {
    public static final String LEGACY_GAME_DIRECTORY = "games/PojavLauncher";

    private VoidStoragePaths() { }

    /**
     * Resolves the game root using explicit platform inputs so the policy can be tested
     * without relying on the host machine's Android storage state.
     *
     * @param sdkInt Android SDK level
     * @param appSpecificExternalRoot app-specific external files directory (API 29+)
     * @param legacyExternalStorageRoot shared external storage root (API 21-28)
     * @param legacyStorageState mounted state for the legacy game directory
     * @return selected game root, or null when legacy storage is unavailable
     */
    public static File resolveGameStorageRoot(int sdkInt,
                                              File appSpecificExternalRoot,
                                              File legacyExternalStorageRoot,
                                              String legacyStorageState) {
        if (sdkInt >= Build.VERSION_CODES.Q) {
            return appSpecificExternalRoot;
        }

        if (legacyExternalStorageRoot == null
                || !Environment.MEDIA_MOUNTED.equals(legacyStorageState)) {
            return null;
        }

        return new File(legacyExternalStorageRoot, LEGACY_GAME_DIRECTORY);
    }

    /** Resolves the game root from the current Android device. */
    public static File getGameStorageRoot(Context context) {
        if (context == null) throw new IllegalArgumentException("Context is required");

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return resolveGameStorageRoot(
                    Build.VERSION.SDK_INT,
                    context.getExternalFilesDir(null),
                    null,
                    null
            );
        }

        File externalStorageRoot = Environment.getExternalStorageDirectory();
        File legacyGameRoot = externalStorageRoot == null
                ? null
                : new File(externalStorageRoot, LEGACY_GAME_DIRECTORY);
        String storageState = legacyGameRoot == null
                ? null
                : Environment.getExternalStorageState(legacyGameRoot);

        return resolveGameStorageRoot(
                Build.VERSION.SDK_INT,
                null,
                externalStorageRoot,
                storageState
        );
    }
}
