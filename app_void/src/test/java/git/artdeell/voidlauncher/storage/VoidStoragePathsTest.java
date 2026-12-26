package git.artdeell.voidlauncher.storage;

import org.junit.Test;

import java.io.File;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class VoidStoragePathsTest {
    @Test
    public void usesAppSpecificDirectoryOnModernAndroid() {
        File appRoot = new File("/storage/emulated/0/Android/data/example/files");
        File sharedRoot = new File("/storage/emulated/0");

        assertEquals(appRoot, VoidStoragePaths.resolveGameStorageRoot(
                29, appRoot, sharedRoot, "unmounted"));
    }

    @Test
    public void preservesLegacyGameDirectoryOnOlderAndroid() {
        File sharedRoot = new File("/storage/emulated/0");

        assertEquals(new File(sharedRoot, "games/PojavLauncher"),
                VoidStoragePaths.resolveGameStorageRoot(28, null, sharedRoot, "mounted"));
    }

    @Test
    public void rejectsLegacyStorageWhenNotMounted() {
        File sharedRoot = new File("/storage/emulated/0");

        assertNull(VoidStoragePaths.resolveGameStorageRoot(
                28, null, sharedRoot, "unmounted"));
        assertNull(VoidStoragePaths.resolveGameStorageRoot(
                28, null, sharedRoot, "mounted_ro"));
    }

    @Test
    public void rejectsMissingLegacyStorageRoot() {
        assertNull(VoidStoragePaths.resolveGameStorageRoot(
                28, null, null, "mounted"));
    }

    @Test
    public void doesNotFallbackToLegacyDirectoryOnModernAndroid() {
        File sharedRoot = new File("/storage/emulated/0");

        assertNull(VoidStoragePaths.resolveGameStorageRoot(
                35, null, sharedRoot, "mounted"));
    }
}
