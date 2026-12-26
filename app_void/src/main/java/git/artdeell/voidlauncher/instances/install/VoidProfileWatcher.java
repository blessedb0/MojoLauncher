package git.artdeell.voidlauncher.instances.install;

import android.content.res.AssetManager;
import android.util.Log;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;

import git.artdeell.mojo.Tools;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;

/** VOID-owned compatibility bridge for profile metadata written by GUI installers. */
public final class VoidProfileWatcher {
    private static final String DEFAULT_PROFILE_ASSET = "launcher_profiles.json";
    private static final String DEFAULT_PROFILE_FILE = "launcher_profiles.json";
    private static final Gson GSON = new Gson();

    private VoidProfileWatcher() {}

    public static String consumePendingVersion(AssetManager assetManager) throws IOException {
        File profilesFile = getProfilesFile();
        Profiles profiles;
        try (BufferedReader reader = new BufferedReader(new FileReader(profilesFile))) {
            profiles = GSON.fromJson(reader, Profiles.class);
        } catch (JsonParseException | IllegalStateException exception) {
            throw new IOException("Unable to read installer-created launcher profiles", exception);
        }

        String versionId = null;
        if (profiles != null && profiles.profiles != null) {
            for (Map.Entry<String, ProfileBody> entry : profiles.profiles.entrySet()) {
                if (entry.getKey() == null || "(Default)".equals(entry.getKey())) continue;
                ProfileBody body = entry.getValue();
                if (body != null && body.lastVersionId != null && !body.lastVersionId.isEmpty()) {
                    versionId = body.lastVersionId;
                    break;
                }
            }
        }
        installDefaultProfiles(assetManager);
        return versionId;
    }

    public static void installDefaultProfiles(AssetManager assetManager) throws IOException {
        File target = getProfilesFile();
        File parent = target.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs() && !parent.isDirectory()) {
            throw new IOException("Unable to create Minecraft profile directory: " + parent);
        }
        File temporary = new File(target.getParentFile(), target.getName() + ".void-tmp");
        try (InputStream input = assetManager.open(DEFAULT_PROFILE_ASSET);
             FileOutputStream output = new FileOutputStream(temporary)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) != -1) output.write(buffer, 0, read);
            output.flush();
        } catch (IOException exception) {
            boolean ignored = temporary.delete();
            throw exception;
        }

        if (target.exists() && !target.delete()) {
            boolean ignored = temporary.delete();
            throw new IOException("Unable to replace Minecraft launcher profiles");
        }
        if (!temporary.renameTo(target)) {
            boolean ignored = temporary.delete();
            throw new IOException("Unable to move default Minecraft launcher profiles into place");
        }
    }

    private static File getProfilesFile() {
        return new File(Tools.DIR_GAME_NEW, DEFAULT_PROFILE_FILE);
    }

    public static final class Profiles {
        public Map<String, ProfileBody> profiles;
        public String selectedProfile;
    }

    public static final class ProfileBody {
        public String name;
        public String lastVersionId;
    }
}
