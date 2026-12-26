package git.artdeell.voidlauncher.ui.launcher;

import git.artdeell.voidlauncher.ui.base.VoidBaseActivity;
import git.artdeell.mojo.R;
import git.artdeell.mojo.Tools;

import static android.content.res.Configuration.ORIENTATION_PORTRAIT;
import android.Manifest;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.system.Os;
import android.view.View;
import android.widget.ImageButton;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentContainerView;
import androidx.fragment.app.FragmentManager;

import com.kdt.mcgui.ProgressLayout;

import git.artdeell.voidlauncher.auth.accounts.Account;
import git.artdeell.mojo.extra.ExtraConstants;
import git.artdeell.mojo.extra.ExtraCore;
import git.artdeell.mojo.JVersionList;
import git.artdeell.mojo.extra.ExtraListener;
import git.artdeell.voidlauncher.ui.home.VoidHomeFragment;
import git.artdeell.voidlauncher.ui.home.VoidHomeHost;
import git.artdeell.voidlauncher.ui.auth.MicrosoftLoginFragment;
import git.artdeell.voidlauncher.ui.auth.SelectAuthFragment;
import git.artdeell.voidlauncher.ui.auth.VoidAccountSpinner;
import git.artdeell.voidlauncher.VoidApplication;
import git.artdeell.voidlauncher.controls.ui.VoidCustomControlsActivity;
import git.artdeell.voidlauncher.ui.auth.VoidAuthenticationHost;
import git.artdeell.voidlauncher.auth.AuthType;
import git.artdeell.mojo.instances.Instance;
import git.artdeell.voidlauncher.instances.install.VoidInstanceInstaller;

import git.artdeell.mojo.utils.lifecycle.ContextAwareDoneListener;
import git.artdeell.mojo.utils.lifecycle.ContextExecutor;
import git.artdeell.mojo.modding.modpacks.imagecache.IconCacheJanitor;
import git.artdeell.voidlauncher.preferences.VoidLauncherPreferences;
import git.artdeell.voidlauncher.ui.preferences.VoidPreferenceFragment;
import git.artdeell.voidlauncher.ui.preferences.VoidPreferenceHost;
import git.artdeell.voidlauncher.progress.VoidTaskCountListener;
import git.artdeell.voidlauncher.progress.VoidProgressManager;
import git.artdeell.voidlauncher.ui.VoidNavigationController;
import git.artdeell.mojo.services.ProgressServiceKeeper;
import git.artdeell.mojo.tasks.mojson.MoJsonExtras;
import git.artdeell.mojo.tasks.AsyncVersionList;
import git.artdeell.mojo.tasks.mojson.MoJsonDownloader;
import git.artdeell.mojo.utils.NotificationUtils;

public class VoidLauncherActivity extends VoidBaseActivity implements VoidPreferenceHost, VoidHomeHost, VoidAuthenticationHost {
    public static final String SETTING_FRAGMENT_TAG = "SETTINGS_FRAGMENT";

    private FragmentContainerView mFragmentView;
    private ImageButton mSettingsButton;
    private VoidNavigationController mVoidNavigationController;
    private ProgressLayout mProgressLayout;
    private ProgressServiceKeeper mProgressServiceKeeper;
    private NotificationManager mNotificationManager;
    private boolean mFragmentCallbacksRegistered;
    private static ActivityResultLauncher<String> mRequestPermissionLauncher;

    /* Allows to switch from one button "type" to another */
    private final FragmentManager.FragmentLifecycleCallbacks mFragmentCallbackListener = new FragmentManager.FragmentLifecycleCallbacks() {
        @Override
        public void onFragmentResumed(@NonNull FragmentManager fm, @NonNull Fragment f) {
            if (mSettingsButton != null) {
                mSettingsButton.setImageDrawable(ContextCompat.getDrawable(getBaseContext(), f instanceof VoidHomeFragment
                        ? R.drawable.void_ic_settings : R.drawable.void_ic_display));
            }
            updateVoidNavigationSelection(f);
        }
    };

    /* Listener for the settings fragment */
    private final View.OnClickListener mSettingButtonListener = v -> {
        FragmentManager manager = getSupportFragmentManager();
        if(manager.isStateSaved()) return;
        Fragment fragment = manager.findFragmentById(mFragmentView.getId());
        if(fragment instanceof VoidHomeFragment){
            Tools.swapFragment(this, VoidPreferenceFragment.class, SETTING_FRAGMENT_TAG, null);
        } else{
            // The setting button doubles as a home button now
            Tools.backToMainMenu(this);
        }
    };

    private final ExtraListener<Boolean> mLaunchGameListener = (key, value) -> {
        launchSelectedInstance();
        return false;
    };

    /** Direct VOID home-screen action; the event listener remains as a compatibility adapter. */
    private void launchSelectedInstance() {
        if(!ProgressLayout.ensureNoOngoingTasks(this)) return;

        Instance selectedInstance = VoidApplication.getInstance().getInstanceRepository().loadSelectedInstance();

        if(selectedInstance == null) {
            Toast.makeText(this, R.string.no_instance, Toast.LENGTH_LONG).show();
            return;
        }

        if(selectedInstance.installer != null) {
            selectedInstance.installer.start();
            return;
        }

        if (!Tools.isValidString(selectedInstance.versionId)){
            Toast.makeText(this, R.string.error_no_version, Toast.LENGTH_LONG).show();
            return;
        }

        if(VoidApplication.getInstance().getAccountRepository().getCurrent() == null){
            Toast.makeText(this, R.string.no_saved_accounts, Toast.LENGTH_LONG).show();
            onAuthenticationMethodRequested();
            return;
        }
        String normalizedVersionId = MoJsonExtras.normalizeVersionId(selectedInstance.versionId);
        JVersionList.Version mcVersion = MoJsonExtras.getListedVersion(normalizedVersionId);
        new MoJsonDownloader().start(
                this.getAssets(),
                mcVersion,
                normalizedVersionId,
                new ContextAwareDoneListener(this, normalizedVersionId)
        );
        return;
    
    }

    @Override
    public void requestGameLaunch() {
        launchSelectedInstance();
    }

    @Override
    public void refreshAccountSpinner() {
        VoidAccountSpinner spinner = findViewById(R.id.account_spinner);
        if (spinner != null) spinner.reloadAccounts();
    }

    @Override
    public void onAuthorizationCode(AuthType authType, String authorizationResult) {
        VoidAccountSpinner spinner = findViewById(R.id.account_spinner);
        if (spinner != null) spinner.onAuthorizationCode(authType, authorizationResult);
    }

    @Override
    public void onLocalAccountRequested(String username) {
        VoidAccountSpinner spinner = findViewById(R.id.account_spinner);
        if (spinner != null) spinner.onLocalAccountRequested(username);
    }

    @Override
    public void onAuthenticationMethodRequested() {
        FragmentManager manager = getSupportFragmentManager();
        if (manager.isStateSaved()) return;
        Fragment fragment = manager.findFragmentById(mFragmentView.getId());
        if (!(fragment instanceof VoidHomeFragment)) return;
        Tools.swapFragment(this, SelectAuthFragment.class, SelectAuthFragment.TAG, null);
    }

    private final VoidTaskCountListener mDoubleLaunchPreventionListener = taskCount -> {
        // Hide the notification that starts the game if there are tasks executing.
        // Prevents the user from trying to launch the game with tasks ongoing.
        if(taskCount > 0) {
            Tools.runOnUiThread(() ->
                    mNotificationManager.cancel(NotificationUtils.NOTIFICATION_ID_GAME_START)
            );
        }
        return false;
    };
    @Override
    protected boolean shouldIgnoreNotch() {
        return getResources().getConfiguration().orientation == ORIENTATION_PORTRAIT;
    }

    @Override
    public boolean setFullscreen() {
        return false;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_void_launcher);
        MoJsonDownloader.prepareSubstitutionMap(getAssets());

        try {
            Os.setenv("TMPDIR", Tools.DIR_CACHE.getAbsolutePath(), true);
         }
        catch (Exception e) {
            throw new RuntimeException(e);
        }

        IconCacheJanitor.runJanitor();

        getWindow().setBackgroundDrawable(null);
        bindViews();
        mRequestPermissionLauncher = this.registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                isAllowed -> {
                    if(!isAllowed) Tools.runOnUiThread(() -> Toast.makeText(this, R.string.notification_permission_toast, Toast.LENGTH_LONG).show());
                }
        );
        checkNotificationPermission();

        mNotificationManager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        VoidProgressManager.addTaskCountListener(mDoubleLaunchPreventionListener);
        VoidProgressManager.addTaskCountListener((mProgressServiceKeeper = new ProgressServiceKeeper(this)));

        mSettingsButton.setOnClickListener(mSettingButtonListener);
        bindVoidNavigation();
        VoidProgressManager.addTaskCountListener(mProgressLayout);

        ExtraCore.addExtraListener(ExtraConstants.LAUNCH_GAME, mLaunchGameListener);

        new AsyncVersionList().getVersionList(versions -> ExtraCore.setValue(ExtraConstants.RELEASE_TABLE, versions));

        mProgressLayout.observe(ProgressLayout.DOWNLOAD_GAME);
        mProgressLayout.observe(ProgressLayout.UNPACK_RUNTIME);
        mProgressLayout.observe(ProgressLayout.INSTALL_MODPACK);
        mProgressLayout.observe(ProgressLayout.AUTHENTICATE);
        mProgressLayout.observe(ProgressLayout.DOWNLOAD_VERSION_LIST);
        mProgressLayout.observe(ProgressLayout.INSTANCE_INSTALL);
        mProgressLayout.observe(ProgressLayout.DATA_MIGRATION);
    }

    @Override
    protected void onResume() {
        super.onResume();
        ContextExecutor.setActivity(this);
        VoidInstanceInstaller.postInstallCheck(this);
    }

    @Override
    protected void onPause() {
        super.onPause();
        ContextExecutor.clearActivity();
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (!mFragmentCallbacksRegistered) {
            getSupportFragmentManager().registerFragmentLifecycleCallbacks(mFragmentCallbackListener, true);
            mFragmentCallbacksRegistered = true;
        }
    }

    @Override
    protected void onStop() {
        if (mFragmentCallbacksRegistered) {
            getSupportFragmentManager().unregisterFragmentLifecycleCallbacks(mFragmentCallbackListener);
            mFragmentCallbacksRegistered = false;
        }
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        mProgressLayout.cleanUpObservers();
        VoidProgressManager.removeTaskCountListener(mProgressLayout);
        VoidProgressManager.removeTaskCountListener(mProgressServiceKeeper);
        ExtraCore.removeExtraListenerFromValue(ExtraConstants.LAUNCH_GAME, mLaunchGameListener);

    }

    /** Custom implementation to feel more natural when a backstack isn't present */
    @Override
    public void onBackPressed() {
        MicrosoftLoginFragment fragment = (MicrosoftLoginFragment) getVisibleFragment(MicrosoftLoginFragment.TAG);
        if(fragment != null){
            if(fragment.canGoBack()){
                fragment.goBack();
                return;
            }
        }

        super.onBackPressed();
    }

    @SuppressWarnings("SameParameterValue")
    private Fragment getVisibleFragment(String tag){
        Fragment fragment = getSupportFragmentManager().findFragmentByTag(tag);
        if(fragment != null && fragment.isVisible()) {
            return fragment;
        }
        return null;
    }

    @SuppressWarnings("unused")
    private Fragment getVisibleFragment(int id){
        Fragment fragment = getSupportFragmentManager().findFragmentById(id);
        if(fragment != null && fragment.isVisible()) {
            return fragment;
        }
        return null;
    }

    @Override
    public void askForPermission(int minApi, final String permission) {
        if(Build.VERSION.SDK_INT < minApi) return;
        mRequestPermissionLauncher.launch(permission);
    }
    @Override
    public boolean checkForPermission(int minApi, final String permission) {
        return Build.VERSION.SDK_INT < minApi ||
                ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_DENIED;
    }
    @Override
    public boolean checkForPermissionRationale(int minApi, final String permission) {
        return checkForPermission(minApi, permission) || ActivityCompat.shouldShowRequestPermissionRationale(this, permission);
    }

    @Override
    public void onPreferenceBackRequested() {
        onBackPressed();
    }

    private void checkNotificationPermission() {
        if(VoidLauncherPreferences.PREF_SKIP_NOTIFICATION_PERMISSION_CHECK ||
            this.checkForPermission(33, Manifest.permission.POST_NOTIFICATIONS)) {
            return;
        }
        showNotificationPermissionReasoning();
    }

    // Call async
    private void checkPreviousInstalls(){
        final String[] packages = {"git.artdeell.mojo", "git.artdeell.mojo.debug", "git.artdeell.mojo.pub"};
        for(String s : packages){
            Intent i = getPackageManager().getLaunchIntentForPackage(s);
            if(i == null) continue;
            Tools.runOnUiThread(() ->
                    new AlertDialog.Builder(this)
                        .setTitle(R.string.migration_progress_warning_title)
                        .setMessage(R.string.migration_notice)
                        .setPositiveButton(android.R.string.ok, (d, button) -> VoidLauncherPreferences.DEFAULT_PREF.edit().putBoolean("migrationNotice", false).apply())
                        .setOnDismissListener(d -> VoidLauncherPreferences.PREF_MIGRATION_NOTICE = false)
                        .show());
            break;
        }
    }

    private void showNotificationPermissionReasoning() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.notification_permission_dialog_title)
                .setMessage(R.string.notification_permission_dialog_text)
                .setPositiveButton(android.R.string.ok, (d, w) ->
                        askForPermission(33, Manifest.permission.POST_NOTIFICATIONS))
                .setNegativeButton(android.R.string.cancel, (d, w)-> handleNoNotificationPermission())
                .show();
    }

    private void handleNoNotificationPermission() {
        VoidLauncherPreferences.PREF_SKIP_NOTIFICATION_PERMISSION_CHECK = true;
        VoidLauncherPreferences.DEFAULT_PREF.edit()
                .putBoolean(VoidLauncherPreferences.PREF_KEY_SKIP_NOTIFICATION_CHECK, true)
                .apply();
    }

    /**
     * Keep the landscape sidebar in sync with the fragment actually displayed.
     * The selected state must never be hard-coded to Home while the Store is open.
     */
    private void updateVoidNavigationSelection(@NonNull Fragment fragment) {
        if (mVoidNavigationController == null) return;
        int selectedItem = fragment instanceof VoidHomeFragment ? R.id.void_nav_home
                : fragment instanceof git.artdeell.voidlauncher.store.ui.VoidStoreFragment ? R.id.void_nav_store
                : fragment instanceof VoidPreferenceFragment ? R.id.void_nav_settings
                : View.NO_ID;
        mVoidNavigationController.select(selectedItem);
    }

    /** Bind the VOID-owned navigation controller to the existing launcher actions. */
    private void bindVoidNavigation() {
        mVoidNavigationController = new VoidNavigationController(findViewById(android.R.id.content));
        mVoidNavigationController.bind(new VoidNavigationController.Actions() {
            @Override public void onHome() {
                Fragment current = getSupportFragmentManager().findFragmentById(mFragmentView.getId());
                if (!(current instanceof VoidHomeFragment)) mSettingsButton.performClick();
            }
            @Override public void onInstances() {
                Fragment current = getSupportFragmentManager().findFragmentById(mFragmentView.getId());
                if (current instanceof VoidHomeFragment) {
                    ((VoidHomeFragment) current).openInstanceManager();
                } else {
                    Toast.makeText(VoidLauncherActivity.this, R.string.void_return_home_for_instances, Toast.LENGTH_SHORT).show();
                }
            }
            @Override public void onStore() {
                Tools.swapFragment(VoidLauncherActivity.this, git.artdeell.voidlauncher.store.ui.VoidStoreFragment.class,
                        git.artdeell.voidlauncher.store.ui.VoidStoreFragment.TAG, null);
            }
            @Override public void onControls() {
                startActivity(new Intent(VoidLauncherActivity.this, VoidCustomControlsActivity.class));
            }
            @Override public void onSettings() {
                mSettingsButton.performClick();
            }
        });
    }

    private void bindViews(){
        mFragmentView = findViewById(R.id.container_fragment);
        mSettingsButton = findViewById(R.id.setting_button);
        mProgressLayout = findViewById(R.id.progress_layout);
    }
}
