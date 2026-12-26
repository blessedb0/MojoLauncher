package git.artdeell.voidlauncher.instances.data;

import git.artdeell.mojo.instances.DisplayInstance;
import git.artdeell.mojo.instances.Instance;
import git.artdeell.voidlauncher.testing.TestSharedPreferences;

import org.junit.Test;

import java.io.File;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class VoidInstanceRepositoryTest {
    @Test
    public void createsLoadsRenamesAndWritesInstanceWithoutChangingMetadataLayout() throws Exception {
        File gameHome = temporaryDirectory("void-instances");
        TestSharedPreferences preferences = new TestSharedPreferences();
        VoidInstanceRepository repository = new VoidInstanceRepository(gameHome, preferences);

        Instance created = repository.createDefaultInstance();
        assertEquals(Instance.VERSION_LATEST_RELEASE, created.versionId);
        assertTrue(created.sharedData);
        assertTrue(new File(created.getStorageRoot(), "mojo_instance.json").isFile());

        repository.setSelectedInstance(created);
        VoidInstanceRepository.DisplaySnapshot display = repository.loadDisplay();
        assertEquals(1, display.list.size());
        assertEquals(0, display.selectedIndex);

        Instance selected = repository.loadSelectedInstance();
        assertNotNull(selected);
        selected.name = "Updated";
        selected.write();
        assertEquals("Updated", repository.loadSelectedInstance().name);

        repository.renameInstanceDirectory(selected, "My World");
        Instance renamed = repository.loadSelectedInstance();
        assertNotNull(renamed);
        assertEquals("My_World", renamed.getStorageRoot().getName());
        assertEquals("Updated", renamed.name);
        assertEquals(new File(gameHome, "shared_dir"), renamed.getGameDirectory());
    }

    @Test
    public void metadataAndSelectionUseLegacyKeys() throws Exception {
        File gameHome = temporaryDirectory("void-instance-contract");
        TestSharedPreferences preferences = new TestSharedPreferences();
        VoidInstanceRepository repository = new VoidInstanceRepository(gameHome, preferences);
        Instance instance = repository.createInstance(value -> {
            value.versionId = "1.20.1";
            value.name = "Existing";
        }, null);

        repository.setSelectedInstance(instance);

        assertEquals(instance.getStorageRoot().getName(), preferences.getString("currentInstance", null));
        assertTrue(VoidInstanceRepository.metadataLocation(instance.getStorageRoot()).isFile());
        DisplayInstance display = repository.loadDisplay().list.get(0);
        assertEquals("Existing", display.name);
    }

    private static File temporaryDirectory(String prefix) throws Exception {
        File directory = File.createTempFile(prefix, ".tmp");
        if (!directory.delete() || !directory.mkdir()) {
            throw new java.io.IOException("Unable to create temporary test directory");
        }
        return directory;
    }
}
