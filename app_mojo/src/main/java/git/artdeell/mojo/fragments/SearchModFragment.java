package git.artdeell.mojo.fragments;

import static git.artdeell.mojo.Tools.runOnUiThread;

import android.content.ContentResolver;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.math.MathUtils;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.kdt.mcgui.ProgressLayout;

import git.artdeell.mojo.R;

import git.artdeell.mojo.MojoApplication;
import git.artdeell.mojo.Tools;
import git.artdeell.mojo.modding.modpacks.ModItemAdapter;
import git.artdeell.mojo.modding.modpacks.api.ModrinthApi;
import git.artdeell.mojo.modding.modpacks.api.ModpackApi;
import git.artdeell.mojo.modding.modpacks.models.SearchFilters;
import git.artdeell.mojo.utils.profiles.VersionSelectorDialog;
import git.artdeell.mojo.progresskeeper.ProgressKeeper;
import git.artdeell.mojo.progresskeeper.TaskCountListener;

import org.apache.commons.io.IOUtils;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.UUID;


public class SearchModFragment extends Fragment implements ModItemAdapter.SearchResultCallback {

    public static final String TAG = "SearchModFragment";
    private View mOverlay;
    private float mOverlayTopCache; // Padding cache reduce resource lookup

    private final RecyclerView.OnScrollListener mOverlayPositionListener = new RecyclerView.OnScrollListener() {
        @Override
        public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
            mOverlay.setY(MathUtils.clamp(mOverlay.getY() - dy, -mOverlay.getHeight(), mOverlayTopCache));
        }
    };

    private EditText mSearchEditText;
    private ImageButton mFilterButton;
    private RecyclerView mRecyclerview;
    private ModItemAdapter mModItemAdapter;
    private ProgressBar mSearchProgressBar;
    private TextView mStatusTextView;
    private ColorStateList mDefaultTextColor;
    private ModpackApi modpackApi;

    private final SearchFilters mSearchFilters;

    private Button mImportButton;
    private Button[] mCategoryButtons;
    private final String[] mCategoryTypes = {"mod", "shader", "resourcepack", "modpack"};
    private TaskCountListener mTaskCountListener;

    private final ActivityResultLauncher<String> mImportLauncher = registerForActivityResult(
            new ActivityResultContracts.GetContent(),
            uri -> {
                if (uri == null) return;
                Context context = getContext();
                if (context == null) return;
                ContentResolver contentResolver = context.getContentResolver();
                MojoApplication.sExecutorService.execute(() ->
                        performLocalInstall(uri, context.getApplicationContext(), contentResolver));
            });

    public void performLocalInstall(Uri uri, Context context, ContentResolver contentResolver) {
        if (context == null || contentResolver == null || uri == null) return;

        String displayName = Tools.getFileName(context, uri);
        if (displayName == null || displayName.trim().isEmpty()) {
            Tools.runOnUiThread(() -> Tools.showErrorRemote("Arquivo inválido", new IOException("Não foi possível identificar o arquivo selecionado.")));
            return;
        }

        File outFile = null;
        ProgressLayout.setProgress(ProgressLayout.INSTALL_MODPACK, R.string.multirt_progress_caching);
        try {
            // Use a unique cache filename: provider-supplied display names must never
            // be allowed to overwrite another cached file or escape the cache folder.
            outFile = File.createTempFile("void_modpack_" + UUID.randomUUID().toString().replace("-", ""), ".cf", Tools.DIR_CACHE);
            try (InputStream inputStream = contentResolver.openInputStream(uri);
                 OutputStream outputStream = new FileOutputStream(outFile)) {
                if (inputStream == null) throw new IOException("Não foi possível abrir o arquivo selecionado.");
                IOUtils.copy(inputStream, outputStream);
                outputStream.flush();
            }

            modpackApi.installLocalModpack(displayName, outFile, null);
        } catch (Exception e) {
            Tools.showErrorRemote("Falha ao importar modpack", e);
        } finally {
            if (outFile != null && outFile.exists() && !outFile.delete()) {
                outFile.deleteOnExit();
            }
            ProgressLayout.clearProgress(ProgressLayout.INSTALL_MODPACK);
        }
    }

    public SearchModFragment(){
        super(R.layout.fragment_mod_search);
        mSearchFilters = new SearchFilters();
        mSearchFilters.isModpack = false;
        mSearchFilters.projectType = "mod";
    }

    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
        modpackApi = new ModrinthApi();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        // You can only access resources after attaching to current context
        mModItemAdapter = new ModItemAdapter(getResources(), modpackApi, this);
        ProgressKeeper.addTaskCountListener(mModItemAdapter);
        mOverlayTopCache = getResources().getDimension(R.dimen.fragment_padding_medium);

        mOverlay = view.findViewById(R.id.search_mod_overlay);
        mSearchEditText = view.findViewById(R.id.search_mod_edittext);
        mSearchProgressBar = view.findViewById(R.id.search_mod_progressbar);
        mRecyclerview = view.findViewById(R.id.search_mod_list);
        mStatusTextView = view.findViewById(R.id.search_mod_status_text);
        mFilterButton = view.findViewById(R.id.search_mod_filter);

        mDefaultTextColor = mStatusTextView.getTextColors();

        mRecyclerview.setLayoutManager(new LinearLayoutManager(getContext()));
        mRecyclerview.setAdapter(mModItemAdapter);

        mRecyclerview.addOnScrollListener(mOverlayPositionListener);

        mSearchEditText.setOnEditorActionListener((v, actionId, event) -> {
            searchMods(mSearchEditText.getText().toString());
            mSearchEditText.clearFocus();
            return false;
        });

        mOverlay.post(()->{
           int overlayHeight = mOverlay.getHeight();
           mRecyclerview.setPadding(mRecyclerview.getPaddingLeft(),
                   mRecyclerview.getPaddingTop() + overlayHeight,
                   mRecyclerview.getPaddingRight(),
                   mRecyclerview.getPaddingBottom());
        });
        mFilterButton.setOnClickListener(v -> displayFilterDialog());

        mCategoryButtons = new Button[] {
                view.findViewById(R.id.search_category_mods),
                view.findViewById(R.id.search_category_shaders),
                view.findViewById(R.id.search_category_textures),
                view.findViewById(R.id.search_category_modpacks)
        };
        for (int i = 0; i < mCategoryButtons.length; i++) {
            final int categoryIndex = i;
            mCategoryButtons[i].setOnClickListener(v -> {
                mSearchFilters.projectType = mCategoryTypes[categoryIndex];
                mSearchFilters.isModpack = categoryIndex == 3;
                updateCategoryAppearance(categoryIndex);
                searchMods(mSearchEditText.getText().toString());
            });
        }
        int[] categoryIcons = {
                R.drawable.void_ic_store_mod,
                R.drawable.void_ic_store_shader,
                R.drawable.void_ic_store_texture,
                R.drawable.void_ic_store_modpack
        };
        for (int i = 0; i < mCategoryButtons.length; i++) {
            mCategoryButtons[i].setCompoundDrawablesWithIntrinsicBounds(categoryIcons[i], 0, 0, 0);
            mCategoryButtons[i].setCompoundDrawablePadding((int) (8 * getResources().getDisplayMetrics().density));
            mCategoryButtons[i].setPadding((int) (14 * getResources().getDisplayMetrics().density), 0,
                    (int) (14 * getResources().getDisplayMetrics().density), 0);
            mCategoryButtons[i].setAllCaps(false);
            mCategoryButtons[i].setTextSize(13);
        }
        updateCategoryAppearance(0);
        mImportButton = view.findViewById(R.id.mineButton_import_local_modpack);
        mImportButton.setOnClickListener(v -> {
            mImportLauncher.launch("*/*");
        });
        mTaskCountListener = taskCount -> {
            runOnUiThread(() -> {
                // The task listener can outlive this Fragment's view. Never touch
                // a detached button after navigation or configuration changes.
                if (isAdded() && getView() != null && mImportButton != null) {
                    mImportButton.setEnabled(taskCount == 0);
                }
            });
            return false;
        };
        ProgressKeeper.addTaskCountListener(mTaskCountListener);

        searchMods(null);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        ProgressKeeper.removeTaskCountListener(mModItemAdapter);
        mRecyclerview.removeOnScrollListener(mOverlayPositionListener);
        if (mTaskCountListener != null) { ProgressKeeper.removeTaskCountListener(mTaskCountListener); }
    }

    @Override
    public void onSearchFinished() {
        if (!isAdded() || getView() == null || mSearchProgressBar == null || mStatusTextView == null) return;
        mSearchProgressBar.setVisibility(View.GONE);
        mStatusTextView.setVisibility(View.GONE);
    }

    @Override
    public void onSearchError(int error) {
        if (!isAdded() || getView() == null || mSearchProgressBar == null || mStatusTextView == null) return;
        mSearchProgressBar.setVisibility(View.GONE);
        mStatusTextView.setVisibility(View.VISIBLE);
        switch (error) {
            case ERROR_INTERNAL:
                mStatusTextView.setTextColor(Color.RED);
                mStatusTextView.setText(R.string.search_modpack_error);
                break;
            case ERROR_NO_RESULTS:
                mStatusTextView.setTextColor(mDefaultTextColor);
                mStatusTextView.setText(R.string.search_modpack_no_result);
                break;
        }
    }

    private void updateCategoryAppearance(int selectedIndex) {
        if (mCategoryButtons == null) return;
        for (int i = 0; i < mCategoryButtons.length; i++) {
            Button button = mCategoryButtons[i];
            boolean selected = i == selectedIndex;
            button.setBackgroundResource(selected ? R.drawable.void_play_button : R.drawable.void_menu_card);
            button.setTextColor(selected ? Color.BLACK : Color.WHITE);
            button.setEnabled(!selected);
            button.setElevation(selected ? 2f : 0f);
        }
    }

    private void searchMods(String name) {
        // Clear the previous error before starting a new category or text search.
        mStatusTextView.setVisibility(View.GONE);
        mSearchProgressBar.setVisibility(View.VISIBLE);
        mSearchFilters.name = name == null ? "" : name.trim();
        mModItemAdapter.performSearchQuery(mSearchFilters);
    }

    private void displayFilterDialog() {
        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setView(R.layout.dialog_mod_filters)
                .create();

        // setup the view behavior
        dialog.setOnShowListener(dialogInterface -> {
            TextView mSelectedVersion = dialog.findViewById(R.id.search_mod_selected_mc_version_textview);
            Button mSelectVersionButton = dialog.findViewById(R.id.search_mod_mc_version_button);
            Button mApplyButton = dialog.findViewById(R.id.search_mod_apply_filters);

            assert mSelectVersionButton != null;
            assert mSelectedVersion != null;
            assert mApplyButton != null;

            // Setup the expendable list behavior
            mSelectVersionButton.setOnClickListener(v -> VersionSelectorDialog.open(v.getContext(), true, (id, snapshot)-> mSelectedVersion.setText(id)));

            // Apply visually all the current settings
            mSelectedVersion.setText(mSearchFilters.mcVersion);

            // Apply the new settings
            mApplyButton.setOnClickListener(v -> {
                mSearchFilters.mcVersion = mSelectedVersion.getText().toString();
                searchMods(mSearchEditText.getText().toString());
                dialogInterface.dismiss();
            });
        });

        dialog.show();
    }
}
