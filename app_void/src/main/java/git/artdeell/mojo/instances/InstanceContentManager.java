package git.artdeell.mojo.instances;

import android.content.Context;
import android.app.AlertDialog;
import android.widget.Toast;
import android.graphics.drawable.Drawable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ImageSpan;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Per-instance manager for user-installed mods, resource packs and shader packs. */
public final class InstanceContentManager {
    private InstanceContentManager() {}

    public static void show(Context context, Instance instance) {
        CharSequence[] categories = {
                iconLabel(context, git.artdeell.mojo.R.drawable.void_content_mod, "Mods"),
                iconLabel(context, git.artdeell.mojo.R.drawable.void_content_texture, "Texturas"),
                iconLabel(context, git.artdeell.mojo.R.drawable.void_content_shader, "Shaders")
        };
        AlertDialog.Builder builder = new AlertDialog.Builder(context, git.artdeell.mojo.R.style.VoidLauncher_AlertDialog)
                .setTitle("Conteúdo da instância")
                .setItems(categories, (dialog, which) -> showCategory(context, instance, which));
        if (instance.sharedData) {
            builder.setMessage("Esta instância usa a pasta de dados compartilhada. Remover conteúdo também afeta outras instâncias que usam essa mesma pasta.");
        }
        builder.setNegativeButton("Fechar", null).show();
    }


    private static CharSequence iconLabel(Context context, int drawableId, String label) {
        SpannableString text = new SpannableString("  " + label);
        Drawable icon = context.getDrawable(drawableId);
        if (icon != null) {
            int size = (int) (context.getResources().getDisplayMetrics().density * 20);
            icon.setBounds(0, 0, size, size);
            text.setSpan(new ImageSpan(icon, ImageSpan.ALIGN_CENTER), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return text;
    }

    private static File categoryDirectory(Instance instance, int category) {
        File game = instance.getGameDirectory();
        String folder = category == 0 ? "mods" : category == 1 ? "resourcepacks" : "shaderpacks";
        return new File(game, folder);
    }

    private static boolean supported(File file, int category) {
        if (file.isDirectory()) return true;
        String name = file.getName().toLowerCase(Locale.ROOT);
        if (category == 0) return name.endsWith(".jar") || name.endsWith(".jar.disabled");
        return name.endsWith(".zip");
    }

    private static void showCategory(Context context, Instance instance, int category) {
        File dir = categoryDirectory(instance, category);
        if (!dir.exists() && !dir.mkdirs()) {
            Toast.makeText(context, "Não foi possível acessar a pasta.", Toast.LENGTH_LONG).show();
            return;
        }
        File[] all = dir.listFiles();
        List<File> files = new ArrayList<>();
        if (all != null) for (File file : all) if (supported(file, category)) files.add(file);
        if (files.isEmpty()) {
            new AlertDialog.Builder(context, git.artdeell.mojo.R.style.VoidLauncher_AlertDialog)
                    .setTitle(category == 0 ? "Mods" : category == 1 ? "Texturas" : "Shaders")
                    .setMessage("Nenhum conteúdo instalado nesta instância.")
                    .setPositiveButton("Voltar", (d, w) -> show(context, instance))
                    .show();
            return;
        }

        CharSequence[] labels = new CharSequence[files.size()];
        boolean[] checked = new boolean[files.size()];
        for (int i = 0; i < files.size(); i++) {
            File file = files.get(i);
            String name = file.getName();
            if (category == 0 && name.endsWith(".jar.disabled")) name += "  •  Desativado";
            else if (category == 0) name += "  •  Ativo";
            int icon = category == 0 ? git.artdeell.mojo.R.drawable.void_content_mod
                    : category == 1 ? git.artdeell.mojo.R.drawable.void_content_texture
                    : git.artdeell.mojo.R.drawable.void_content_shader;
            labels[i] = iconLabel(context, icon, name);
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(context, git.artdeell.mojo.R.style.VoidLauncher_AlertDialog)
                .setTitle(category == 0 ? "Mods instalados" : category == 1 ? "Texturas instaladas" : "Shaders instalados")
                .setMultiChoiceItems(labels, checked, (d, which, isChecked) -> checked[which] = isChecked)
                .setNegativeButton("Voltar", (d, w) -> show(context, instance))
                .setPositiveButton("Remover selecionados", (d, w) -> confirmRemoval(context, instance, files, checked, category));
        if (category == 0) {
            builder.setNeutralButton("Ativar/desativar", (d, w) -> toggleSelected(context, instance, files, checked));
        }
        builder.show();
    }

    private static void toggleSelected(Context context, Instance instance, List<File> files, boolean[] checked) {
        int changed = 0;
        for (int i = 0; i < files.size(); i++) {
            if (!checked[i] || !files.get(i).isFile()) continue;
            File source = files.get(i);
            String name = source.getName();
            File target;
            if (name.endsWith(".jar.disabled")) {
                target = new File(source.getParentFile(), name.substring(0, name.length() - ".disabled".length()));
            } else if (name.endsWith(".jar")) {
                target = new File(source.getParentFile(), name + ".disabled");
            } else continue;
            if (!target.exists() && source.renameTo(target)) changed++;
        }
        Toast.makeText(context, changed + " mod(s) atualizado(s).", Toast.LENGTH_SHORT).show();
        showCategory(context, instance, 0);
    }

    private static void confirmRemoval(Context context, Instance instance, List<File> files, boolean[] checked, int category) {
        List<File> selected = new ArrayList<>();
        for (int i = 0; i < files.size(); i++) if (checked[i]) selected.add(files.get(i));
        if (selected.isEmpty()) {
            Toast.makeText(context, "Selecione pelo menos um item.", Toast.LENGTH_SHORT).show();
            showCategory(context, instance, category);
            return;
        }
        new AlertDialog.Builder(context, git.artdeell.mojo.R.style.VoidLauncher_AlertDialog)
                .setTitle("Remover conteúdo?")
                .setMessage("Os " + selected.size() + " item(ns) selecionado(s) serão removidos desta instância.")
                .setNegativeButton("Cancelar", (d, w) -> showCategory(context, instance, category))
                .setPositiveButton("Remover", (d, w) -> {
                    int removed = 0;
                    for (File file : selected) if (delete(file)) removed++;
                    Toast.makeText(context, removed + " item(ns) removido(s).", Toast.LENGTH_SHORT).show();
                    showCategory(context, instance, category);
                }).show();
    }

    private static boolean delete(File file) {
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) for (File child : children) if (!delete(child)) return false;
        }
        return file.delete();
    }
}