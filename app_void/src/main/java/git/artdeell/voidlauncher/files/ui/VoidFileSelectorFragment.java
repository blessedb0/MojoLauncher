package git.artdeell.voidlauncher.files.ui;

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
 * VOID-owned file selector. Results are returned through Fragment Result API.
 *
 * The ExtraCore publication is retained as a compatibility adapter for
 * legacy screens that have not migrated to Fragment Results yet.
 */
public class VoidFileSelectorFragment extends Fragment {
    public static final String TAG = "VoidFileSelectorFragment";
    public static final String RESULT_REQUEST_KEY = "void_file_selector_result";
    public static final String RESULT_PATH = "selected_path";

    public static final String BUNDLE_SELECT_FOLDER = "select_folder";
    public static final String BUNDLE_SELECT_FILE = "select_file";
    public static final String BUNDLE_SHOW_FILE = "show_file";
    public static final String BUNDLE_SHOW_FOLDER = "show_folder";
    public static final String BUNDLE_ROOT_PATH = "root_path";

    private Button mSelectFolderButton, mCreateFolderButton;
    private FileListView mFileListView;
    private TextView mFilePathView;

    private boolean mSelectFolder = true;
    private boolean mShowFiles = true;
    private boolean mShowFolders = true;
    private String mRootPath = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
            ? Tools.DIR_GAME_NEW
            : Environment.getExternalStorageDirectory().getAbsolutePath();

    public VoidFileSelectorFragment() {
        super(R.layout.fragment_file_selector);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        bindViews(view);
        parseBundle();
        mSelectFolderButton.setVisibility(mSelectFolder ? View.VISIBLE : View.GONE);

        mFileListView.setShowFiles(mShowFiles);
        mFileListView.setShowFolders(mShowFolders);
        mFileListView.lockPathAt(new File(mRootPath));
        mFileListView.setDialogTitleListener(title -> mFilePathView.setText(removeLockPath(title)));
        mFileListView.refreshPath();

        mCreateFolderButton.setOnClickListener(v -> {
            final EditText editText = new EditText(getContext());
            new AlertDialog.Builder(getContext())
                    .setTitle(R.string.folder_dialog_insert_name)
                    .setView(editText)
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(R.string.folder_dialog_create, (dialog, which) -> {
                        File folder = new File(mFileListView.getFullPath(), editText.getText().toString());
                        boolean success = folder.mkdir();
                        if (success) {
                            mFileListView.listFileAt(new File(mFileListView.getFullPath(), editText.getText().toString()));
                        } else {
                            mFileListView.refreshPath();
                        }
                    }).show();
        });

        mSelectFolderButton.setOnClickListener(v -> publishSelection(
                removeLockPath(mFileListView.getFullPath().getAbsolutePath())
        ));

        mFileListView.setFileSelectedListener(new FileSelectedListener() {
            @Override
            public void onFileSelected(File file, String path) {
                publishSelection(removeLockPath(path));
            }
        });
    }

    private void publishSelection(String path) {
        Bundle result = new Bundle(1);
        result.putString(RESULT_PATH, path);
        getParentFragmentManager().setFragmentResult(RESULT_REQUEST_KEY, result);

        // Compatibility adapter for legacy consumers. VOID screens should use
        // the Fragment Result contract above.
        ExtraCore.setValue(ExtraConstants.FILE_SELECTOR, path);
        Tools.removeCurrentFragment(requireActivity());
    }

    private String removeLockPath(String path) {
        return path.replace(mRootPath, ".");
    }

    private void parseBundle() {
        Bundle bundle = getArguments();
        if (bundle == null) return;
        mSelectFolder = bundle.getBoolean(BUNDLE_SELECT_FOLDER, mSelectFolder);
        mShowFiles = bundle.getBoolean(BUNDLE_SHOW_FILE, mShowFiles);
        mShowFolders = bundle.getBoolean(BUNDLE_SHOW_FOLDER, mShowFolders);
        mRootPath = bundle.getString(BUNDLE_ROOT_PATH, mRootPath);
    }

    private void bindViews(@NonNull View view) {
        mSelectFolderButton = view.findViewById(R.id.file_selector_select_folder);
        mCreateFolderButton = view.findViewById(R.id.file_selector_create_folder);
        mFileListView = view.findViewById(R.id.file_selector);
        mFilePathView = view.findViewById(R.id.file_selector_current_path);
    }
}
