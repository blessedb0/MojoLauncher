package git.artdeell.mojo.modding.modpacks.api;

import git.artdeell.mojo.modding.modpacks.api.modloader.LoaderInstaller;
import git.artdeell.mojo.modding.modpacks.models.ModDetail;
import git.artdeell.mojo.modding.modpacks.models.ModItem;
import git.artdeell.mojo.modding.modpacks.models.SearchFilters;
import git.artdeell.mojo.modding.modpacks.models.SearchResult;

import java.io.File;
import java.io.IOException;

/**
 * VOID Store search gateway.
 *
 * Search is deliberately isolated from the legacy multi-provider aggregator:
 * Modrinth is the single catalog source for all four visible categories.
 * The legacy provider facade remains only for opening/installing older
 * CurseForge entries and local modpacks.
 */
public final class VoidStoreApi implements ModpackApi {
    private final ModrinthApi mCatalog;
    private final CommonApi mLegacyActions;

    public VoidStoreApi(String curseforgeApiKey) {
        mCatalog = new ModrinthApi();
        mLegacyActions = new CommonApi(curseforgeApiKey);
    }

    @Override
    public SearchResult searchMod(SearchFilters filters, SearchResult previousPageResult) {
        return mCatalog.searchMod(filters, previousPageResult);
    }

    @Override
    public ModDetail getModDetails(ModItem item) {
        return mLegacyActions.getModDetails(item);
    }

    @Override
    public LoaderInstaller installModpack(ModDetail detail, int selectedVersion) throws IOException {
        return mLegacyActions.installModpack(detail, selectedVersion);
    }

    @Override
    public LoaderInstaller installLocalModpack(String name, File file, String icon) throws IOException {
        return mLegacyActions.installLocalModpack(name, file, icon);
    }
}
