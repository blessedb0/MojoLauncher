package git.artdeell.voidlauncher.store.ui;

import static git.artdeell.mojo.Tools.runOnUiThread;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.math.MathUtils;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.kdt.mcgui.ProgressLayout;

import git.artdeell.mojo.R;

import git.artdeell.mojo.Tools;
import git.artdeell.voidlauncher.store.ui.ModItemAdapter;
import git.artdeell.voidlauncher.store.VoidStoreApi;
import git.artdeell.mojo.modding.modpacks.api.ModpackApi;
import git.artdeell.mojo.modding.modpacks.models.SearchFilters;
import git.artdeell.mojo.utils.profiles.VersionSelectorDialog;
import git.artdeell.voidlauncher.progress.VoidProgressManager;




public class VoidStoreFragment extends Fragment implements ModItemAdapter.SearchResultCallback {

    public static final String TAG = "VoidStoreFragment";
    public static final String ARG_INITIAL_CATEGORY = "void_store_initial_category";
    public static final String CATEGORY_MODPACKS = "modpack";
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

    private Button[] mCategoryButtons;
    private final String[] mCategoryTypes = {"mod", "shader", "resourcepack", "modpack"};

    public VoidStoreFragment(){
        super(R.layout.fragment_mod_search);
        mSearchFilters = new SearchFilters();
        mSearchFilters.isModpack = false;
        mSearchFilters.projectType = "mod";
    }

    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
        modpackApi = new VoidStoreApi();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        // You can only access resources after attaching to current context
        mModItemAdapter = new ModItemAdapter(getResources(), modpackApi, this);
        VoidProgressManager.addTaskCountListener(mModItemAdapter);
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

        mSearchEditText.setSingleLine(true);
        mSearchEditText.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        mSearchEditText.setOnEditorActionListener((v, actionId, event) -> {
            searchMods(mSearchEditText.getText().toString());
            mSearchEditText.clearFocus();
            android.view.inputmethod.InputMethodManager imm =
                    (android.view.inputmethod.InputMethodManager) requireContext()
                            .getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(mSearchEditText.getWindowToken(), 0);
            return true;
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
                // Loaders apply only to mods and modpacks, never shaders or resource packs.
                if (categoryIndex == 1 || categoryIndex == 2) mSearchFilters.loader = null;
                updateCategoryAppearance(categoryIndex);
                updateSearchHint();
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
        // A store opened from instance creation must start on Modpacks.
        // Normal navigation to the Store keeps Mods as the default category.
        String initialCategory = getArguments() != null
                ? getArguments().getString(ARG_INITIAL_CATEGORY, "mod")
                : "mod";
        int initialCategoryIndex = 0;
        for (int i = 0; i < mCategoryTypes.length; i++) {
            if (mCategoryTypes[i].equals(initialCategory)) {
                initialCategoryIndex = i;
                break;
            }
        }
        mSearchFilters.projectType = mCategoryTypes[initialCategoryIndex];
        mSearchFilters.isModpack = initialCategoryIndex == 3;
        if (initialCategoryIndex == 1 || initialCategoryIndex == 2) mSearchFilters.loader = null;
        updateCategoryAppearance(initialCategoryIndex);
        updateSearchHint();
        searchMods(null);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        VoidProgressManager.removeTaskCountListener(mModItemAdapter);
        mRecyclerview.removeOnScrollListener(mOverlayPositionListener);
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

    private void updateSearchHint() {
        if (mSearchEditText == null || mSearchFilters == null) return;
        String category;
        switch (mSearchFilters.projectType) {
            case "shader": category = "shaders"; break;
            case "resourcepack": category = "texturas"; break;
            case "modpack": category = "modpacks"; break;
            default: category = "mods"; break;
        }
        mSearchEditText.setHint("Procurar por " + category);
    }

    private void searchMods(String name) {
        mSearchProgressBar.setVisibility(View.VISIBLE);
        mSearchFilters.name = name == null ? "" : name;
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
            TextView mSelectedLoader = dialog.findViewById(R.id.search_mod_selected_loader_textview);
            Button mSelectLoaderButton = dialog.findViewById(R.id.search_mod_loader_button);
            Button mApplyButton = dialog.findViewById(R.id.search_mod_apply_filters);

            assert mSelectVersionButton != null;
            assert mSelectedVersion != null;
            assert mSelectedLoader != null;
            assert mSelectLoaderButton != null;
            assert mApplyButton != null;
            String[] loaderLabels = {"Qualquer instalador", "Fabric", "Forge", "Quilt", "NeoForge"};
            String[] loaderValues = {"", "fabric", "forge", "quilt", "neoforge"};
            int selectedLoader = 0;
            for (int i = 0; i < loaderValues.length; i++) {
                if (loaderValues[i].equals(mSearchFilters.loader)) selectedLoader = i;
            }
            mSelectedLoader.setText(loaderLabels[selectedLoader]);
            mSelectLoaderButton.setOnClickListener(v -> {
                int currentSelection = java.util.Arrays.asList(loaderValues).indexOf(
                        mSearchFilters.loader == null ? "" : mSearchFilters.loader);
                if (currentSelection < 0) currentSelection = 0;
                new AlertDialog.Builder(requireContext(), R.style.VoidLauncher_AlertDialog)
                        .setTitle("Selecionar instalador")
                        .setSingleChoiceItems(loaderLabels, currentSelection, (choiceDialog, which) -> {
                            mSelectedLoader.setText(loaderLabels[which]);
                            choiceDialog.dismiss();
                        })
                        .setNegativeButton("Cancelar", null)
                        .show();
            });

            // The loader filter is meaningful only for mods and modpacks.
            boolean supportsLoaderFilter = "mod".equals(mSearchFilters.projectType)
                    || "modpack".equals(mSearchFilters.projectType);
            int loaderVisibility = supportsLoaderFilter ? View.VISIBLE : View.GONE;
            dialog.findViewById(R.id.search_mod_loader_label).setVisibility(loaderVisibility);
            mSelectedLoader.setVisibility(loaderVisibility);
            mSelectLoaderButton.setVisibility(loaderVisibility);
            if (!supportsLoaderFilter) mSearchFilters.loader = null;
            androidx.constraintlayout.widget.ConstraintLayout.LayoutParams applyParams =
                    (androidx.constraintlayout.widget.ConstraintLayout.LayoutParams) mApplyButton.getLayoutParams();
            applyParams.topToBottom = supportsLoaderFilter
                    ? R.id.search_mod_selected_loader_textview
                    : R.id.search_mod_selected_mc_version_textview;
            mApplyButton.setLayoutParams(applyParams);

            // Setup the expandable list behavior
            mSelectVersionButton.setOnClickListener(v -> VersionSelectorDialog.openForStoreFilter(v.getContext(), (id, snapshot)-> mSelectedVersion.setText(id)));

            // Apply visually all the current settings
            mSelectedVersion.setText(mSearchFilters.mcVersion);

            // Apply the new settings
            mApplyButton.setOnClickListener(v -> {
                String selectedVersion = mSelectedVersion.getText().toString().trim();
                mSearchFilters.mcVersion = selectedVersion.isEmpty() ? null : selectedVersion;
                int selectedIndex = java.util.Arrays.asList(loaderLabels).indexOf(
                        mSelectedLoader.getText().toString());
                mSearchFilters.loader = loaderValues[Math.max(0, selectedIndex)];
                searchMods(mSearchEditText.getText().toString());
                dialogInterface.dismiss();
            });
        });

        dialog.show();
    }
}
