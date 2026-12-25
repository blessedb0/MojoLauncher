package git.artdeell.mojo.services;

import android.content.Context;

import git.artdeell.voidlauncher.progress.VoidTaskCountListener;

public class ProgressServiceKeeper implements VoidTaskCountListener {
    private final Context context;
    public ProgressServiceKeeper(Context ctx) {
        this.context = ctx;
    }

    @Override
    public boolean onUpdateTaskCount(int taskCount) {
        if(taskCount > 0) ProgressService.startService(context);
        return false;
    }
}
