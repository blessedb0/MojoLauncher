package git.artdeell.mojo.modding.modpacks.imagecache;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import git.artdeell.mojo.utils.DownloadUtils;

import java.io.FileOutputStream;
import java.io.IOException;

class DownloadImageTask implements Runnable {
    private static final int MAX_ICON_DIMENSION = 256;
    private final ReadFromDiskTask mParentTask;
    private int mRetryCount;

    DownloadImageTask(ReadFromDiskTask parentTask) {
        this.mParentTask = parentTask;
        this.mRetryCount = 0;
    }

    @Override
    public void run() {
        boolean wasSuccessful = false;
        while (mRetryCount < 5 && !(wasSuccessful = runCatching())) {
            mRetryCount++;
        }
        if (wasSuccessful && !mParentTask.taskCancelled()) {
            mParentTask.iconCache.cacheLoaderPool.execute(mParentTask);
        }
    }

    public boolean runCatching() {
        Bitmap decodedBitmap = null;
        Bitmap resizedBitmap = null;
        try {
            IconCacheJanitor.waitForJanitorToFinish();
            DownloadUtils.downloadFile(mParentTask.imageUrl, mParentTask.cacheFile);

            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(mParentTask.cacheFile.getAbsolutePath(), bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false;

            int sampleSize = 1;
            while (Math.max(bounds.outWidth / sampleSize, bounds.outHeight / sampleSize)
                    > MAX_ICON_DIMENSION * 2) {
                sampleSize *= 2;
            }

            BitmapFactory.Options decodeOptions = new BitmapFactory.Options();
            decodeOptions.inSampleSize = sampleSize;
            decodeOptions.inPreferredConfig = Bitmap.Config.ARGB_8888;
            decodedBitmap = BitmapFactory.decodeFile(
                    mParentTask.cacheFile.getAbsolutePath(), decodeOptions);
            if (decodedBitmap == null) return false;

            int width = decodedBitmap.getWidth();
            int height = decodedBitmap.getHeight();
            if (width <= MAX_ICON_DIMENSION && height <= MAX_ICON_DIMENSION) {
                return true;
            }

            float scale = Math.min(
                    (float) MAX_ICON_DIMENSION / width,
                    (float) MAX_ICON_DIMENSION / height);
            resizedBitmap = Bitmap.createScaledBitmap(
                    decodedBitmap,
                    Math.max(1, Math.round(width * scale)),
                    Math.max(1, Math.round(height * scale)),
                    true);

            try (FileOutputStream output = new FileOutputStream(mParentTask.cacheFile)) {
                if (!resizedBitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                    return false;
                }
                output.flush();
            }
            return true;
        } catch (IOException | RuntimeException e) {
            e.printStackTrace();
            return false;
        } finally {
            if (resizedBitmap != null && resizedBitmap != decodedBitmap) {
                resizedBitmap.recycle();
            }
            if (decodedBitmap != null && !decodedBitmap.isRecycled()) {
                decodedBitmap.recycle();
            }
        }
    }
}
