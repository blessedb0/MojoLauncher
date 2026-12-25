package git.artdeell.mojo.utils.profiles;

import android.content.Context;
import android.view.ContextThemeWrapper;
import android.view.Window;
import android.widget.ArrayAdapter;

import androidx.appcompat.app.AlertDialog;

import git.artdeell.mojo.JVersionList;
import git.artdeell.mojo.R;
import git.artdeell.mojo.extra.ExtraConstants;
import git.artdeell.mojo.extra.ExtraCore;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * VOID's flat Minecraft version picker. Keeps the official version list order
 * (newest first) while presenting every version in one dark, scrollable list.
 */
public class VersionSelectorDialog {
    public static void open(Context context, boolean hideCustomVersions, VersionSelectorListener listener) {
        JVersionList versionList = (JVersionList) ExtraCore.getValue(ExtraConstants.RELEASE_TABLE);
        List<JVersionList.Version> versions = new ArrayList<>();
        if (versionList != null && versionList.versions != null) {
            for (JVersionList.Version version : versionList.versions) {
                if (version == null || version.id == null) continue;
                // The store's Minecraft filter must show only stable numbered releases:
                // 1.21.1, 1.21, etc. Exclude snapshots, pre-releases, old_beta/old_alpha.
                if (hideCustomVersions && !"release".equals(version.type)) continue;
                versions.add(version);
            }
        }

        // Mojang's list is normally newest-first; sorting by releaseTime also protects
        // against providers returning mixed release/snapshot groups.
        Collections.sort(versions, (left, right) -> {
            String a = left.releaseTime == null ? "" : left.releaseTime;
            String b = right.releaseTime == null ? "" : right.releaseTime;
            return b.compareTo(a);
        });

        String[] labels = new String[versions.size()];
        for (int i = 0; i < versions.size(); i++) {
            JVersionList.Version version = versions.get(i);
            labels[i] = version.id;
        }

        Context themedContext = new ContextThemeWrapper(context, R.style.VoidLauncher_AlertDialog);
        AlertDialog dialog = new AlertDialog.Builder(themedContext)
                .setTitle("Versão do Minecraft")
                .setItems(labels, (selectionDialog, which) -> {
                    JVersionList.Version version = versions.get(which);
                    boolean snapshot = "snapshot".equals(version.type);
                    listener.onVersionSelected(version.id, snapshot);
                })
                .setNegativeButton("Cancelar", null)
                .create();
        dialog.setOnShowListener(ignored -> {
            Window window = dialog.getWindow();
            if (window != null) window.setBackgroundDrawableResource(R.drawable.void_dialog_background);
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(0xFFFFFFFF);
            android.widget.ListView list = dialog.getListView();
            if (list != null) {
                list.setBackgroundColor(0xFF111111);
                list.setDivider(new android.graphics.drawable.ColorDrawable(0xFF303030));
                list.setDividerHeight(1);
            }
        });
        dialog.show();
    }
}