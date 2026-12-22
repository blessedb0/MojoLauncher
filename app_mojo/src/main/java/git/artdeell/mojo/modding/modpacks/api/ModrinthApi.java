package git.artdeell.mojo.modding.modpacks.api;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.kdt.mcgui.ProgressLayout;

import git.artdeell.mojo.R;
import git.artdeell.mojo.Tools;
import git.artdeell.mojo.downloader.Downloader;
import git.artdeell.mojo.downloader.TaskMetadata;
import git.artdeell.mojo.tasks.mojson.mirrors.DownloadMirror;
import git.artdeell.mojo.modding.fabric.FabriclikeUtils;
import git.artdeell.mojo.modding.forge.ForgelikeUtils;
import git.artdeell.mojo.modding.lwjgl3ify.Lwjgl3ifyUtils;
import git.artdeell.mojo.modding.modpacks.api.modloader.FabriclikeLoaderInstaller;
import git.artdeell.mojo.modding.modpacks.api.modloader.ForgelikeLoaderInstaller;
import git.artdeell.mojo.modding.modpacks.api.modloader.LoaderInstaller;
import git.artdeell.mojo.modding.modpacks.api.modloader.Lwjgl3ifyLoaderInstaller;
import git.artdeell.mojo.modding.modpacks.models.Constants;
import git.artdeell.mojo.modding.modpacks.models.ModDetail;
import git.artdeell.mojo.modding.modpacks.models.ModItem;
import git.artdeell.mojo.modding.modpacks.models.ModrinthIndex;
import git.artdeell.mojo.modding.modpacks.models.SearchFilters;
import git.artdeell.mojo.modding.modpacks.models.SearchResult;
import git.artdeell.mojo.utils.FileUtils;
import git.artdeell.mojo.utils.ZipUtils;

import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipFile;

public class ModrinthApi implements ModpackApi{
    private final ApiHandler mApiHandler;
    public ModrinthApi(){
        mApiHandler = new ApiHandler("https://api.modrinth.com/v2");
    }

    @Override
    public SearchResult searchMod(SearchFilters searchFilters, SearchResult previousPageResult) {
        ModrinthSearchResult page = (ModrinthSearchResult) previousPageResult;

        if (page != null && page.previousOffset >= page.totalResultCount) {
            ModrinthSearchResult empty = new ModrinthSearchResult();
            empty.results = new ModItem[0];
            empty.totalResultCount = page.totalResultCount;
            empty.previousOffset = page.previousOffset;
            return empty;
        }

        String projectType = searchFilters.projectType;
        if (projectType == null || projectType.trim().isEmpty()) {
            projectType = searchFilters.isModpack ? "modpack" : "mod";
        }
        if (!"mod".equals(projectType) && !"modpack".equals(projectType)
                && !"shader".equals(projectType) && !"resourcepack".equals(projectType)) {
            throw new IllegalArgumentException("Unsupported Modrinth project type: " + projectType);
        }

        String query = searchFilters.name == null ? "" : searchFilters.name.trim();
        String mcVersion = searchFilters.mcVersion == null ? "" : searchFilters.mcVersion.trim();
        int offset = page == null ? 0 : page.previousOffset;

        // Modrinth browse mode is a downloads-sorted request. Relevance is only
        // meaningful when the user supplied a search term.
        HashMap<String, Object> params = new HashMap<>();
        params.put("facets", buildProjectFacets(projectType, mcVersion));
        if (!query.isEmpty()) params.put("query", query);
        params.put("limit", 50);
        params.put("index", query.isEmpty() ? "downloads" : "relevance");
        if (page != null) params.put("offset", offset);

        android.util.Log.i("VoidStoreDiag", "Modrinth primary request: type=" + projectType
                + ", query='" + query + "', mcVersion='" + mcVersion + "', offset=" + offset);
        JsonObject response = mApiHandler.get("search", params, JsonObject.class);
        JsonArray hits = getSearchHits(response);
        boolean usedFallback = false;

        // Do not trust a non-empty hits array blindly: the provider can return
        // hits that cannot be converted into visible projects (for example after
        // a facet/schema change). Retry the first page without facets whenever
        // the primary response contains no usable project of the requested type.
        if (page == null && countUsableHits(hits, projectType) == 0) {
            HashMap<String, Object> fallbackParams = new HashMap<>();
            if (!query.isEmpty()) fallbackParams.put("query", query);
            fallbackParams.put("limit", 100);
            fallbackParams.put("index", query.isEmpty() ? "downloads" : "relevance");
            android.util.Log.w("VoidStoreDiag", "Modrinth retry without facets: type=" + projectType
                    + ", query='" + query + "', mcVersion='" + mcVersion + "'");
            JsonObject fallbackResponse = mApiHandler.get("search", fallbackParams, JsonObject.class);
            JsonArray fallbackHits = getSearchHits(fallbackResponse);
            if (fallbackHits != null) {
                response = fallbackResponse;
                hits = fallbackHits;
                usedFallback = true;
            }
        }

        if (hits == null) {
            android.util.Log.e("VoidStoreDiag", "Modrinth search failed: response has no hits array");
            return null;
        }

        ArrayList<ModItem> items = new ArrayList<>();
        for (int i = 0; i < hits.size(); i++) {
            if (!hits.get(i).isJsonObject()) continue;
            JsonObject hit = hits.get(i).getAsJsonObject();
            String hitType = getJsonString(hit, "project_type");
            String projectId = getJsonString(hit, "project_id");
            String title = getJsonString(hit, "title");
            if (!projectType.equals(hitType) || projectId == null || title == null) continue;

            if (usedFallback && !mcVersion.isEmpty()) {
                if (!hit.has("versions") || !hit.get("versions").isJsonArray()) continue;
                boolean supportsVersion = false;
                JsonArray versions = hit.getAsJsonArray("versions");
                for (int versionIndex = 0; versionIndex < versions.size(); versionIndex++) {
                    if (!versions.get(versionIndex).isJsonNull()
                            && mcVersion.equals(versions.get(versionIndex).getAsString())) {
                        supportsVersion = true;
                        break;
                    }
                }
                if (!supportsVersion) continue;
            }

            String description = getJsonString(hit, "description");
            items.add(new ModItem(
                    Constants.SOURCE_MODRINTH,
                    "modpack".equals(hitType),
                    projectId,
                    title,
                    description == null ? "" : description,
                    getJsonString(hit, "icon_url"),
                    hitType
            ));
        }

        if (page == null) page = new ModrinthSearchResult();
        page.previousOffset += usedFallback ? hits.size() : hits.size();
        page.results = items.toArray(new ModItem[0]);
        page.totalResultCount = usedFallback
                ? page.results.length
                : (response != null && response.has("total_hits") && !response.get("total_hits").isJsonNull()
                ? response.get("total_hits").getAsInt() : page.previousOffset);

        android.util.Log.i("VoidStoreDiag", "Modrinth search complete: type=" + projectType
                + ", fallback=" + usedFallback + ", rawHits=" + hits.size()
                + ", visible=" + page.results.length + ", total=" + page.totalResultCount);
        return page;
    }

    private static JsonArray getSearchHits(JsonObject response) {
        return response != null && response.has("hits") && response.get("hits").isJsonArray()
                ? response.getAsJsonArray("hits") : null;
    }

    private static int countUsableHits(JsonArray hits, String projectType) {
        if (hits == null) return 0;
        int count = 0;
        for (int i = 0; i < hits.size(); i++) {
            if (!hits.get(i).isJsonObject()) continue;
            JsonObject hit = hits.get(i).getAsJsonObject();
            String type = getJsonString(hit, "project_type");
            String id = getJsonString(hit, "project_id");
            String title = getJsonString(hit, "title");
            if (projectType.equals(type) && id != null && !id.isEmpty()
                    && title != null && !title.isEmpty()) count++;
        }
        return count;
    }

    private static String buildProjectFacets(String projectType, String mcVersion) {
        // Build the facets as JSON instead of concatenating user/filter text.
        // Modrinth expects an array of facet groups, each group being an array
        // of strings. Gson handles escaping and keeps the request valid.
        com.google.gson.JsonArray groups = new com.google.gson.JsonArray();
        com.google.gson.JsonArray projectGroup = new com.google.gson.JsonArray();
        projectGroup.add("project_type:" + projectType);
        groups.add(projectGroup);

        if (mcVersion != null && !mcVersion.trim().isEmpty()) {
            com.google.gson.JsonArray versionGroup = new com.google.gson.JsonArray();
            versionGroup.add("versions:" + mcVersion.trim());
            groups.add(versionGroup);
        }
        return groups.toString();
    }

    private static String getJsonString(JsonObject object, String key) {
        return object.has(key) && !object.get(key).isJsonNull()
                ? object.get(key).getAsString() : null;
    }

    @Override
    public ModDetail getModDetails(ModItem item) {
        JsonArray response = mApiHandler.get(String.format("project/%s/version", item.id), JsonArray.class);
        if (response == null) return null;

        ArrayList<String> names = new ArrayList<>();
        ArrayList<String> mcNames = new ArrayList<>();
        ArrayList<String> urls = new ArrayList<>();
        ArrayList<String> hashes = new ArrayList<>();

        for (int i = 0; i < response.size(); ++i) {
            JsonObject version = response.get(i).getAsJsonObject();
            if (!version.has("files") || !version.get("files").isJsonArray()) continue;
            JsonArray files = version.getAsJsonArray("files");
            if (files.size() == 0) continue;

            JsonObject selectedFile = null;
            for (int fileIndex = 0; fileIndex < files.size(); fileIndex++) {
                JsonObject candidate = files.get(fileIndex).getAsJsonObject();
                if (candidate.has("primary") && !candidate.get("primary").isJsonNull()
                        && candidate.get("primary").getAsBoolean()) {
                    selectedFile = candidate;
                    break;
                }
                if (selectedFile == null) selectedFile = candidate;
            }
            if (selectedFile == null || !selectedFile.has("url")
                    || selectedFile.get("url").isJsonNull()) continue;

            if (!version.has("game_versions") || !version.get("game_versions").isJsonArray()
                    || version.getAsJsonArray("game_versions").size() == 0) continue;

            String versionName = version.has("name") && !version.get("name").isJsonNull()
                    ? version.get("name").getAsString() : "Release";

            String sha1 = null;
            if (selectedFile.has("hashes") && selectedFile.get("hashes").isJsonObject()) {
                JsonObject hashesMap = selectedFile.getAsJsonObject("hashes");
                if (hashesMap.has("sha1") && !hashesMap.get("sha1").isJsonNull()) {
                    sha1 = hashesMap.get("sha1").getAsString();
                }
            }

            // A Modrinth version can support multiple Minecraft versions. Expose one
            // selectable entry per game version so the launcher never labels a file
            // with only the first version in the API response.
            JsonArray gameVersions = version.getAsJsonArray("game_versions");
            for (int gameVersionIndex = 0; gameVersionIndex < gameVersions.size(); gameVersionIndex++) {
                if (gameVersions.get(gameVersionIndex).isJsonNull()) continue;
                String mcVersion = gameVersions.get(gameVersionIndex).getAsString();
                if (mcVersion.isEmpty()) continue;
                names.add(versionName);
                mcNames.add(mcVersion);
                urls.add(selectedFile.get("url").getAsString());
                hashes.add(sha1);
            }
        }

        // Do not expose a project as installable when it has no downloadable files.
        if (names.isEmpty() || names.size() != mcNames.size()
                || names.size() != urls.size() || names.size() != hashes.size()) {
            return null;
        }

        return new ModDetail(item, names.toArray(new String[0]), mcNames.toArray(new String[0]),
                urls.toArray(new String[0]), hashes.toArray(new String[0]));
    }

    @Override
    public void handleModpackInstallation(android.content.Context context, ModDetail detail, int selectedVersion) {
        if (detail == null || selectedVersion < 0 || selectedVersion >= detail.versionUrls.length) return;
        String type = detail.projectType == null ? (detail.isModpack ? "modpack" : "mod") : detail.projectType;
        if ("modpack".equals(type)) {
            ModpackApi.super.handleModpackInstallation(context, detail, selectedVersion);
            return;
        }
        ProgressLayout.setProgress(ProgressLayout.INSTALL_MODPACK, 0, R.string.global_waiting);
        git.artdeell.mojo.MojoApplication.sExecutorService.execute(() -> {
            try {
                installSingleProject(detail, selectedVersion, type);
                Tools.runOnUiThread(() -> android.widget.Toast.makeText(context,
                        "Instalado: " + detail.title, android.widget.Toast.LENGTH_LONG).show());
            } catch (Exception e) {
                Tools.showErrorRemote(context, R.string.modpack_install_download_failed, e);
            } finally {
                ProgressLayout.clearProgress(ProgressLayout.INSTALL_MODPACK);
            }
        });
    }

    private void installSingleProject(ModDetail detail, int selectedVersion, String projectType) throws IOException {
        git.artdeell.mojo.instances.Instance instance = git.artdeell.mojo.instances.Instances.loadSelectedInstance();
        if (instance == null) throw new IOException("Nenhuma instância selecionada.");
        String folder;
        switch (projectType) {
            case "mod": folder = "mods"; break;
            case "shader": folder = "shaderpacks"; break;
            case "resourcepack": folder = "resourcepacks"; break;
            default: throw new IOException("Tipo de projeto não suportado: " + projectType);
        }

        URL fileUrl = new URL(detail.versionUrls[selectedVersion]);
        String path = fileUrl.getPath();
        String fileName = path.substring(path.lastIndexOf('/') + 1);
        fileName = java.net.URLDecoder.decode(fileName, "UTF-8");
        fileName = git.artdeell.mojo.utils.FileUtils.escapeFileName(fileName);
        if (fileName.isEmpty() || ".".equals(fileName) || "..".equals(fileName)) {
            throw new IOException("Nome de arquivo inválido recebido do Modrinth.");
        }

        File destinationDirectory = new File(instance.getGameDirectory(), folder);
        git.artdeell.mojo.utils.FileUtils.ensureDirectory(destinationDirectory);
        File destination = new File(destinationDirectory, fileName);
        File temporary = new File(destinationDirectory, fileName + ".download");
        java.net.URLConnection connection = fileUrl.openConnection();
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(30000);
        java.security.MessageDigest digest;
        try { digest = java.security.MessageDigest.getInstance("SHA-1"); }
        catch (java.security.NoSuchAlgorithmException e) { throw new IOException(e); }

        try (java.io.InputStream input = connection.getInputStream();
             java.io.FileOutputStream output = new java.io.FileOutputStream(temporary)) {
            byte[] buffer = new byte[32768];
            int count;
            while ((count = input.read(buffer)) != -1) {
                if (Thread.currentThread().isInterrupted()) throw new IOException("Download cancelado.");
                output.write(buffer, 0, count);
                digest.update(buffer, 0, count);
            }
            output.getFD().sync();
        } catch (IOException e) {
            temporary.delete();
            throw e;
        }

        String expected = detail.versionHashes != null && selectedVersion < detail.versionHashes.length
                ? detail.versionHashes[selectedVersion] : null;
        if (expected != null && !expected.isEmpty()) {
            StringBuilder actual = new StringBuilder();
            for (byte value : digest.digest()) actual.append(String.format("%02x", value & 0xff));
            if (!expected.equalsIgnoreCase(actual.toString())) {
                temporary.delete();
                throw new IOException("A verificação SHA-1 do arquivo falhou.");
            }
        }
        // Keep the previous installation recoverable until the new file is in place.
        File backup = new File(destinationDirectory, fileName + ".void-backup");
        boolean backedUp = false;
        if (destination.exists()) {
            if (backup.exists() && !backup.delete()) {
                temporary.delete();
                throw new IOException("Não foi possível preparar a substituição do arquivo.");
            }
            if (!destination.renameTo(backup)) {
                temporary.delete();
                throw new IOException("Não foi possível preservar o arquivo instalado anteriormente.");
            }
            backedUp = true;
        }
        if (!temporary.renameTo(destination)) {
            temporary.delete();
            if (backedUp && !backup.renameTo(destination)) {
                throw new IOException("Falha ao instalar e restaurar o arquivo anterior. Cópia preservada em "
                        + backup.getName());
            }
            throw new IOException("Não foi possível finalizar a instalação; o arquivo anterior foi preservado.");
        }
        if (backedUp && backup.exists() && !backup.delete()) {
            // Installation succeeded; a leftover backup is harmless and can be removed manually.
            android.util.Log.w("VoidStore", "Could not remove backup file: " + backup.getAbsolutePath());
        }
    }

    @Override
    public LoaderInstaller installModpack(ModDetail modDetail, int selectedVersion) throws IOException{
        //TODO considering only modpacks for now
        return ModpackInstaller.downloadModpack(modDetail, selectedVersion, this::installMrpack);
    }

    public LoaderInstaller installLocalModpack(String modpackName, File modpackFile, String icon) throws IOException {
        return ModpackInstaller.installModpack(modpackName, modpackName, modpackFile, icon, this::installMrpack);
    }

    private static LoaderInstaller createInfo(ModrinthIndex modrinthIndex, File installDestination) throws IOException {
        if(modrinthIndex == null) return null;
        Map<String, String> dependencies = modrinthIndex.dependencies;
        String mcVersion = dependencies.get("minecraft");
        if(mcVersion == null) return null;
        String modLoaderVersion;
        if((modLoaderVersion = dependencies.get("forge")) != null) {
            return new ForgelikeLoaderInstaller(ForgelikeUtils.FORGE_UTILS, mcVersion, modLoaderVersion);
        } else if((modLoaderVersion = dependencies.get("fabric-loader")) != null) {
            return new FabriclikeLoaderInstaller(FabriclikeUtils.FABRIC_UTILS, mcVersion, modLoaderVersion);
        } else if((modLoaderVersion = dependencies.get("quilt-loader")) != null) {
            return new FabriclikeLoaderInstaller(FabriclikeUtils.QUILT_UTILS, mcVersion, modLoaderVersion);
        } else if((modLoaderVersion = dependencies.get("neoforge")) != null) {
            return new ForgelikeLoaderInstaller(ForgelikeUtils.NEOFORGE_UTILS, mcVersion, modLoaderVersion);
        } else if(dependencies.size() == 1) {
            // "Vanilla" pack. Possibly GT:NH, let's try to detect lwjgl3ify
            File lwjgl3ifyJar = Lwjgl3ifyUtils.detectLwjgl3ifyJar(installDestination);
            if(lwjgl3ifyJar != null) return new Lwjgl3ifyLoaderInstaller(lwjgl3ifyJar);
        }

        return null;
    }

    private LoaderInstaller installMrpack(File mrpackFile, File instanceDestination) throws IOException {
        try (ZipFile modpackZipFile = new ZipFile(mrpackFile)){
            ModrinthIndex modrinthIndex = Tools.GLOBAL_GSON.fromJson(
                    Tools.read(ZipUtils.getEntryStream(modpackZipFile, "modrinth.index.json")),
                    ModrinthIndex.class);
            try {
                new ModrinthDownloader().startDownloads(modrinthIndex.files, instanceDestination);
            }catch (InterruptedException e) {
                throw new IOException("NIY: InterruptedException", e);
            }
            ProgressLayout.setProgress(ProgressLayout.INSTALL_MODPACK, 0, R.string.modpack_download_applying_overrides, 1, 2);
            ZipUtils.zipExtract(modpackZipFile, "overrides/", instanceDestination);
            ProgressLayout.setProgress(ProgressLayout.INSTALL_MODPACK, 50, R.string.modpack_download_applying_overrides, 2, 2);
            ZipUtils.zipExtract(modpackZipFile, "client-overrides/", instanceDestination);
            return createInfo(modrinthIndex, instanceDestination);
        }
    }

    class ModrinthSearchResult extends SearchResult {
        int previousOffset;
    }

    static class ModrinthDownloader extends Downloader {
        public ModrinthDownloader() {
            super(ProgressLayout.INSTALL_MODPACK);
        }

        protected void startDownloads(ModrinthIndex.ModrinthIndexFile[] indexFiles, File instanceDestination) throws IOException, InterruptedException {
            if (indexFiles == null) throw new IOException("O modpack não contém uma lista de arquivos válida.");
            String canonicalRoot = instanceDestination.getCanonicalPath() + File.separator;
            ArrayList<TaskMetadata> taskMetadatas = new ArrayList<>(indexFiles.length);
            for (ModrinthIndex.ModrinthIndexFile file : indexFiles) {
                if (file == null || file.path == null || file.path.trim().isEmpty()) {
                    throw new IOException("O índice do modpack contém um caminho de arquivo inválido.");
                }

                // Modrinth marks optional and client-unsupported entries in the index.
                // Since this launcher has no optional-file picker yet, only install
                // entries that are valid for the client and required by default.
                if (file.env != null && file.env.client != null
                        && ("unsupported".equalsIgnoreCase(file.env.client)
                        || "optional".equalsIgnoreCase(file.env.client))) {
                    continue;
                }

                if (file.downloads == null || file.downloads.length == 0
                        || file.downloads[0] == null || file.downloads[0].trim().isEmpty()
                        || file.hashes == null || file.hashes.sha1 == null
                        || file.hashes.sha1.trim().isEmpty() || file.fileSize < 0) {
                    throw new IOException("O índice do modpack contém um download incompleto: " + file.path);
                }

                File targetPath = new File(instanceDestination, file.path);
                String canonicalTarget = targetPath.getCanonicalPath();
                if (!canonicalTarget.startsWith(canonicalRoot)) {
                    throw new IOException("Caminho inseguro no modpack: " + file.path);
                }
                URL downloadUrl = new URL(file.downloads[0]);
                String protocol = downloadUrl.getProtocol();
                if (!"https".equalsIgnoreCase(protocol) && !"http".equalsIgnoreCase(protocol)) {
                    throw new IOException("Protocolo de download não suportado no modpack.");
                }
                FileUtils.ensureParentDirectory(targetPath);
                taskMetadatas.add(new TaskMetadata(
                        targetPath, downloadUrl, file.fileSize, file.hashes.sha1,
                        DownloadMirror.DOWNLOAD_CLASS_NONE
                ));
            }
            runDownloads(taskMetadatas);
        }
    }
}
