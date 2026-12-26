package git.artdeell.mojo.utils.profiles;

import android.content.Context;
import android.view.ContextThemeWrapper;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ExpandableListView;
import android.widget.ListView;

import androidx.appcompat.app.AlertDialog;

import git.artdeell.mojo.JVersionList;
import git.artdeell.mojo.R;
import git.artdeell.mojo.extra.ExtraConstants;
import git.artdeell.mojo.extra.ExtraCore;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Version pickers with separate policies for the Store filter and instance editor.
 *
 * The Store filter is intentionally limited to stable releases. Instance editing
 * must retain the full launcher picker, including installed versions and the
 * release, snapshot, old beta and old alpha groups.
 */
public final class VersionSelectorDialog {
    private VersionSelectorDialog() {
    }

    /** Stable numbered releases only; used exclusively by the Store search filter. */
    public static void openForStoreFilter(Context context, VersionSelectorListener listener) {
        JVersionList versionList = getVersionList();
        List<JVersionList.Version> versions = new ArrayList<>();
        if (versionList != null && versionList.versions != null) {
            for (JVersionList.Version version : versionList.versions) {
                if (version == null || version.id == null) continue;
                if (!"release".equals(version.type)) continue;
                versions.add(version);
            }
        }

        // Mojang's list is normally newest-first; keep deterministic newest-first order.
        Collections.sort(versions, (left, right) -> {
            String a = left.releaseTime == null ? "" : left.releaseTime;
            String b = right.releaseTime == null ? "" : right.releaseTime;
            return b.compareTo(a);
        });

        String[] labels = new String[versions.size()];
        for (int i = 0; i < versions.size(); i++) {
            labels[i] = versions.get(i).id;
        }

        Context themedContext = new ContextThemeWrapper(context, R.style.VoidLauncher_AlertDialog);
        AlertDialog dialog = new AlertDialog.Builder(themedContext)
                .setTitle("Versão do Minecraft")
                .setItems(labels, (selectionDialog, which) -> {
                    JVersionList.Version version = versions.get(which);
                    listener.onVersionSelected(version.id, false);
                })
                .setNegativeButton("Cancelar", null)
                .create();
        applyDialogStyle(dialog, null);
        dialog.show();
    }

    /**
     * Full version picker for Edit Instance. It deliberately does not reuse the
     * Store's stable-release-only list.
     */
    public static void openForInstance(Context context, VersionSelectorListener listener) {
        JVersionList versionList = getVersionList();
        JVersionList.Version[] versions = versionList == null || versionList.versions == null
                ? new JVersionList.Version[0]
                : versionList.versions;

        Context themedContext = new ContextThemeWrapper(context, R.style.VoidLauncher_AlertDialog);
        VersionListAdapter adapter = new VersionListAdapter(versions, false, themedContext);
        ExpandableListView listView = new ExpandableListView(themedContext);
        int maxHeight = (int) (context.getResources().getDisplayMetrics().heightPixels * 0.68f);
        listView.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, maxHeight));
        listView.setAdapter(adapter);

        AlertDialog dialog = new AlertDialog.Builder(themedContext)
                .setTitle("Versão do Minecraft")
                .setView(listView, dp(context, 12), 0, dp(context, 12), 0)
                .setNegativeButton("Cancelar", null)
                .create();

        listView.setOnChildClickListener((parent, view, groupPosition, childPosition, id) -> {
            String versionId = adapter.getChild(groupPosition, childPosition);
            listener.onVersionSelected(versionId, adapter.isSnapshotSelected(groupPosition));
            dialog.dismiss();
            return true;
        });

        applyDialogStyle(dialog, listView);
        dialog.show();
    }

    private static JVersionList getVersionList() {
        return (JVersionList) ExtraCore.getValue(ExtraConstants.RELEASE_TABLE);
    }

    private static int dp(Context context, int value) {
        return (int) (value * context.getResources().getDisplayMetrics().density + 0.5f);
    }

    private static void applyDialogStyle(AlertDialog dialog, ExpandableListView expandableList) {
        dialog.setOnShowListener(ignored -> {
            Window window = dialog.getWindow();
            if (window != null) window.setBackgroundDrawableResource(R.drawable.void_dialog_background);
            Button cancel = dialog.getButton(AlertDialog.BUTTON_NEGATIVE);
            if (cancel != null) cancel.setTextColor(0xFFFFFFFF);

            if (expandableList != null) {
                expandableList.setBackgroundColor(0xFF111111);
                expandableList.setDivider(new android.graphics.drawable.ColorDrawable(0xFF303030));
                expandableList.setDividerHeight(1);
            } else {
                ListView list = dialog.getListView();
                if (list != null) {
                    list.setBackgroundColor(0xFF111111);
                    list.setDivider(new android.graphics.drawable.ColorDrawable(0xFF303030));
                    list.setDividerHeight(1);
                }
            }
        });
    }
}
