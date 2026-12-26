package git.artdeell.voidlauncher.instances.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import git.artdeell.mojo.R;
import git.artdeell.mojo.Tools;
import git.artdeell.voidlauncher.instances.ui.VoidDeleteConfirmDialogFragment;
import git.artdeell.mojo.game.renderer.RendererCache;
import git.artdeell.mojo.instances.Instance;
import git.artdeell.voidlauncher.VoidApplication;
import git.artdeell.mojo.multirt.RTSpinnerAdapter;
import git.artdeell.voidlauncher.files.ui.VoidFileSelectorFragment;
import git.artdeell.voidlauncher.runtime.VoidRuntimeDescriptor;
import git.artdeell.voidlauncher.runtime.VoidRuntimeManager;

import git.artdeell.mojo.utils.profiles.VersionSelectorDialog;
import git.artdeell.mojo.utils.CropperUtils;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class VoidInstanceEditorFragment extends Fragment implements CropperUtils.CropperReceiver {
    public static final String TAG = "VoidInstanceEditorFragment";

    private Instance mInstance;
    private String mSelectedControlLayout;
    private Button mSaveButton, mDeleteButton, mControlSelectButton, mVersionSelectButton, mContentManagerButton;
    private Spinner mDefaultRuntime, mDefaultRenderer;
    private EditText mDefaultName, mDefaultJvmArgument;
    private TextView mDefaultVersion, mDefaultControl;
    private ImageView mInstanceIcon;
    private CheckBox mSharedDataCheckbox;
    private int mRecommendedIconSize;
    private final ActivityResultLauncher<?> mCropperLauncher = CropperUtils.registerCropper(this, this);

    private List<String> mRenderNames;

    public VoidInstanceEditorFragment() {
        super(R.layout.fragment_instance_editor);
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getParentFragmentManager().setFragmentResultListener(
                VoidFileSelectorFragment.RESULT_REQUEST_KEY,
                this,
                (requestKey, result) -> {
                    String selectedPath = result.getString(VoidFileSelectorFragment.RESULT_PATH);
                    if (selectedPath != null) {
                        mSelectedControlLayout = selectedPath;
                        if (mDefaultControl != null) mDefaultControl.setText(selectedPath);
                    }
                }
        );
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return super.onCreateView(inflater, container, savedInstanceState);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        bindViews(view);

        RendererCache list = RendererCache.getCompatibleRenderers(view.getContext());
        mRenderNames = list.rendererIds;
        List<String> renderList = new ArrayList<>(list.rendererDisplayNames.length + 1);
        renderList.addAll(Arrays.asList(list.rendererDisplayNames));
        renderList.add(view.getContext().getString(R.string.global_default));
        mDefaultRenderer.setAdapter(new ArrayAdapter<>(view.getContext(), R.layout.item_simple_list_1, renderList));

        mSaveButton.setOnClickListener(v -> {
            VoidInstanceIconProvider.dropIcon(mInstance);
            save();
            Tools.backToMainMenu(requireActivity());
        });

        mContentManagerButton.setOnClickListener(v -> {
            if (mInstance != null) VoidInstanceContentManager.show(requireContext(), mInstance);
        });

        mDeleteButton.setOnClickListener(v -> {
            VoidDeleteConfirmDialogFragment dialogFragment = new VoidDeleteConfirmDialogFragment();
            dialogFragment.show(getChildFragmentManager(), "delete_dialog_confirm");
        });

        View.OnClickListener controlSelectListener = getControlSelectListener();
        mControlSelectButton.setOnClickListener(controlSelectListener);
        mDefaultControl.setOnClickListener(controlSelectListener);

        View.OnClickListener versionSelectListener = getVersionSelectListener();
        mVersionSelectButton.setOnClickListener(versionSelectListener);
        mDefaultVersion.setOnClickListener(versionSelectListener);

        mInstanceIcon.setOnClickListener(v -> {
            mRecommendedIconSize = Math.max(v.getWidth(), v.getHeight());
            CropperUtils.startCropper(mCropperLauncher);
        });

        mSharedDataCheckbox.setOnCheckedChangeListener((v, checked) -> {
            mInstance.sharedData = checked;
            int text = checked ? R.string.instance_shared_data_on : R.string.instance_shared_data_off;
            mSharedDataCheckbox.setText(text);
        });

        Instance selectedInstance = ((VoidApplication) requireContext().getApplicationContext())
                .getInstanceRepository().loadSelectedInstance();
        Context context = view.getContext();
        if (selectedInstance == null) {
            Toast.makeText(context, R.string.no_instance, Toast.LENGTH_LONG).show();
            getParentFragmentManager().popBackStack();
        } else {
            loadValues(selectedInstance, context);
        }
    }

    private View.OnClickListener getControlSelectListener() {
        return v -> {
            Bundle bundle = new Bundle(3);
            bundle.putBoolean(VoidFileSelectorFragment.BUNDLE_SELECT_FOLDER, false);
            bundle.putString(VoidFileSelectorFragment.BUNDLE_ROOT_PATH, Tools.CTRLMAP_PATH);

            Tools.swapFragment(requireActivity(),
                    VoidFileSelectorFragment.class, VoidFileSelectorFragment.TAG, bundle);
        };
    }

    private View.OnClickListener getVersionSelectListener() {
        return v -> VersionSelectorDialog.openForInstance(v.getContext(), (id, snapshot) -> mDefaultVersion.setText(id));
    }

    private static String nullToEmpty(String in) {
        return in == null ? "" : in;
    }

    private void loadValues(@NonNull Instance instance, @NonNull Context context) {
        mInstance = instance;
        mInstanceIcon.setImageDrawable(VoidInstanceIconProvider.fetchIcon(getResources(), instance));

        List<VoidRuntimeDescriptor> runtimes = VoidRuntimeManager.getRuntimes(new java.io.File(Tools.MULTIRT_HOME));
        int jvmIndex = -1;
        if (instance.selectedRuntime != null) {
            jvmIndex = runtimes.indexOf(new VoidRuntimeDescriptor(instance.selectedRuntime));
        }
        mDefaultRuntime.setAdapter(new RTSpinnerAdapter(context, runtimes));
        if (jvmIndex == -1) jvmIndex = runtimes.size() - 1;
        mDefaultRuntime.setSelection(jvmIndex);

        int rendererIndex = mRenderNames.indexOf(instance.getLaunchRenderer());
        if (rendererIndex == -1) rendererIndex = mDefaultRenderer.getAdapter().getCount() - 1;
        mDefaultRenderer.setSelection(rendererIndex);

        mDefaultVersion.setText(instance.versionId);
        mDefaultJvmArgument.setText(nullToEmpty(instance.jvmArgs));
        mDefaultName.setText(nullToEmpty(instance.name));
        mDefaultControl.setText(mSelectedControlLayout == null ? nullToEmpty(instance.controlLayout) : mSelectedControlLayout);
        mSharedDataCheckbox.setChecked(instance.sharedData);
    }

    private void bindViews(@NonNull View view) {
        mDefaultControl = view.findViewById(R.id.vprof_editor_ctrl_spinner);
        mDefaultRuntime = view.findViewById(R.id.vprof_editor_spinner_runtime);
        mDefaultRenderer = view.findViewById(R.id.vprof_editor_instance_renderer);
        mDefaultVersion = view.findViewById(R.id.vprof_editor_version_spinner);

        mDefaultName = view.findViewById(R.id.vprof_editor_instance_name);
        mDefaultJvmArgument = view.findViewById(R.id.vprof_editor_jre_args);

        mSaveButton = view.findViewById(R.id.vprof_editor_save_button);
        mDeleteButton = view.findViewById(R.id.vprof_editor_delete_button);
        mContentManagerButton = view.findViewById(R.id.vprof_editor_content_manager_button);
        mControlSelectButton = view.findViewById(R.id.vprof_editor_ctrl_button);
        mVersionSelectButton = view.findViewById(R.id.vprof_editor_version_button);
        mInstanceIcon = view.findViewById(R.id.vprof_editor_instance_icon);
        mSharedDataCheckbox = view.findViewById(R.id.vprof_editor_data_checkbox_container);
    }

    private void save() {
        mInstance.versionId = mDefaultVersion.getText().toString();
        mInstance.controlLayout = mDefaultControl.getText().toString();
        mInstance.jvmArgs = mDefaultJvmArgument.getText().toString();

        String newName = mDefaultName.getText().toString();
        if (mInstance.controlLayout.isEmpty()) mInstance.controlLayout = null;
        if (mInstance.jvmArgs.isEmpty()) mInstance.jvmArgs = null;

        VoidRuntimeDescriptor selectedRuntime = (VoidRuntimeDescriptor) mDefaultRuntime.getSelectedItem();
        mInstance.selectedRuntime = (selectedRuntime.name.equals("<Default>") || selectedRuntime.versionString == null)
                ? null : selectedRuntime.name;

        if (mDefaultRenderer.getSelectedItemPosition() == mRenderNames.size()) mInstance.renderer = null;
        else mInstance.renderer = mRenderNames.get(mDefaultRenderer.getSelectedItemPosition());

        try {
            if (!newName.isEmpty() && !newName.equals(mInstance.name))
                ((VoidApplication) requireContext().getApplicationContext())
                        .getInstanceRepository().renameInstanceDirectory(mInstance, newName);
            mInstance.name = newName;
            mInstance.write();
        } catch (Exception e) {
            Tools.showErrorRemote(e);
        }
    }

    @Override
    public float getAspectRatio() {
        return 1f;
    }

    @Override
    public int getTargetMaxSide() {
        return mRecommendedIconSize;
    }

    @Override
    public void onCropped(Bitmap contentBitmap) {
        mInstanceIcon.setImageBitmap(contentBitmap);
        Log.i("bitmap", "w=" + contentBitmap.getWidth() + " h=" + contentBitmap.getHeight());
        try {
            mInstance.encodeNewIcon(contentBitmap);
        } catch (IOException e) {
            Tools.showErrorRemote(e);
        }
    }

    @Override
    public void onFailed(Exception exception) {
        Tools.showErrorRemote(exception);
    }
}
