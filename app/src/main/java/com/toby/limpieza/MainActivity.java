package com.toby.limpieza;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public class MainActivity extends Activity {

    // Paleta de la opcion C (azul oscuro)
    static final int BG_TOP = 0xFF0A1622;
    static final int BG_BOT = 0xFF10283C;
    static final int ACCENT = 0xFF4DA3FF;
    static final int CHIP_TXT = 0xFF8CC4FF;
    static final int SUB_TXT = 0xFF9DB2C7;
    static final int ROW_TXT = 0xFFE7EFF7;
    static final int ROW_BG = 0x0EFFFFFF;
    static final int ROW_STROKE = 0x17FFFFFF;
    static final int SEL_BG = 0x294DA3FF;
    static final int SEL_STROKE = 0x8C4DA3FF;
    static final int BTN_TXT = 0xFF04121F;
    static final int SUM_TXT = 0xFF8AA2B8;

    private static final int REQ_TREE = 21;
    private static final int REQ_READ = 22;
    private static final int REQ_DELETE_TRASH = 23;

    private int step = 1;
    private final Map<String, String> albums = new LinkedHashMap<String, String>(); // key -> nombre
    private final List<String> trees = new ArrayList<String>();                        // tree:<uri>|<nombre>
    private int intervalMinutes = 180;
    private boolean useTrash = true;
    private boolean pendingStart = false;
    private String editingId = null;
    private boolean albumsLoading = false;
    private List<Cleaner.Album> albumList = new ArrayList<Cleaner.Album>();

    private LinearLayout root;
    private RuleStore store;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = new RuleStore(this);
        getWindow().setStatusBarColor(BG_TOP);
        getWindow().setNavigationBarColor(BG_BOT);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(24), 0, dp(24), 0);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{BG_TOP, 0xFF0E2133, BG_BOT});
        root.setBackground(bg);
        setContentView(root);
        repairSchedules();
        if (store.all().isEmpty()) showStep(); else showHome();
    }

    /** Si una corrida se perdio (reinicio, bateria, app cerrada), deja la proxima puesta. */
    private void repairSchedules() {
        long now = System.currentTimeMillis();
        List<Rule> rules = store.all();
        for (int i = 0; i < rules.size(); i++) {
            Rule r = rules.get(i);
            if (r.nextRunAt <= now) {
                r.nextRunAt = Scheduler.nextSlot(r, now);
                store.save(r);
                Scheduler.schedule(this, r);
            }
        }
    }

    private Rule previewRule() {
        Rule r = new Rule();
        r.intervalMinutes = intervalMinutes;
        return r;
    }

    private String nextLine(Rule r) {
        SimpleDateFormat f = new SimpleDateFormat("d MMM, h:mm a", new Locale("es"));
        StringBuilder sb = new StringBuilder("Sigue sola, ").append(r.intervalLabel());
        if (r.nextRunAt > 0L) sb.append(" · Próxima: ").append(f.format(new Date(r.nextRunAt)));
        if (r.lastRunAt > 0L) sb.append("\nÚltima: ").append(f.format(new Date(r.lastRunAt)));
        return sb.toString();
    }

    private void askNotifications() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 24);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (pendingStart && Environment.isExternalStorageManager()) {
            pendingStart = false;
            finishRule();
        }
    }

    // ---------------------------------------------------------------- utilidades

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private GradientDrawable round(int color, int radiusDp, int strokeColor, int strokeDp) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        if (strokeDp > 0) g.setStroke(dp(strokeDp), strokeColor);
        return g;
    }

    private Drawable radio(boolean on) {
        if (!on) {
            GradientDrawable ring = new GradientDrawable();
            ring.setShape(GradientDrawable.OVAL);
            ring.setColor(Color.TRANSPARENT);
            ring.setStroke(dp(2), 0x47FFFFFF);
            return ring;
        }
        GradientDrawable fill = new GradientDrawable();
        fill.setShape(GradientDrawable.OVAL);
        fill.setColor(ACCENT);
        GradientDrawable dot = new GradientDrawable();
        dot.setShape(GradientDrawable.OVAL);
        dot.setColor(BTN_TXT);
        LayerDrawable ld = new LayerDrawable(new Drawable[]{fill, dot});
        ld.setLayerInset(1, dp(7), dp(7), dp(7), dp(7));
        return ld;
    }

    private TextView chip(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(12.5f);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(CHIP_TXT);
        t.setBackground(round(0x244DA3FF, 100, 0, 0));
        t.setPadding(dp(14), dp(7), dp(14), dp(7));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(16);
        t.setLayoutParams(lp);
        return t;
    }

    private TextView title(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(30f);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(Color.WHITE);
        t.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(22);
        t.setLayoutParams(lp);
        return t;
    }

    private TextView sub(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(15f);
        t.setTextColor(SUB_TXT);
        t.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        t.setLayoutParams(lp);
        return t;
    }

    private View row(String label, String note, int iconRes, boolean selected, final View.OnClickListener onClick) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(18), dp(16), dp(18), dp(16));
        row.setBackground(selected
                ? round(SEL_BG, 20, SEL_STROKE, 1)
                : round(ROW_BG, 20, ROW_STROKE, 1));
        row.setClickable(true);
        if (onClick != null) row.setOnClickListener(onClick);

        if (iconRes != 0) {
            ImageView icon = new ImageView(this);
            icon.setImageResource(iconRes);
            icon.setColorFilter(selected ? CHIP_TXT : SUB_TXT);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(24), dp(24));
            ilp.rightMargin = dp(14);
            row.addView(icon, ilp);
        }

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(16.5f);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(ROW_TXT);
        texts.addView(t);
        if (!TextUtils.isEmpty(note)) {
            TextView n = new TextView(this);
            n.setText(note);
            n.setTextSize(13f);
            n.setTextColor(SUB_TXT);
            n.setPadding(0, dp(3), 0, 0);
            texts.addView(n);
        }
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        row.addView(texts, tlp);

        View dot = new View(this);
        dot.setBackground(radio(selected));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(22), dp(22));
        dlp.leftMargin = dp(12);
        row.addView(dot, dlp);
        return row;
    }

    private LinearLayout.LayoutParams rowLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(12);
        return lp;
    }

    private TextView button(String label, final View.OnClickListener onClick) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(17f);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(BTN_TXT);
        t.setGravity(Gravity.CENTER);
        t.setBackground(round(ACCENT, 20, 0, 0));
        t.setClickable(true);
        t.setOnClickListener(onClick);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(58));
        t.setLayoutParams(lp);
        return t;
    }

    private TextView small(String label, int color, final View.OnClickListener onClick) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(14f);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(14), 0, dp(6));
        if (onClick != null) { t.setClickable(true); t.setOnClickListener(onClick); }
        return t;
    }

    private TextView smallLeft(String label, int color, final View.OnClickListener onClick) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(13.5f);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(color);
        t.setGravity(Gravity.START);
        t.setPadding(dp(6), dp(10), 0, dp(2));
        t.setClickable(true);
        t.setOnClickListener(onClick);
        return t;
    }

    private void reset() {
        root.removeAllViews();
        root.addView(chip("Paso " + step + " de 4"));
    }

    private ScrollView content(LinearLayout inner) {
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.addView(inner);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        lp.topMargin = dp(8);
        sv.setLayoutParams(lp);
        sv.setVerticalScrollBarEnabled(false);
        return sv;
    }

    private void foot(View v) {
        LinearLayout f = new LinearLayout(this);
        f.setOrientation(LinearLayout.VERTICAL);
        f.setPadding(0, dp(14), 0, dp(30));
        f.addView(v);
        root.addView(f);
    }

    // ---------------------------------------------------------------- wizard

    private void showStep() {
        root.removeAllViews();
        root.addView(chip(editingId == null ? ("Paso " + step + " de 4") : ("Editar · " + (step - 1) + " de 3")));

        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);

        if (step == 1) {
            inner.addView(title("¿Deseas eliminar?"));
            inner.addView(sub("Solo lo que tú elijas. Nada más."));
            inner.addView(row("Sí, quiero eliminar", null, R.drawable.ic_trash, true, new View.OnClickListener() {
                @Override public void onClick(View v) { step = 2; showStep(); }
            }), rowLp());
            inner.addView(row("No, ahora no", null, R.drawable.ic_folder, false, new View.OnClickListener() {
                @Override public void onClick(View v) { finish(); }
            }), rowLp());
            root.addView(content(inner));
            foot(button("Continuar", new View.OnClickListener() {
                @Override public void onClick(View v) { step = 2; showStep(); }
            }));
            return;
        }

        if (step == 2) {
            inner.addView(title("¿Qué carpeta quieres?"));
            inner.addView(sub("Toca los álbumes que quieras limpiar. Puedes elegir varios."));
            if (!hasReadPermission()) {
                inner.addView(sub("Para ver los álbumes hay que darle permiso de fotos y videos."));
                inner.addView(button("Dar permiso", new View.OnClickListener() {
                    @Override public void onClick(View v) { askRead(); }
                }), rowLp());
            } else {
                if (albumList.isEmpty() && !albumsLoading) {
                    albumsLoading = true;
                    new Thread(new Runnable() {
                        @Override public void run() {
                            final List<Cleaner.Album> found = Cleaner.queryAlbums(MainActivity.this);
                            runOnUiThread(new Runnable() {
                                @Override public void run() {
                                    albumList = found;
                                    albumsLoading = false;
                                    if (step == 2) showStep();
                                }
                            });
                        }
                    }).start();
                }
                for (int i = 0; i < albumList.size(); i++) {
                    final Cleaner.Album a = albumList.get(i);
                    final String key = "album:" + a.id + "|" + a.name;
                    inner.addView(row(prettyAlbum(a.name), a.count + (a.count == 1 ? " archivo" : " archivos"),
                            iconFor(a.name), albums.containsKey(key), new View.OnClickListener() {
                                @Override public void onClick(View v) { toggleAlbum(key, a.name); }
                            }), rowLp());
                }
                if (albumList.isEmpty()) {
                    inner.addView(sub(albumsLoading ? "Buscando álbumes…" : "No se encontraron álbumes."));
                }
            }
            for (int i = 0; i < trees.size(); i++) {
                final String key = trees.get(i);
                inner.addView(row(Rule.folderLabel(key), "Carpeta elegida", R.drawable.ic_folder, true,
                        new View.OnClickListener() {
                            @Override public void onClick(View v) { trees.remove(key); showStep(); }
                        }), rowLp());
            }
            inner.addView(row("Elegir otra carpeta…", null, R.drawable.ic_folder, false, new View.OnClickListener() {
                @Override public void onClick(View v) { pickTree(); }
            }), rowLp());

            root.addView(content(inner));
            foot(button("Continuar", new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (albums.isEmpty() && trees.isEmpty()) {
                        toast("Elige al menos una carpeta.");
                        return;
                    }
                    step = 3;
                    showStep();
                }
            }));
            return;
        }

        if (step == 3) {
            inner.addView(title("¿Cada cuánto?"));
            inner.addView(sub("Se repite solo, para siempre, hasta que tú lo cambies."));
            int[] values = new int[]{360, 720, 1440};
            String[] labels = new String[]{"Cada 6 horas", "Cada 12 horas", "Cada día"};
            for (int i = 0; i < values.length; i++) {
                final int m = values[i];
                inner.addView(row(labels[i], null, R.drawable.ic_clock, intervalMinutes == m,
                        new View.OnClickListener() {
                            @Override public void onClick(View v) { intervalMinutes = m; showStep(); }
                        }), rowLp());
            }
            boolean custom = intervalMinutes != 360 && intervalMinutes != 720 && intervalMinutes != 1440;
            final Rule vista = previewRule();
            inner.addView(row(custom ? ("Otra cantidad: " + vista.intervalLabel()) : "Otra cantidad…",
                    custom ? null : "Desde 1 minuto hasta 7 días",
                    R.drawable.ic_clock, custom, new View.OnClickListener() {
                        @Override public void onClick(View v) { askInterval(); }
                    }), rowLp());
            inner.addView(sub("Borra lo que tenga " + vista.ageLabel() + "."));
            root.addView(content(inner));
            foot(button("Continuar", new View.OnClickListener() {
                @Override public void onClick(View v) { step = 4; showStep(); }
            }));
            return;
        }

        // step 4
        inner.addView(title("¿Qué hacemos con lo eliminado?"));
        inner.addView(row("Guardar 30 días en la papelera", "Si te arrepientes, lo recuperas.",
                R.drawable.ic_trash, useTrash, new View.OnClickListener() {
                    @Override public void onClick(View v) { useTrash = true; showStep(); }
                }), rowLp());
        inner.addView(row("Eliminado permanente", "No se puede recuperar. Se va para siempre.",
                R.drawable.ic_trash, !useTrash, new View.OnClickListener() {
                    @Override public void onClick(View v) { useTrash = false; showStep(); }
                }), rowLp());
        root.addView(content(inner));

        LinearLayout f = new LinearLayout(this);
        f.setOrientation(LinearLayout.VERTICAL);
        f.setPadding(0, dp(14), 0, dp(30));
        f.addView(button(editingId == null ? "Empezar" : "Guardar", new View.OnClickListener() {
            @Override public void onClick(View v) { startRule(); }
        }));
        TextView sum = new TextView(this);
        sum.setText(previewSummary());
        sum.setTextSize(13f);
        sum.setTextColor(SUM_TXT);
        sum.setGravity(Gravity.CENTER);
        sum.setPadding(0, dp(10), 0, 0);
        f.addView(sum);
        root.addView(f);
    }

    private String previewSummary() {
        Rule r = buildRule();
        return r.summary();
    }

    private Rule buildRule() {
        Rule r = new Rule();
        r.id = UUID.randomUUID().toString();
        r.intervalMinutes = intervalMinutes;
        r.useTrash = useTrash;
        for (String k : albums.keySet()) r.folders.add(k);
        for (int i = 0; i < trees.size(); i++) r.folders.add(trees.get(i));
        return r;
    }

    private void toggleAlbum(String key, String name) {
        if (albums.containsKey(key)) albums.remove(key); else albums.put(key, name);
        showStep();
    }

    private void askInterval() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), 0);
        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        final boolean enHoras = intervalMinutes >= 60 && intervalMinutes % 60 == 0;
        input.setText(String.valueOf(enHoras ? intervalMinutes / 60 : intervalMinutes));
        box.addView(input);
        final RadioGroup group = new RadioGroup(this);
        group.setOrientation(RadioGroup.HORIZONTAL);
        final RadioButton rbMin = new RadioButton(this);
        rbMin.setText("minutos");
        rbMin.setId(1001);
        final RadioButton rbHor = new RadioButton(this);
        rbHor.setText("horas");
        rbHor.setId(1002);
        group.addView(rbMin);
        group.addView(rbHor);
        group.check(enHoras ? 1002 : 1001);
        box.addView(group);
        TextView hint = new TextView(this);
        hint.setText("Mínimo 1 minuto. Máximo 7 días.");
        hint.setTextSize(13f);
        hint.setTextColor(SUB_TXT);
        box.addView(hint);
        new AlertDialog.Builder(this)
                .setTitle("¿Cada cuánto?")
                .setView(box)
                .setPositiveButton("Listo", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) {
                        int value = 0;
                        try {
                            value = Integer.parseInt(input.getText().toString().trim());
                        } catch (Throwable ignored) {}
                        if (value < 1) value = 1;
                        int minutes = group.getCheckedRadioButtonId() == 1002 ? value * 60 : value;
                        if (minutes < 1) minutes = 1;
                        if (minutes > 10080) minutes = 10080;
                        intervalMinutes = minutes;
                        showStep();
                    }
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void pickTree() {
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            startActivityForResult(i, REQ_TREE);
        } catch (Throwable t) {
            toast("Este teléfono no dejó abrir el selector de carpetas.");
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        if (req == REQ_DELETE_TRASH) {
            showTrash();
            return;
        }
        super.onActivityResult(req, res, data);
        if (req == REQ_TREE && res == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            } catch (Throwable ignored) {}
            String name = uri.getLastPathSegment();
            if (name != null && name.contains(":")) name = name.substring(name.indexOf(':') + 1);
            if (name != null && name.contains("/")) name = name.substring(name.lastIndexOf('/') + 1);
            if (TextUtils.isEmpty(name)) name = "Otra carpeta";
            trees.add("tree:" + uri.toString() + "|" + name);
            showStep();
        }
    }

    // ---------------------------------------------------------------- guardar

    private void startRule() {
        if (!Environment.isExternalStorageManager()) {
            pendingStart = true;
            toast("Dale permiso de acceso a todos los archivos y vuelve.");
            try {
                Intent i = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:" + getPackageName()));
                startActivity(i);
            } catch (Throwable t) {
                try {
                    startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
                } catch (Throwable t2) {
                    pendingStart = false;
                    toast("No se pudo abrir los ajustes de permisos.");
                }
            }
            return;
        }
        finishRule();
    }

    private void finishRule() {
        if (albums.isEmpty() && trees.isEmpty()) { showHome(); return; }
        Rule r = null;
        if (editingId != null) r = store.find(editingId);
        if (r == null) {
            r = buildRule();
        } else {
            r.folders.clear();
            for (String k : albums.keySet()) r.folders.add(k);
            for (int i = 0; i < trees.size(); i++) r.folders.add(trees.get(i));
            r.intervalMinutes = intervalMinutes;
            r.useTrash = useTrash;
        }
        long ahora = System.currentTimeMillis();
        r.createdAt = ahora;
        r.nextRunAt = ahora + r.intervalMs();
        store.save(r);
        Scheduler.schedule(this, r);
        askNotifications();
        editingId = null;
        showDone(r);
    }

    private void startEdit(Rule r) {
        editingId = r.id;
        albums.clear();
        trees.clear();
        for (int i = 0; i < r.folders.size(); i++) {
            String f = r.folders.get(i);
            if (f.startsWith("album:")) {
                String body = f.substring(6);
                int bar = body.indexOf('|');
                albums.put(f, bar > 0 ? body.substring(bar + 1) : body);
            } else if (f.startsWith("tree:")) {
                trees.add(f);
            }
        }
        intervalMinutes = r.intervalMinutes;
        useTrash = r.useTrash;
        step = 2;
        showStep();
    }

    private void showDone(Rule r) {
        root.removeAllViews();
        root.addView(chip("Listo"));
        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.addView(title("Quedó listo"));
        inner.addView(sub(r.summary()));
        SimpleDateFormat f = new SimpleDateFormat("d 'de' MMMM, h:mm a", new Locale("es"));
        inner.addView(sub("Primera limpieza: " + f.format(new Date(r.nextRunAt))));
        if (r.useTrash) inner.addView(sub("Lo que se elimine queda 30 días en la papelera de la app."));
        root.addView(content(inner));
        foot(button("Cerrar", new View.OnClickListener() {
            @Override public void onClick(View v) { showHome(); }
        }));
    }

    // ---------------------------------------------------------------- inicio

    private void showHome() {
        step = 1;
        editingId = null;
        albums.clear();
        trees.clear();
        root.removeAllViews();
        root.addView(chip("Limpieza"));
        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        List<Rule> rules = store.all();
        if (rules.isEmpty()) {
            inner.addView(title("¿Deseas eliminar?"));
            inner.addView(sub("Solo lo que tú elijas. Nada más."));
        } else {
            inner.addView(title("Tus limpiezas"));
            for (int i = 0; i < rules.size(); i++) {
                final Rule r = rules.get(i);
                inner.addView(row(r.summary(), nextLine(r),
                        R.drawable.ic_trash, false, new View.OnClickListener() {
                            @Override public void onClick(View v) { ruleOptions(r); }
                        }), rowLp());
                inner.addView(smallLeft("Probar esta limpieza", CHIP_TXT, new View.OnClickListener() {
                    @Override public void onClick(View v) { runNow(r); }
                }));
            }
        }
        root.addView(content(inner));

        LinearLayout f = new LinearLayout(this);
        f.setOrientation(LinearLayout.VERTICAL);
        f.setPadding(0, dp(14), 0, dp(30));
        f.addView(button(rules.isEmpty() ? "Empezar" : "Nueva limpieza", new View.OnClickListener() {
            @Override public void onClick(View v) { step = 1; showStep(); }
        }));
        if (rules.size() > 1) {
            f.addView(small("Probar todas las limpiezas", CHIP_TXT, new View.OnClickListener() {
                @Override public void onClick(View v) { runAll(); }
            }));
        }
        final int trashCount = Cleaner.trashCount(this);
        if (trashCount > 0) {
            f.addView(small("Papelera (" + trashCount + ")", SUM_TXT, new View.OnClickListener() {
                @Override public void onClick(View v) { showTrash(); }
            }));
        }
        root.addView(f);
    }

    private void showTrash() {
        root.removeAllViews();
        root.addView(chip("Papelera"));
        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        final List<String[]> rows = Cleaner.readIndex(this);
        inner.addView(title("Lo eliminado"));
        inner.addView(sub("Se guarda 30 días y después se va solo. Toca un archivo para recuperarlo."));
        if (rows.isEmpty()) {
            inner.addView(sub("La papelera está vacía."));
        }
        for (int i = rows.size() - 1; i >= 0; i--) {
            final String[] row = rows.get(i);
            String path = row[1];
            String name = path;
            int slash = path.lastIndexOf('/');
            if (slash >= 0) name = path.substring(slash + 1);
            String folder = slash > 0 ? path.substring(0, slash) : "";
            inner.addView(row(name, folder, R.drawable.ic_trash, false, new View.OnClickListener() {
                @Override public void onClick(View v) { askRestore(row[0], row[1]); }
            }), rowLp());
        }
        root.addView(content(inner));

        LinearLayout f = new LinearLayout(this);
        f.setOrientation(LinearLayout.VERTICAL);
        f.setPadding(0, dp(14), 0, dp(30));
        f.addView(button("Volver", new View.OnClickListener() {
            @Override public void onClick(View v) { showHome(); }
        }));
        if (!rows.isEmpty()) {
            f.addView(small("Vaciar papelera", SUM_TXT, new View.OnClickListener() {
                @Override public void onClick(View v) { confirmEmpty(); }
            }));
        }
        final int sys = Cleaner.trashedUris(this).size();
        if (sys > 0) {
            f.addView(small("Vaciar \"Eliminado recientemente\" (" + sys + ")", SUM_TXT, new View.OnClickListener() {
                @Override public void onClick(View v) { emptySystemTrash(); }
            }));
        }
        root.addView(f);
    }

    private void askRestore(final String trashName, final String originalPath) {
        new AlertDialog.Builder(this)
                .setTitle("¿Recuperar este archivo?")
                .setMessage(originalPath)
                .setPositiveButton("Recuperar", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) {
                        boolean ok = Cleaner.restore(MainActivity.this, trashName, originalPath);
                        toast(ok ? "Recuperado." : "No se pudo recuperar.");
                        showTrash();
                    }
                })
                .setNeutralButton("Borrar", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) {
                        Cleaner.emptyOne(MainActivity.this, trashName);
                        showTrash();
                    }
                })
                .setNegativeButton("Dejar", null)
                .show();
    }

    private void emptySystemTrash() {
        try {
            List<Uri> uris = Cleaner.trashedUris(this);
            if (uris.isEmpty()) { toast("No hay nada en Eliminado recientemente."); return; }
            android.app.PendingIntent pi = MediaStore.createDeleteRequest(getContentResolver(), uris);
            startIntentSenderForResult(pi.getIntentSender(), REQ_DELETE_TRASH, null, 0, 0, 0);
        } catch (Throwable t) {
            toast("El teléfono no dejó vaciar esa papelera.");
        }
    }

    private void confirmEmpty() {
        new AlertDialog.Builder(this)
                .setTitle("¿Vaciar la papelera?")
                .setMessage("Se borra para siempre todo lo que está ahí.")
                .setPositiveButton("Vaciar", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) {
                        Cleaner.emptyTrash(MainActivity.this);
                        showTrash();
                    }
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void ruleOptions(final Rule r) {
        new AlertDialog.Builder(this)
                .setTitle("Tu limpieza")
                .setMessage(r.summary())
                .setPositiveButton("Editar", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) { startEdit(r); }
                })
                .setNeutralButton("Quitar", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) { confirmDelete(r); }
                })
                .setNegativeButton("Dejar", null)
                .show();
    }

    private void confirmDelete(final Rule r) {
        new AlertDialog.Builder(this)
                .setTitle("¿Quitar esta limpieza?")
                .setMessage(r.summary())
                .setPositiveButton("Quitar", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) {
                        Scheduler.cancel(MainActivity.this, r.id);
                        store.delete(r.id);
                        showHome();
                    }
                })
                .setNegativeButton("Dejar", null)
                .show();
    }

    private void runNow(final Rule rule) {
        toast("Limpiando «" + rule.foldersShort() + "» · " + rule.intervalLabel() + " · " + rule.ageLabel() + "…");
        new Thread(new Runnable() {
            @Override public void run() {
                final String msg;
                try {
                    Cleaner.Result res = Cleaner.run(MainActivity.this, rule);
                    msg = res.lineFor(rule.foldersShort());
                } catch (Throwable t) {
                    runOnUiThread(new Runnable() { @Override public void run() { toast("No se pudo completar la limpieza."); } });
                    return;
                }
                runOnUiThread(new Runnable() {
                    @Override public void run() { toast(msg); }
                });
            }
        }).start();
    }

    private void runAll() {
        final List<Rule> rules = store.all();
        if (rules.isEmpty()) return;
        toast("Limpiando " + rules.size() + " limpiezas…");
        new Thread(new Runnable() {
            @Override public void run() {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < rules.size(); i++) {
                    Rule r = rules.get(i);
                    try {
                        Cleaner.Result res = Cleaner.run(MainActivity.this, r);
                        if (sb.length() > 0) sb.append("\n");
                        sb.append(res.lineFor(r.foldersShort()));
                    } catch (Throwable t) {
                        if (sb.length() > 0) sb.append("\n");
                        sb.append("No se pudo con «").append(r.foldersShort()).append("».");
                    }
                }
                final String msg = sb.toString();
                runOnUiThread(new Runnable() {
                    @Override public void run() { toast(msg); }
                });
            }
        }).start();
    }

    // ---------------------------------------------------------------- permisos

    private boolean hasReadPermission() {
        if (Build.VERSION.SDK_INT >= 33) {
            return checkSelfPermission("android.permission.READ_MEDIA_IMAGES") == PackageManager.PERMISSION_GRANTED
                    && checkSelfPermission("android.permission.READ_MEDIA_VIDEO") == PackageManager.PERMISSION_GRANTED;
        }
        return checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
    }

    private void askRead() {
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[]{"android.permission.READ_MEDIA_IMAGES", "android.permission.READ_MEDIA_VIDEO"}, REQ_READ);
            return;
        }
        requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE}, REQ_READ);
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] perms, int[] grants) {
        super.onRequestPermissionsResult(req, perms, grants);
        if (step == 2) showStep();
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
    }

    private String prettyAlbum(String name) {
        if (name == null) return "Carpeta";
        String n = name.trim();
        String low = n.toLowerCase(Locale.ROOT);
        if (low.equals("screenshots") || low.equals("screenshot")) return "Capturas de pantalla";
        if (low.contains("screen recording") || low.contains("screenrecord") || low.equals("recordings"))
            return "Grabaciones de pantalla";
        if (low.equals("camera") || low.equals("dcim")) return "Cámara";
        if (low.equals("videos") || low.equals("video")) return "Videos";
        if (low.equals("pictures") || low.equals("photos") || low.equals("images")) return "Fotos";
        if (low.equals("download") || low.equals("downloads")) return "Descargas";
        return n;
    }

    private int iconFor(String name) {
        String low = name == null ? "" : name.toLowerCase(Locale.ROOT);
        if (low.contains("record") || low.equals("videos") || low.equals("video")) return R.drawable.ic_video;
        if (low.contains("download")) return R.drawable.ic_download;
        if (low.contains("whatsapp")) return R.drawable.ic_chat;
        return R.drawable.ic_image;
    }

    @Override
    public void onBackPressed() {
        if (editingId != null) {
            if (step > 2) { step--; showStep(); return; }
            showHome();
            return;
        }
        if (step > 1) { step--; showStep(); return; }
        super.onBackPressed();
    }
}
