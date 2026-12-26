package git.artdeell.voidlauncher;

import static android.content.Intent.FLAG_ACTIVITY_NEW_TASK;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.os.Build;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.preference.PreferenceManager;
import androidx.core.app.ActivityCompat;

import git.artdeell.mojo.Tools;
import git.artdeell.voidlauncher.auth.accounts.VoidAccountRepository;
import git.artdeell.voidlauncher.instances.data.VoidInstanceRepository;

import git.artdeell.mojo.FatalErrorActivity;
import git.artdeell.mojo.BuildConfig;
import git.artdeell.mojo.R;
import git.artdeell.mojo.utils.lifecycle.ContextExecutor;
import git.artdeell.voidlauncher.preferences.VoidVoidLauncherPreferences;
import git.artdeell.mojo.tasks.AsyncAssetManager;
import git.artdeell.mojo.utils.FileUtils;
import git.artdeell.mojo.utils.LocaleUtils;

import java.io.File;
import java.io.PrintStream;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

public class VoidApplication extends Application {
    private static volatile VoidApplication sInstance;
    private volatile VoidAccountRepository mAccountRepository;
    private volatile VoidInstanceRepository mInstanceRepository;

    public static VoidApplication getInstance() {
        VoidApplication instance = sInstance;
        if (instance == null) throw new IllegalStateException("VoidApplication has not been created");
        return instance;
    }

    public VoidInstanceRepository getInstanceRepository() {
        VoidInstanceRepository repository = mInstanceRepository;
        if (repository != null) return repository;
        synchronized (this) {
            repository = mInstanceRepository;
            if (repository == null) {
                SharedPreferences preferences = VoidLauncherPreferences.DEFAULT_PREF;
                if (preferences == null) {
                    preferences = PreferenceManager.getDefaultSharedPreferences(this);
                    VoidLauncherPreferences.DEFAULT_PREF = preferences;
                }
                File gameHome = Tools.DIR_GAME_HOME != null
                        ? new File(Tools.DIR_GAME_HOME)
                        : new File(getFilesDir(), "game");
                repository = new VoidInstanceRepository(gameHome, preferences);
                mInstanceRepository = repository;
            }
        }
        return repository;
    }

    public VoidAccountRepository getAccountRepository() {
        VoidAccountRepository repository = mAccountRepository;
        if (repository != null) return repository;
        synchronized (this) {
            repository = mAccountRepository;
            if (repository == null) {
                SharedPreferences preferences = VoidLauncherPreferences.DEFAULT_PREF;
                if (preferences == null) {
                    preferences = PreferenceManager.getDefaultSharedPreferences(this);
                    VoidLauncherPreferences.DEFAULT_PREF = preferences;
                }
                File accountDirectory = Tools.DIR_ACCOUNT_NEW != null
                        ? new File(Tools.DIR_ACCOUNT_NEW)
                        : new File(getFilesDir().getParentFile(), "accounts");
                File cacheDirectory = Tools.DIR_CACHE != null ? Tools.DIR_CACHE : getCacheDir();
                repository = new VoidAccountRepository(accountDirectory, cacheDirectory, preferences);
                mAccountRepository = repository;
            }
        }
        return repository;
    }
	public static final String CRASH_REPORT_TAG = "VoidCrashReport";
	public static final ExecutorService sExecutorService = new ThreadPoolExecutor(4, 4, 500, TimeUnit.MILLISECONDS,  new LinkedBlockingQueue<>());

	private void installFatalErrorHandler() {
		Thread.setDefaultUncaughtExceptionHandler((thread, th) -> {
			boolean storagePermAllowed = (Build.VERSION.SDK_INT < 23 || Build.VERSION.SDK_INT >= 29 ||
					ActivityCompat.checkSelfPermission(VoidApplication.this, android.Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED) && Tools.checkStorageRoot(VoidApplication.this);
			File crashFile = new File(storagePermAllowed ? Tools.DIR_GAME_HOME : Tools.DIR_DATA, "latestcrash.txt");
			try {
				// Write to file, since some devices may not able to show error
				FileUtils.ensureParentDirectory(crashFile);
				PrintStream crashStream = new PrintStream(crashFile);
				crashStream.append(getString(R.string.app_short_name)).append(" crash report\n");
				SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US);
				crashStream.append(" - Time: ").append(sdf.format(new Date())).append("\n");
				crashStream.append(" - Device: ").append(Build.PRODUCT).append(" ").append(Build.MODEL).append("\n");
				crashStream.append(" - Android version: ").append(Build.VERSION.RELEASE).append("\n");
				crashStream.append(" - Launcher version: " + BuildConfig.VERSION_NAME + "\n");
				crashStream.append(" - Build type: " + BuildConfig.BUILD_TYPE + "\n");
				crashStream.append(" - Crash stack trace:\n");
				crashStream.append(Log.getStackTraceString(th));
				crashStream.close();
			} catch (Throwable throwable) {
				Log.e(CRASH_REPORT_TAG, " - Exception attempt saving crash stack trace:", throwable);
				Log.e(CRASH_REPORT_TAG, " - The crash stack trace was:", th);
			}

			FatalErrorActivity.showError(VoidApplication.this, crashFile.getAbsolutePath(), storagePermAllowed, th);
			Tools.fullyExit();
		});
	}

	@Override
	public void onCreate() {
        sInstance = this;
        if (VoidLauncherPreferences.DEFAULT_PREF == null) {
            VoidLauncherPreferences.DEFAULT_PREF = PreferenceManager.getDefaultSharedPreferences(this);
        }
		ContextExecutor.setApplication(this);
		// Disable fatal errors on gplay. This is necessary so that google can collect crash report data and send it to me
		// (where i can find the cause and fix it)
        //noinspection ConstantValue
        if(!BuildConfig.BUILD_TYPE.equals("gplay")) installFatalErrorHandler();
		
		try {
			super.onCreate();
			if(Tools.checkStorageRoot(this)){
				// Implicitly initializes early constants and storage constants.
				// Required to run the main activity properly.
				VoidLauncherPreferences.loadPreferences(this);
			} else {
				// In other cases, only initialize enough for the basicmost basics to work
				// and not explode.
				Tools.initEarlyConstants(this);
			}
			Tools.DEVICE_ARCHITECTURE = VoidArchitecture.getDeviceArchitecture();
			//Force x86 lib directory for Asus x86 based zenfones
			if(VoidArchitecture.isx86Device() && VoidArchitecture.is32BitsDevice()) {
				String originalJNIDirectory = getApplicationInfo().nativeLibraryDir;
				getApplicationInfo().nativeLibraryDir = originalJNIDirectory.substring(0,
								originalJNIDirectory.lastIndexOf("/"))
						.concat("/x86");
			}
			AsyncAssetManager.unpackRuntime(getAssets());
		} catch (Throwable throwable) {
			Intent ferrorIntent = new Intent(this, FatalErrorActivity.class);
			ferrorIntent.putExtra("throwable", throwable);
			ferrorIntent.setFlags(FLAG_ACTIVITY_NEW_TASK);
			startActivity(ferrorIntent);
		}
	}

	@Override
	public void onTerminate() {
		super.onTerminate();
        if (sInstance == this) sInstance = null;
		ContextExecutor.clearApplication();
	}

	@Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(LocaleUtils.setLocale(base));
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        LocaleUtils.setLocale(this);
    }
}
