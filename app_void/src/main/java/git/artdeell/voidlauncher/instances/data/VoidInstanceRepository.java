package git.artdeell.voidlauncher.instances.data;

import android.content.SharedPreferences;
import android.util.Log;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

import git.artdeell.mojo.instances.DisplayInstance;
import git.artdeell.mojo.instances.Instance;
import git.artdeell.mojo.instances.InstanceSetter;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * VOID-owned storage and selection repository for Minecraft instances.
 *
 * Existing per-instance metadata remains in the original mojo_instance.json
 * format and folder layout, and the currentInstance preference is preserved.
 */
public final class VoidInstanceRepository {
    private static final String METADATA_FILE = "mojo_instance.json";
    private static final String SELECTED_INSTANCE_KEY = "currentInstance";

    private final File instancesDirectory;
    private final File sharedDataDirectory;
    private final SharedPreferences preferences;
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();

    public VoidInstanceRepository(File gameHome, SharedPreferences preferences) {
        if (gameHome == null) throw new IllegalArgumentException("gameHome == null");
        if (preferences == null) throw new IllegalArgumentException("preferences == null");
        this.instancesDirectory = new File(gameHome, "instances");
        this.sharedDataDirectory = new File(gameHome, "shared_dir");
        this.preferences = preferences;
    }

    public File getSharedDataDirectory() {
        return sharedDataDirectory;
    }

    public static File metadataLocation(File instanceDirectory) {
        return new File(instanceDirectory, METADATA_FILE);
    }

    public synchronized DisplaySnapshot loadDisplay() throws IOException {
        int[] selection = new int[] { -1 };
        List<DisplayInstance> loaded = loadInstances(DisplayInstance.class, selection);
        if (loaded.isEmpty()) {
            createFirstTimeInstance();
            return loadDisplay();
        }
        if (selection[0] == -1) {
            setSelectedInstance(loaded.get(0));
            selection[0] = 0;
        }
        return new DisplaySnapshot(Collections.unmodifiableList(loaded), selection[0]);
    }

    public synchronized List<Instance> loadAllInstances() throws IOException {
        return loadInstances(Instance.class, null);
    }

    public synchronized Instance loadSelectedInstance() {
        File selectedRoot = selectedInstanceLocation();
        if (selectedRoot == null) return null;
        Instance instance = read(selectedRoot, Instance.class);
        if (instance == null) return null;
        instance.sanitize();
        return instance;
    }

    public synchronized void setSelectedInstance(DisplayInstance instance) {
        if (instance == null || instance.getStorageRoot() == null) {
            throw new IllegalArgumentException("Instance must have a storage directory");
        }
        preferences.edit().putString(SELECTED_INSTANCE_KEY, instance.getStorageRoot().getName()).apply();
    }

    public synchronized void removeInstance(Instance instance) throws IOException {
        if (instance == null || instance.getStorageRoot() == null) return;
        org.apache.commons.io.FileUtils.deleteDirectory(instance.getStorageRoot());
    }

    public synchronized Instance createDefaultInstance() throws IOException {
        return createInstance(instance -> {
            instance.sharedData = true;
            instance.versionId = Instance.VERSION_LATEST_RELEASE;
        }, null);
    }

    public synchronized Instance createInstance(InstanceSetter setter, String namePrefix) throws IOException {
        if (setter == null) throw new IllegalArgumentException("setter == null");
        ensureDirectory(instancesDirectory);
        File root = findNewInstanceRoot(namePrefix);
        ensureDirectory(root);
        Instance instance = new Instance();
        instance.attachStorageRoot(root);
        instance.attachRepository(this);
        setter.setInstanceProperties(instance);
        instance.write();
        return instance;
    }

    public synchronized void renameInstanceDirectory(Instance instance, String newName) {
        if (newName == null || instance == null || instance.getStorageRoot() == null) return;
        String normalized = newName.trim().isEmpty() ? UUID.randomUUID().toString()
                : escapeFileName(newName);
        File target = new File(instancesDirectory, normalized);
        if (target.exists()) target = findNewInstanceRoot(normalized);

        File original = instance.getStorageRoot();
        String originalName = original.getName();
        if (!original.renameTo(target)) {
            throw new IllegalStateException("Failed to rename instance directory");
        }
        instance.attachStorageRoot(target);
        if (originalName.equals(preferences.getString(SELECTED_INSTANCE_KEY, ""))) {
            setSelectedInstance(instance);
        }
    }

    public synchronized void write(Instance instance) throws IOException {
        if (instance == null || instance.getStorageRoot() == null) {
            throw new IllegalStateException("Instance is not attached to persistent storage");
        }
        File metadata = metadataLocation(instance.getStorageRoot());
        ensureDirectory(metadata.getParentFile());
        try (FileWriter writer = new FileWriter(metadata)) {
            gson.toJson(instance, writer);
            writer.flush();
        }
    }

    private void createFirstTimeInstance() throws IOException {
        createInstance(instance -> {
            instance.sharedData = true;
            instance.versionId = "1.12.2";
        }, null);
    }

    private <T extends DisplayInstance> List<T> loadInstances(Class<T> type, int[] selectionDestination)
            throws IOException {
        ensureDirectory(instancesDirectory);
        File[] roots = instancesDirectory.listFiles(this::isValidInstanceDirectory);
        if (roots == null) throw new IOException("Failed to enumerate instance directories");

        File selectedRoot = selectionDestination == null ? null : selectedInstanceLocation();
        ArrayList<T> result = new ArrayList<>(roots.length);
        for (File root : roots) {
            T instance = read(root, type);
            if (instance == null) continue;
            instance.sanitize();
            result.add(instance);
            if (selectionDestination != null && root.equals(selectedRoot)) {
                selectionDestination[0] = result.size() - 1;
            }
        }
        result.trimToSize();
        return result;
    }

    private <T extends DisplayInstance> T read(File root, Class<T> type) {
        if (root == null) return null;
        try (FileReader reader = new FileReader(metadataLocation(root))) {
            T instance = gson.fromJson(reader, type);
            if (instance == null) return null;
            instance.attachStorageRoot(root);
            if (instance instanceof Instance) ((Instance) instance).attachRepository(this);
            return instance;
        } catch (IOException | JsonParseException | IllegalStateException exception) {
            Log.w("VoidInstanceRepository", "Failed to read instance " + root.getName(), exception);
            return null;
        }
    }

    private File selectedInstanceLocation() {
        String directoryName = preferences.getString(SELECTED_INSTANCE_KEY, "");
        File root = new File(instancesDirectory, directoryName == null ? "" : directoryName);
        if (!root.exists()) Log.e("VoidInstanceRepository", "Selected instance directory does not exist");
        return metadataLocation(root).isFile() ? root : null;
    }

    private boolean isValidInstanceDirectory(File directory) {
        if (!directory.canRead() || !directory.canWrite() || !directory.isDirectory()) return false;
        File metadata = metadataLocation(directory);
        return metadata.isFile() && metadata.canRead();
    }

    private File findNewInstanceRoot(String prefix) {
        File root;
        do {
            String directoryName = UUID.randomUUID().toString();
            if (prefix != null) directoryName = prefix + "-" + directoryName;
            root = new File(instancesDirectory, directoryName);
        } while (root.exists() && root.isDirectory());
        return root;
    }

    private static void ensureDirectory(File directory) throws IOException {
        if (directory == null) throw new IOException("Directory has no parent");
        if (!directory.isDirectory() && !directory.mkdirs() && !directory.isDirectory()) {
            throw new IOException("Unable to create directory: " + directory);
        }
    }

    private static String escapeFileName(String name) {
        return name.trim().replaceAll("[\\\\/:*?\"<>| \\t\\n!]", "_");
    }

    public static final class DisplaySnapshot {
        public final List<DisplayInstance> list;
        public final int selectedIndex;

        private DisplaySnapshot(List<DisplayInstance> list, int selectedIndex) {
            this.list = list;
            this.selectedIndex = selectedIndex;
        }
    }
}
