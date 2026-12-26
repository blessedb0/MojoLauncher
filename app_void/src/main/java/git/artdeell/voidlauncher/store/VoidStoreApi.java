package git.artdeell.voidlauncher.store;

import android.content.Context;

import git.artdeell.mojo.modding.modpacks.api.ModpackApi;
import git.artdeell.mojo.modding.modpacks.api.ModrinthApi;
import git.artdeell.mojo.modding.modpacks.api.modloader.LoaderInstaller;
import git.artdeell.mojo.modding.modpacks.models.ModDetail;
import git.artdeell.mojo.modding.modpacks.models.ModItem;
import git.artdeell.mojo.modding.modpacks.models.SearchFilters;
import git.artdeell.mojo.modding.modpacks.models.SearchResult;

import java.io.File;
import java.io.IOException;

/**
 * VOID-owned entry point for the in-app content store.
 *
 * The visible store uses Modrinth as its single catalog and provider for
 * search, details and installation. It deliberately does not route through
 * the inherited multi-provider aggregator; other provider integrations remain
 * separate compatibility code and are not part of this store path.
 */
public final class VoidStoreApi implements ModpackApi {
    private final ModrinthApi catalog;

    public VoidStoreApi() {
        catalog = new ModrinthApi();
    }

    @Override
    public SearchResult searchMod(SearchFilters filters, SearchResult previousPageResult) {
        return catalog.searchMod(filters, previousPageResult);
    }

    @Override
    public ModDetail getModDetails(ModItem item) {
        return catalog.getModDetails(item);
    }

    @Override
    public void handleModpackInstallation(Context context, ModDetail detail, int selectedVersion) {
        catalog.handleModpackInstallation(context, detail, selectedVersion);
    }

    @Override
    public LoaderInstaller installModpack(ModDetail detail, int selectedVersion) throws IOException {
        return catalog.installModpack(detail, selectedVersion);
    }

    @Override
    public LoaderInstaller installLocalModpack(String name, File file, String icon) throws IOException {
        return catalog.installLocalModpack(name, file, icon);
    }
}
