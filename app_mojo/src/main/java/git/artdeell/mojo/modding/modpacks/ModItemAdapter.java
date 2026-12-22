package git.artdeell.mojo.modding.modpacks;

import android.annotation.SuppressLint;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewStub;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.core.graphics.drawable.RoundedBitmapDrawable;
import androidx.core.graphics.drawable.RoundedBitmapDrawableFactory;
import androidx.recyclerview.widget.RecyclerView;

import com.kdt.SimpleArrayAdapter;

import git.artdeell.mojo.MojoApplication;
import git.artdeell.mojo.R;
import git.artdeell.mojo.Tools;
import git.artdeell.mojo.modding.modpacks.api.ModpackApi;
import git.artdeell.mojo.modding.modpacks.imagecache.ImageReceiver;
import git.artdeell.mojo.modding.modpacks.imagecache.ModIconCache;
import git.artdeell.mojo.modding.modpacks.models.Constants;
import git.artdeell.mojo.modding.modpacks.models.ModDetail;
import git.artdeell.mojo.modding.modpacks.models.ModItem;
import git.artdeell.mojo.modding.modpacks.models.SearchFilters;
import git.artdeell.mojo.modding.modpacks.models.SearchResult;
import git.artdeell.mojo.progresskeeper.TaskCountListener;

import java.util.Arrays;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.Future;

public class ModItemAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> implements TaskCountListener {
    private static final ModItem[] MOD_ITEMS_EMPTY = new ModItem[0];
    private static final int VIEW_TYPE_MOD_ITEM = 0;
    private static final int VIEW_TYPE_LOADING = 1;

    /* Used when versions haven't loaded yet, default text to reduce layout shifting */
    private final SimpleArrayAdapter<String> mLoadingAdapter = new SimpleArrayAdapter<>(Collections.singletonList("Loading"));
    /* This my seem horribly inefficient but it is in fact the most efficient way without effectively writing a weak collection from scratch */
    private final Set<ViewHolder> mViewHolderSet = Collections.newSetFromMap(new WeakHashMap<>());
    private final ModIconCache mIconCache = new ModIconCache();
    private final SearchResultCallback mSearchResultCallback;
    private ModItem[] mModItems;
    private final ModpackApi mModpackApi;

    /* Cache for ever so slightly rounding the image for the corner not to stick out of the layout */
    private final float mCornerDimensionCache;

    private Future<?> mTaskInProgress;
    private SearchFilters mSearchFilters;
    private SearchResult mCurrentResult;
    private boolean mLastPage;
    private boolean mTasksRunning;
    /** Monotonically increasing ID; stale network callbacks may never overwrite a newer query. */
    private long mSearchGeneration;


    public ModItemAdapter(Resources resources, ModpackApi api, SearchResultCallback callback) {
        mCornerDimensionCache = resources.getDimension(R.dimen._1sdp) / 250;
        mModpackApi = api;
        mModItems = new ModItem[]{};
        mSearchResultCallback = callback;
    }

    public void performSearchQuery(SearchFilters searchFilters) {
        final long generation = ++mSearchGeneration;
        if (mTaskInProgress != null) {
            mTaskInProgress.cancel(true);
            mTaskInProgress = null;
        }

        // Each search must use an immutable snapshot. The Fragment reuses and
        // mutates its SearchFilters instance when the user changes category.
        SearchFilters queryFilters = new SearchFilters();
        queryFilters.isModpack = searchFilters.isModpack;
        queryFilters.projectType = searchFilters.projectType;
        queryFilters.name = searchFilters.name == null ? "" : searchFilters.name.trim();
        queryFilters.mcVersion = searchFilters.mcVersion;

        // A new query is a new result set: discard old rows and pagination state.
        android.util.Log.i("VoidStoreDiag", "Adapter search queued: type=" + queryFilters.projectType
                + ", query='" + queryFilters.name + "', mcVersion=" + queryFilters.mcVersion);
        mSearchFilters = queryFilters;
        mCurrentResult = null;
        mModItems = MOD_ITEMS_EMPTY;
        mLastPage = false;
        notifyDataSetChanged();

        mTaskInProgress = new SelfReferencingFuture(
                new SearchApiTask(queryFilters, null, MOD_ITEMS_EMPTY, generation))
                .startOnExecutor(MojoApplication.sExecutorService);
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup viewGroup, int viewType) {
        LayoutInflater layoutInflater = LayoutInflater.from(viewGroup.getContext());
        View view;
        switch (viewType) {
            case VIEW_TYPE_MOD_ITEM:
                // Create a new view, which defines the UI of the list item
                view = layoutInflater.inflate(R.layout.view_mod, viewGroup, false);
                return new ViewHolder(view);
            case VIEW_TYPE_LOADING:
                // Create a new view, which is actually just the progress bar
                view = layoutInflater.inflate(R.layout.view_loading, viewGroup, false);
                return new LoadingViewHolder(view);
            default:
                throw new RuntimeException("Unimplemented view type!");
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        switch (getItemViewType(position)) {
            case VIEW_TYPE_MOD_ITEM:
                ((ModItemAdapter.ViewHolder)holder).setStateLimited(mModItems[position]);
                break;
            case VIEW_TYPE_LOADING:
                loadMoreResults();
                break;
            default:
                throw new RuntimeException("Unimplemented view type!");
        }
    }

    @Override
    public int getItemCount() {
        if(mLastPage || mModItems.length == 0) return mModItems.length;
        return mModItems.length+1;
    }

    private void loadMoreResults() {
        if (mTaskInProgress != null || mSearchFilters == null
                || mCurrentResult == null || mLastPage) return;
        mTaskInProgress = new SelfReferencingFuture(
                new SearchApiTask(mSearchFilters, mCurrentResult, mModItems, mSearchGeneration))
                .startOnExecutor(MojoApplication.sExecutorService);
    }

    @Override
    public int getItemViewType(int position) {
        if(position < mModItems.length) return VIEW_TYPE_MOD_ITEM;
        return VIEW_TYPE_LOADING;
    }

    @Override
    public boolean onUpdateTaskCount(int taskCount) {
        Tools.runOnUiThread(()->{
            mTasksRunning = taskCount != 0;
            for(ViewHolder viewHolder : mViewHolderSet) {
                viewHolder.updateInstallButtonState();
            }
        });
        return false;
    }


    /**
     * Basic viewholder with expension capabilities
     */
    public class ViewHolder extends RecyclerView.ViewHolder {

        private ModDetail mModDetail = null;
        private ModItem mModItem = null;
        private final TextView mTitle, mDescription;
        private final ImageView mIconView, mSourceView;
        private View mExtendedLayout;
        private Spinner mExtendedSpinner;
        private Button mExtendedButton;
        private TextView mExtendedErrorTextView;
        private Future<?> mExtensionFuture;
        private Bitmap mThumbnailBitmap;
        private ImageReceiver mImageReceiver;
        private boolean mInstallEnabled;

        /* Used to display available versions of the mod(pack) */
        private final SimpleArrayAdapter<String> mVersionAdapter = new SimpleArrayAdapter<>(null);

        public ViewHolder(View view) {
            super(view);
            mViewHolderSet.add(this);
            view.setOnClickListener(v -> {
                if(!hasExtended()){
                    // Inflate the ViewStub
                    mExtendedLayout = ((ViewStub)v.findViewById(R.id.mod_limited_state_stub)).inflate();
                    mExtendedButton = mExtendedLayout.findViewById(R.id.mod_extended_select_version_button);
                    mExtendedSpinner = mExtendedLayout.findViewById(R.id.mod_extended_version_spinner);
                    mExtendedButton.setBackgroundResource(R.drawable.void_play_button);
                    mExtendedButton.setTextColor(0xFF080808);
                    mExtendedButton.setAllCaps(false);
                    mExtendedErrorTextView = mExtendedLayout.findViewById(R.id.mod_extended_error_textview);

                    mExtendedButton.setOnClickListener(v1 -> mModpackApi.handleModpackInstallation(
                            mExtendedButton.getContext().getApplicationContext(),
                            mModDetail,
                            mExtendedSpinner.getSelectedItemPosition()));
                    mExtendedSpinner.setAdapter(mLoadingAdapter);
                } else {
                    if(isExtended()) closeDetailedView();
                    else openDetailedView();
                }

                if(isExtended() && mModDetail == null && mExtensionFuture == null) { // only reload if no reloads are in progress
                    setDetailedStateDefault();
                    /*
                     * Why do we do this?
                     * The reason is simple: multithreading is difficult as hell to manage
                     * Let me explain:
                     */
                    mExtensionFuture = new SelfReferencingFuture(myFuture -> {
                        /*
                         * While we are sitting in the function below doing networking, the view might have already gotten recycled.
                         * If we didn't use a Future, we would have extended a ViewHolder with completely unrelated content
                         * or with an error that has never actually happened
                         */
                        try {
                            mModDetail = mModpackApi.getModDetails(mModItem);
                        } catch (Exception e) {
                            android.util.Log.w("ModItemAdapter", "Failed to load project details", e);
                            mModDetail = null;
                        }
                        Tools.runOnUiThread(() -> {
                            /*
                             * Once we enter here, the state we're in is already defined - no view shuffling can happen on the UI
                             * thread while we are on the UI thread ourselves. If we were cancelled, this means that the future
                             * we were supposed to have no longer makes sense, so we return and do not alter the state (since we might
                             * alter the state of an unrelated item otherwise)
                             */
                            if(myFuture.isCancelled()) return;
                            /*
                             * We do not null the future before returning since this field might already belong to a different item with its
                             * own Future, which we don't want to interfere with.
                             * But if the future is not cancelled, it is the right one for this ViewHolder, and we don't need it anymore, so
                             * let's help GC clean it up once we exit!
                             */
                            mExtensionFuture = null;
                            setStateDetailed(mModDetail);
                        });
                    }).startOnExecutor(MojoApplication.sExecutorService);
                }
            });

            // Define click listener for the ViewHolder's View
            mTitle = view.findViewById(R.id.mod_title_textview);
            mDescription = view.findViewById(R.id.mod_body_textview);
            mIconView = view.findViewById(R.id.mod_thumbnail_imageview);
            mSourceView = view.findViewById(R.id.mod_source_imageview);
        }

        /** Display basic info about the moditem */
        public void setStateLimited(ModItem item) {
            mModDetail = null;
            if(mThumbnailBitmap != null) {
                mIconView.setImageBitmap(null);
                mThumbnailBitmap.recycle();
            }
            if(mImageReceiver != null) {
                mIconCache.cancelImage(mImageReceiver);
            }
            if(mExtensionFuture != null) {
                /*
                 * Since this method reinitializes the ViewHolder for a new mod, this Future stops being ours, so we cancel it
                 * and null it. The rest is handled above
                 */
                mExtensionFuture.cancel(true);
                mExtensionFuture = null;
            }

            mModItem = item;
            // here the previous reference to the image receiver will disappear
            mImageReceiver = bm->{
                mImageReceiver = null;
                mThumbnailBitmap = bm;
                RoundedBitmapDrawable drawable = RoundedBitmapDrawableFactory.create(mIconView.getResources(), bm);
                mIconView.setImageDrawable(drawable);
            };
            mIconCache.getImage(mImageReceiver, mModItem.getIconCacheTag(), mModItem.imageUrl);
            mSourceView.setImageResource(getSourceDrawable(item.apiSource));
            mTitle.setText(item.title);
            mDescription.setText(item.description);

            // Subtle entrance motion for newly bound catalog cards; no layout,
            // color, typography, or component styling is changed.
            itemView.animate().cancel();
            itemView.setAlpha(0f);
            itemView.setTranslationY(10f);
            itemView.animate().alpha(1f).translationY(0f).setDuration(180L).start();

            if(hasExtended()){
                closeDetailedView();
            }
        }

        /** Display extended info/interaction about a modpack */
        private void setStateDetailed(ModDetail detailedItem) {
            if(detailedItem != null) {
                setInstallEnabled(true);
                mExtendedErrorTextView.setVisibility(View.GONE);
                mVersionAdapter.setObjects(Arrays.asList(detailedItem.versionNames));
                mExtendedSpinner.setAdapter(mVersionAdapter);
            } else {
                // Keep the expanded panel visible so the user can actually read the
                // unavailable/error message instead of silently collapsing the row.
                setInstallEnabled(false);
                mExtendedSpinner.setAdapter(null);
                mVersionAdapter.setObjects(null);
                mExtendedErrorTextView.setVisibility(View.VISIBLE);
                openDetailedView();
            }
        }

        private void openDetailedView() {
            mExtendedLayout.setVisibility(View.VISIBLE);
            mDescription.setMaxLines(99);

            // We need to align to the longer section
            int futureBottom = mDescription.getBottom() + Tools.mesureTextviewHeight(mDescription) - mDescription.getHeight();
            ConstraintLayout.LayoutParams params = (ConstraintLayout.LayoutParams) mExtendedLayout.getLayoutParams();
            params.topToBottom = futureBottom > mIconView.getBottom() ? R.id.mod_body_textview : R.id.mod_thumbnail_imageview;
            mExtendedLayout.setLayoutParams(params);
        }

        private void closeDetailedView(){
            mExtendedLayout.setVisibility(View.GONE);
            mDescription.setMaxLines(3);
        }

        private void setDetailedStateDefault() {
            setInstallEnabled(false);
            mExtendedSpinner.setAdapter(mLoadingAdapter);
            mExtendedErrorTextView.setVisibility(View.GONE);
            openDetailedView();
        }

        private boolean hasExtended(){
            return mExtendedLayout != null;
        }

        private boolean isExtended(){
            return hasExtended() && mExtendedLayout.getVisibility() == View.VISIBLE;
        }

        private int getSourceDrawable(int apiSource) {
            switch (apiSource) {
                case Constants.SOURCE_CURSEFORGE:
                    return R.drawable.ic_curseforge;
                case Constants.SOURCE_MODRINTH:
                    return R.drawable.ic_modrinth;
                default:
                    throw new RuntimeException("Unknown API source");
            }
        }

        private void setInstallEnabled(boolean enabled) {
            mInstallEnabled = enabled;
            updateInstallButtonState();
        }

        private void updateInstallButtonState() {
            if(mExtendedButton != null)
                mExtendedButton.setEnabled(mInstallEnabled && !mTasksRunning);
        }
    }

    /**
     * The view holder used to hold the progress bar at the end of the list
     */
    private static class LoadingViewHolder extends RecyclerView.ViewHolder {
        public LoadingViewHolder(View view) {
            super(view);
        }
    }

    private class SearchApiTask implements SelfReferencingFuture.FutureInterface {
        private final SearchFilters mSearchFilters;
        private final SearchResult mPreviousResult;
        private final ModItem[] mBaseItems;
        private final long mGeneration;

        private SearchApiTask(SearchFilters searchFilters, SearchResult previousResult,
                              ModItem[] baseItems, long generation) {
            this.mSearchFilters = searchFilters;
            this.mPreviousResult = previousResult;
            this.mBaseItems = baseItems == null ? MOD_ITEMS_EMPTY : baseItems.clone();
            this.mGeneration = generation;
        }

        @SuppressLint("NotifyDataSetChanged")
        @Override
        public void run(Future<?> myFuture) {
            SearchResult result = null;
            ModItem[] resultItems = null;
            Exception failure = null;
            try {
                result = mModpackApi.searchMod(mSearchFilters, mPreviousResult);
                resultItems = result != null ? result.results : null;
                android.util.Log.i("VoidStoreDiag", "Adapter API returned: result=" + (result != null)
                        + ", items=" + (resultItems == null ? "null" : resultItems.length)
                        + ", total=" + (result == null ? -1 : result.totalResultCount));
                if (resultItems != null && resultItems.length > 0 && mPreviousResult != null) {
                    ModItem[] combined = new ModItem[resultItems.length + mBaseItems.length];
                    System.arraycopy(mBaseItems, 0, combined, 0, mBaseItems.length);
                    System.arraycopy(resultItems, 0, combined, mBaseItems.length, resultItems.length);
                    resultItems = combined;
                }
            } catch (Exception e) {
                failure = e;
                android.util.Log.w("ModItemAdapter", "Project search failed", e);
            }
            final SearchResult finalResult = result;
            final ModItem[] finalItems = resultItems;
            final Exception finalFailure = failure;
            Tools.runOnUiThread(() -> {
                if (myFuture.isCancelled() || mGeneration != mSearchGeneration) return;
                mTaskInProgress = null;
                if (finalFailure != null || finalItems == null) {
                    if (mPreviousResult == null) {
                        mModItems = MOD_ITEMS_EMPTY;
                        mLastPage = true;
                        notifyDataSetChanged();
                    } else {
                        // Stop automatic pagination after a failed page request;
                        // otherwise RecyclerView can immediately request it again.
                        mLastPage = true;
                        notifyItemRemoved(mModItems.length);
                    }
                    android.util.Log.e("VoidStoreDiag", "Adapter search failed: nullResult="
                            + (finalItems == null) + ", exception=" + finalFailure);
                    mSearchResultCallback.onSearchError(SearchResultCallback.ERROR_INTERNAL);
                    return;
                }
                if (finalItems.length == 0) {
                    if (mPreviousResult != null) {
                        mLastPage = true;
                        // The loading row at the end no longer exists.
                        notifyItemRemoved(mModItems.length);
                        mSearchResultCallback.onSearchFinished();
                        return;
                    }
                    mModItems = MOD_ITEMS_EMPTY;
                    mLastPage = true;
                    notifyDataSetChanged();
                    android.util.Log.w("VoidStoreDiag", "Adapter search completed with zero visible items");
                    mSearchResultCallback.onSearchError(SearchResultCallback.ERROR_NO_RESULTS);
                    return;
                }
                android.util.Log.i("VoidStoreDiag", "Adapter applying results: visible=" + finalItems.length
                        + ", providerTotal=" + finalResult.totalResultCount);
                mCurrentResult = finalResult;
                // Stop when the accumulated results reach the provider's advertised total.
                // This avoids an unnecessary empty request after the final Modrinth page.
                mLastPage = finalResult.results == null || finalResult.results.length == 0
                        || (finalResult.totalResultCount > 0
                        && mBaseItems.length + finalResult.results.length >= finalResult.totalResultCount);
                mSearchResultCallback.onSearchFinished();
                if (mPreviousResult != null) {
                    int oldLength = mModItems.length;
                    int addedCount = finalItems.length - oldLength;
                    mModItems = finalItems;
                    if (addedCount > 0) {
                        // The former loading row becomes the first new result;
                        // insert only the actual new results, not the moved loader.
                        notifyItemRangeInserted(oldLength, addedCount);
                    }
                } else {
                    mModItems = finalItems;
                    notifyDataSetChanged();
                }
            });
        }
    }

    public interface SearchResultCallback {
        int ERROR_INTERNAL = 0;
        int ERROR_NO_RESULTS = 1;
        void onSearchFinished();
        void onSearchError(int error);
    }
}
