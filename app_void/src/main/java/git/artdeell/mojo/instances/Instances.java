package git.artdeell.mojo.instances;

import git.artdeell.mojo.Tools;
import git.artdeell.voidlauncher.VoidApplication;
import git.artdeell.voidlauncher.instances.data.VoidInstanceRepository;

import java.io.File;
import java.io.IOException;
import java.util.List;

/**
 * Compatibility facade. Instance discovery, selection and persistence are
 * implemented by the VOID-owned VoidInstanceRepository.
 */
@Deprecated
public final class Instances {
    public static final File SHARED_DATA_DIRECTORY = new File(Tools.DIR_GAME_HOME, "shared_dir");

    public final List<DisplayInstance> list;
    public final int selectedIndex;

    private Instances(VoidInstanceRepository.DisplaySnapshot snapshot) {
        this.list = snapshot.list;
        this.selectedIndex = snapshot.selectedIndex;
    }

    private static VoidInstanceRepository repository() {
        return VoidApplication.getInstance().getInstanceRepository();
    }

    public static Instances loadDisplay() throws IOException {
        return new Instances(repository().loadDisplay());
    }

    public static List<Instance> loadAllInstances() throws IOException {
        return repository().loadAllInstances();
    }

    protected static File metadataLocation(File instanceDir) {
        return VoidInstanceRepository.metadataLocation(instanceDir);
    }

    public static void setSelectedInstance(DisplayInstance instance) {
        repository().setSelectedInstance(instance);
    }

    public static void removeInstance(Instance instance) throws IOException {
        repository().removeInstance(instance);
    }

    public static Instance createDefaultInstance() throws IOException {
        return repository().createDefaultInstance();
    }

    public static Instance createInstance(InstanceSetter instanceSetter, String namePrefix) throws IOException {
        return repository().createInstance(instanceSetter, namePrefix);
    }

    public static Instance loadSelectedInstance() {
        return repository().loadSelectedInstance();
    }

    public static void renameInstanceDirectory(Instance instance, String newName) {
        repository().renameInstanceDirectory(instance, newName);
    }
}
