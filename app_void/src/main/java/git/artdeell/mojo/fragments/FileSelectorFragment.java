package git.artdeell.mojo.fragments;

import android.app.AlertDialog;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.kdt.pickafile.FileListView;
import com.kdt.pickafile.FileSelectedListener;

import git.artdeell.mojo.R;
import git.artdeell.mojo.Tools;
import git.artdeell.mojo.extra.ExtraConstants;
import git.artdeell.mojo.extra.ExtraCore;

import java.io.File;

/**
 * Compatibility entry point for callers that still instantiate the historical
 * file-selector class. New VOID code should use VoidFileSelectorFragment.
 */
public class FileSelectorFragment extends git.artdeell.voidlauncher.files.ui.VoidFileSelectorFragment {
    public static final String TAG = "FileSelectorFragment";

    public FileSelectorFragment() {
        super();
    }
}
