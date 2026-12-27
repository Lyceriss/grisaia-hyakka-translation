package local.grisaia.es;

import android.app.*;
import android.content.*;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.Locale;

public class Principal extends Activity {
    private TextView estado, reg; private ProgressBar barra; private Button jugar, permiso, japones, nueva; private RadioGroup idi; private float dp; private final Handler h = new Handler(Looper.getMainLooper());

    private TextView txt(LinearLayout l, int id, int tam) { TextView t = new TextView(this); if (id != 0) t.setText(id); t.setTextSize(tam); t.setPadding(0, m(6), 0, m(6)); l.addView(t); return t; }
    private Button boton(LinearLayout l, int id, Runnable r) { Button b = new Button(this); b.setText(id); b.setAllCaps(false); b.setTextSize(16); b.setOnClickListener(v -> r.run()); l.addView(b, new LinearLayout.LayoutParams(-1, -2)); return b; }
    private int m(int x) { return Math.round(x * dp); }

    @Override protected void onCreate(Bundle s) {
        super.onCreate(s); dp = getResources().getDisplayMetrics().density; if (BuildConfig.DEBUG && getIntent().hasExtra("repo")) Trabajo.pref(this).edit().putString("repo", getIntent().getStringExtra("repo")).commit();
        ScrollView sv = new ScrollView(this); sv.setFillViewport(true); LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); sv.addView(l);
        sv.setOnApplyWindowInsetsListener((v, w) -> { android.graphics.Insets q = w.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()); v.setPadding(m(20) + q.left, m(12) + q.top, m(20) + q.right, m(12) + q.bottom); return w; });
        txt(l, R.string.intro, 15); txt(l, R.string.riesgo, 13).setTypeface(null, Typeface.ITALIC); nueva = boton(l, R.string.descargar, () -> { }); nueva.setVisibility(View.GONE);
        txt(l, R.string.idioma, 16).setTypeface(null, Typeface.BOLD); idi = new RadioGroup(this); l.addView(idi);
        permiso = boton(l, R.string.permiso, this::configura); jugar = boton(l, R.string.jugar, () -> Trabajo.lanza(this, "jugar")); jugar.setTextSize(22); jugar.setMinHeight(m(68));
        estado = txt(l, 0, 16); barra = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal); l.addView(barra, new LinearLayout.LayoutParams(-1, -2));
        japones = boton(l, R.string.japones, () -> new AlertDialog.Builder(this).setMessage(R.string.conf_japones).setPositiveButton(R.string.aceptar, (d, w) -> Trabajo.lanza(this, "japones")).setNegativeButton(R.string.cancelar, null).show());
        boton(l, R.string.detalles, () -> { reg.setVisibility(reg.getVisibility() == View.GONE ? View.VISIBLE : View.GONE); pinta(); if (reg.getVisibility() == View.VISIBLE) { getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("log", cabecera() + Trabajo.registro())); Toast.makeText(this, R.string.copiado, Toast.LENGTH_SHORT).show(); } });
        reg = txt(l, 0, 12); reg.setTextIsSelectable(true); reg.setVisibility(View.GONE); setContentView(sv);
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        idiomas(Trabajo.pref(this).getString("idiomas", "es\tEspañol\tes/manifiesto.tsv\tes/\nen\tEnglish\t-\t-"));
        new Thread(() -> { try { String t = Trabajo.idiomas(this); runOnUiThread(() -> idiomas(t)); } catch (Exception e) { Trabajo.anota("idiomas: " + e); } }).start();
    }
    private String cabecera() { return Build.MANUFACTURER + " " + Build.MODEL + ", Android " + Build.VERSION.RELEASE + ", app " + BuildConfig.VERSION_NAME + "\n"; }
    private void idiomas(String t) {
        idi.setOnCheckedChangeListener(null); idi.clearCheck(); idi.removeAllViews(); SharedPreferences p = Trabajo.pref(this); String sel = p.getString("idioma", null); if (sel == null) { sel = Locale.getDefault().getLanguage().equals("es") ? "es" : "en"; }
        int n = 100; RadioButton primero = null, marca = null;
        for (String s : t.split("\n")) {
            String[] f = s.trim().split("\t"); if (f.length < 3) continue;
            if (f[0].equals("app")) { if (Integer.parseInt(f[1]) > BuildConfig.VERSION_CODE) { nueva.setVisibility(View.VISIBLE); nueva.setText(getString(R.string.app_nueva) + " " + getString(R.string.descargar)); nueva.setOnClickListener(v -> startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(f[2])))); } continue; }
            RadioButton b = new RadioButton(this); b.setId(n++); b.setTag(f[0]); b.setTextSize(16); boolean hay = f.length > 3 && !f[2].equals("-"); b.setText(hay ? f[1] : getString(R.string.pronto, f[1])); b.setEnabled(hay); idi.addView(b); if (hay && primero == null) primero = b; if (hay && f[0].equals(sel)) marca = b;
        }
        if (marca == null) marca = primero; if (marca != null) { marca.setChecked(true); p.edit().putString("idioma", (String) marca.getTag()).apply(); }
        idi.setOnCheckedChangeListener((g, id) -> { View b = g.findViewById(id); if (b != null) p.edit().putString("idioma", (String) b.getTag()).apply(); });
    }
    private boolean esperaDev;
    private boolean desarrollador() { return Settings.Global.getInt(getContentResolver(), "development_settings_enabled", 0) == 1; }
    private void configura() {
        boolean dev = desarrollador();      // sin el modo desarrollador no existe la opcion inalambrica: primero uno y luego la otra
        new AlertDialog.Builder(this).setMessage(dev ? R.string.paso_wifi : R.string.paso_dev).setNegativeButton(R.string.cancelar, null).setPositiveButton(R.string.abrir_ajustes, (d, w) -> {
            if (dev) startForegroundService(new Intent(this, Empareja.class)); else esperaDev = true;
            Intent a = new Intent(dev ? Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS : Settings.ACTION_DEVICE_INFO_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            Bundle b = new Bundle(); String k = dev ? "toggle_adb_wireless" : "build_number"; b.putString(":settings:fragment_args_key", k); a.putExtra(":settings:fragment_args_key", k).putExtra(":settings:show_fragment_args", b);      // Ajustes baja hasta esa opcion y la resalta (donde lo admite)
            try { startActivity(a); } catch (Exception e) { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
        }).show();
    }
    private void pinta() {
        Trabajo.Estado e = Trabajo.estado; boolean per = Adb.permiso(this); permiso.setVisibility(per ? View.GONE : View.VISIBLE); jugar.setEnabled(per && !e.ocupado); japones.setEnabled(per && !e.ocupado); for (int i = 0; i < idi.getChildCount(); i++) { View v = idi.getChildAt(i); if (e.ocupado) v.setEnabled(false); else v.setEnabled(!((RadioButton) v).getText().toString().contains("(")); }
        estado.setText(e.texto.isEmpty() ? getString(per ? R.string.listo : R.string.sin_permiso) : e.texto); barra.setVisibility(e.ocupado ? View.VISIBLE : View.INVISIBLE); barra.setIndeterminate(e.total == 0); barra.setMax(Math.max(1, e.total)); barra.setProgress(e.hecho); if (reg.getVisibility() == View.VISIBLE) reg.setText(cabecera() + Trabajo.registro());
    }
    @Override protected void onResume() { super.onResume(); Trabajo.oye = () -> h.post(this::pinta); pinta(); if (esperaDev && desarrollador()) { esperaDev = false; configura(); } }      // recien activado: directo al paso 2
    @Override protected void onPause() { Trabajo.oye = null; super.onPause(); }
}
