package git.artdeell.voidlauncher.instances.ui;

import android.app.Dialog;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;

import git.artdeell.mojo.R;
import git.artdeell.mojo.Tools;
import git.artdeell.mojo.instances.Instance;
import git.artdeell.voidlauncher.VoidApplication;
import git.artdeell.voidlauncher.instances.data.VoidInstanceRepository;

import java.io.IOException;

/** VOID-owned confirmation dialog for deleting the selected Minecraft instance. */
public class VoidDeleteConfirmDialogFragment extends DialogFragment {
    public static final String TAG = "VoidDeleteConfirmDialogFragment";
    private Instance mInstance;

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        VoidInstanceRepository repository = ((VoidApplication) requireContext().getApplicationContext())
                .getInstanceRepository();
        mInstance = repository.loadSelectedInstance();
        if (mInstance == null) dismiss();

        return new AlertDialog.Builder(requireContext(), R.style.VoidLauncher_AlertDialog)
                .setTitle(R.string.instance_delete)
                .setMessage(R.string.instance_delete_confirmation)
                .setPositiveButton(R.string.global_delete, (dialog, which) -> {
                    if (mInstance == null) return;
                    VoidInstanceIconProvider.dropIcon(mInstance);
                    Tools.removeCurrentFragment(requireActivity());
                    try {
                        repository.removeInstance(mInstance);
                    } catch (IOException e) {
                        Tools.showErrorRemote(e);
                    }
                })
                .setNegativeButton(R.string.global_no, null)
                .create();
    }
}
