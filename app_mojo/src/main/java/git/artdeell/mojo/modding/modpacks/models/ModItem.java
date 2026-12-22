package git.artdeell.mojo.modding.modpacks.models;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public class ModItem extends ModSource {

    public String id;
    public String title;
    public String description;
    public String imageUrl;
    /** Exact Modrinth project type: mod, modpack, shader, or resourcepack. */
    @Nullable public String projectType;

    public ModItem(int apiSource, boolean isModpack, String id, String title, String description, String imageUrl) {
        this(apiSource, isModpack, id, title, description, imageUrl, isModpack ? "modpack" : "mod");
    }

    public ModItem(int apiSource, boolean isModpack, String id, String title, String description,
                   String imageUrl, @Nullable String projectType) {
        this.apiSource = apiSource;
        this.isModpack = isModpack;
        this.id = id;
        this.title = title;
        this.description = description;
        this.imageUrl = imageUrl;
        this.projectType = projectType;
    }

    @NonNull
    @Override
    public String toString() {
        return "ModItem{" +
                "id='" + id + '\'' +
                ", title='" + title + '\'' +
                ", description='" + description + '\'' +
                ", imageUrl='" + imageUrl + '\'' +
                ", apiSource=" + apiSource +
                ", isModpack=" + isModpack +\n                ", projectType=" + projectType +
                '}';
    }

    public String getIconCacheTag() {
        return apiSource+"_"+id;
    }
}
