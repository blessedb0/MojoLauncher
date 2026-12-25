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
        if (all != null) for (File file : all) if (supported(file, category)
                && !file.getName().endsWith(".void-meta.json")
                && !file.getName().endsWith(".download")
                && !file.getName().endsWith(".void-backup")) files.add(file);
        if (files.isEmpty()) {
            new AlertDialog.Builder(context, git.artdeell.mojo.R.style.VoidLauncher_AlertDialog)
                    .setTitle(category == 0 ? "Mods" : category == 1 ? "Texturas" : "Shaders")
                    .setMessage("Nenhum conteúdo instalado nesta instância.")
                    .setPositiveButton("Voltar", (d, w) -> show(context, instance)).show();
            return;
        }

        boolean[] checked = new boolean[files.size()];
        ContentAdapter adapter = new ContentAdapter(context, files, checked, category);
        AlertDialog.Builder builder = new AlertDialog.Builder(context, git.artdeell.mojo.R.style.VoidLauncher_AlertDialog)
                .setTitle(category == 0 ? "Mods instalados" : category == 1 ? "Texturas instaladas" : "Shaders instalados")
                .setAdapter(adapter, null)
                .setNegativeButton("Voltar", (d, w) -> show(context, instance))
                .setPositiveButton("Remover selecionados", (d, w) -> confirmRemoval(context, instance, files, checked, category));
        if (category == 0) builder.setNeutralButton("Ativar/desativar",
                (d, w) -> toggleSelected(context, instance, files, checked));
        builder.show();
    }

    private static final class ContentAdapter extends android.widget.BaseAdapter {
        private final Context context;
        private final List<File> files;
        private final boolean[] checked;
        private final int category;
        private final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());

        ContentAdapter(Context context, List<File> files, boolean[] checked, int category) {
            this.context = context;
            this.files = files;
            this.checked = checked;
            this.category = category;
        }

        @Override public int getCount() { return files.size(); }
        @Override public Object getItem(int position) { return files.get(position); }
        @Override public long getItemId(int position) { return position; }

        @Override public android.view.View getView(int position, android.view.View convertView, android.view.ViewGroup parent) {
            android.widget.LinearLayout row;
            android.widget.ImageView icon;
            android.widget.TextView title;
            android.widget.TextView subtitle;
            android.widget.CheckBox check;
            if (convertView instanceof android.widget.LinearLayout) {
                row = (android.widget.LinearLayout) convertView;
                icon = (android.widget.ImageView) row.getChildAt(0);
                android.widget.LinearLayout texts = (android.widget.LinearLayout) row.getChildAt(1);
                title = (android.widget.TextView) texts.getChildAt(0);
                subtitle = (android.widget.TextView) texts.getChildAt(1);
                check = (android.widget.CheckBox) row.getChildAt(2);
            } else {
                row = new android.widget.LinearLayout(context);
                row.setGravity(android.view.Gravity.CENTER_VERTICAL);
                row.setPadding(dp(12), dp(8), dp(8), dp(8));
                icon = new android.widget.ImageView(context);
                android.widget.LinearLayout.LayoutParams iconParams = new android.widget.LinearLayout.LayoutParams(dp(44), dp(44));
                iconParams.setMarginEnd(dp(12));
                row.addView(icon, iconParams);
                android.widget.LinearLayout texts = new android.widget.LinearLayout(context);
                texts.setOrientation(android.widget.LinearLayout.VERTICAL);
                texts.setGravity(android.view.Gravity.CENTER_VERTICAL);
                title = new android.widget.TextView(context);
                title.setTextColor(android.graphics.Color.WHITE);
                title.setTextSize(14);
                title.setMaxLines(1);
                title.setEllipsize(android.text.TextUtils.TruncateAt.END);
                subtitle = new android.widget.TextView(context);
                subtitle.setTextColor(0xFFAAAAAA);
                subtitle.setTextSize(11);
                texts.addView(title);
                texts.addView(subtitle);
                row.addView(texts, new android.widget.LinearLayout.LayoutParams(0, dp(48), 1));
                check = new android.widget.CheckBox(context);
                row.addView(check, new android.widget.LinearLayout.LayoutParams(dp(48), dp(48)));
                row.setTag(new Object[]{icon, title, subtitle, check});
            }
            File file = files.get(position);
            String name = file.getName();
            boolean disabled = category == 0 && name.endsWith(".jar.disabled");
            if (disabled) name = name.substring(0, name.length() - ".disabled".length());
            title.setText(displayName(name));
            subtitle.setText(category == 0 ? (disabled ? "Desativado" : "Ativo") : (file.isDirectory() ? "Pasta" : "Pacote instalado"));
            check.setOnCheckedChangeListener(null);
            check.setChecked(checked[position]);
            final int index = position;
            check.setOnCheckedChangeListener((button, value) -> checked[index] = value);
            row.setOnClickListener(v -> { check.setChecked(!check.isChecked()); });
            bindIcon(icon, file, category);
            return row;
        }

        private int dp(int value) { return (int) (value * context.getResources().getDisplayMetrics().density + 0.5f); }

        private void bindIcon(android.widget.ImageView view, File file, int category) {
            int fallback = category == 0 ? git.artdeell.mojo.R.drawable.void_content_mod
                    : category == 1 ? git.artdeell.mojo.R.drawable.void_content_texture
                    : git.artdeell.mojo.R.drawable.void_content_shader;
            view.setImageResource(fallback);
            String iconUrl = readIconUrl(file);
            view.setTag(iconUrl);
            if (iconUrl == null || iconUrl.isEmpty()) return;
            File cacheDir = new File(context.getCacheDir(), "void-content-icons");
            if (!cacheDir.exists()) cacheDir.mkdirs();
            String key = Integer.toHexString(iconUrl.hashCode()) + ".img";
            File cached = new File(cacheDir, key);
            if (cached.isFile()) {
                android.graphics.Bitmap bitmap = android.graphics.BitmapFactory.decodeFile(cached.getAbsolutePath());
                if (bitmap != null) { view.setImageBitmap(bitmap); return; }
            }
            new Thread(() -> {
                java.io.InputStream input = null;
                try {
                    java.net.HttpURLConnection connection = (java.net.HttpURLConnection) new java.net.URL(iconUrl).openConnection();
                    connection.setConnectTimeout(8000);
                    connection.setReadTimeout(10000);
                    connection.setInstanceFollowRedirects(true);
                    input = connection.getInputStream();
                    android.graphics.Bitmap bitmap = android.graphics.BitmapFactory.decodeStream(input);
                    connection.disconnect();
                    if (bitmap == null) return;
                    try (java.io.FileOutputStream output = new java.io.FileOutputStream(cached)) {
                        bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, output);
                    }
                    main.post(() -> {
                        if (iconUrl.equals(view.getTag())) view.setImageBitmap(bitmap);
                    });
                } catch (Exception ignored) {
                } finally {
                    if (input != null) try { input.close(); } catch (Exception ignored) {}
                }
            }).start();
        }

        private String readIconUrl(File file) {
            String name = file.getName();
            if (name.endsWith(".disabled")) name = name.substring(0, name.length() - ".disabled".length());
            File metadata = new File(file.getParentFile(), name + ".void-meta.json");
            if (!metadata.isFile()) return null;
            try (java.io.FileReader reader = new java.io.FileReader(metadata)) {
                com.google.gson.JsonObject json = new com.google.gson.JsonParser().parse(reader).getAsJsonObject();
                return json.has("iconUrl") && !json.get("iconUrl").isJsonNull() ? json.get("iconUrl").getAsString() : null;
            } catch (Exception ignored) { return null; }
        }

        private String displayName(String fileName) {
            int dot = fileName.lastIndexOf('.');
            if (dot > 0) fileName = fileName.substring(0, dot);
            return fileName.replace('_', ' ');
        }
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
                    for (File file : selected) {
                        if (delete(file)) {
                            removed++;
                            String metadataName = file.getName().endsWith(".disabled")
                                    ? file.getName().substring(0, file.getName().length() - ".disabled".length())
                                    : file.getName();
                            new File(file.getParentFile(), metadataName + ".void-meta.json").delete();
                        }
                    }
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