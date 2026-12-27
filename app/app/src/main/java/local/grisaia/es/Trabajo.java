package local.grisaia.es;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.os.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import local.grisaia.es.nucleo.Nucleo;

/** El trabajo de «Jugar» y «Volver al japones», en primer plano para que Android no lo corte. */
public class Trabajo extends Service {
    static final String JUEGO = "jp.clyre.pjgs", DATOS = "/sdcard/Android/data/" + JUEGO + "/files", CDN = "https://cfn.grisaia-s100.net/", REPO = "https://raw.githubusercontent.com/Lyceriss/grisaia-hyakka-translation/main/";
    static final class Estado { String texto = ""; int hecho, total; boolean ocupado; }
    static volatile Estado estado = new Estado(); static volatile Runnable oye; private static final StringBuilder reg = new StringBuilder(); private static final AtomicBoolean ocupado = new AtomicBoolean();
    static final class Falla extends IOException { final int codigo; Falla(int c, String u) { super(c + " " + u); codigo = c; } }

    static synchronized void anota(String s) { android.util.Log.i("GrisaiaES", s); if (reg.length() > 60000) reg.delete(0, 20000); reg.append(new SimpleDateFormat("HH:mm:ss ", Locale.ROOT).format(new Date())).append(s).append('\n'); }
    static synchronized String registro() { return reg.toString(); }
    static void pon(String t, int h, int n) { Estado e = new Estado(); e.texto = t; e.hecho = h; e.total = n; e.ocupado = ocupado.get(); boolean nuevo = !t.equals(estado.texto) && n == 0; estado = e; if (nuevo) anota(t); Runnable r = oye; if (r != null) r.run(); }
    static void lanza(Context c, String que) { c.startForegroundService(new Intent(c, Trabajo.class).setAction(que)); }
    static SharedPreferences pref(Context c) { return c.getSharedPreferences("ajustes", 0); }
    static String repo(Context c) { return BuildConfig.DEBUG ? pref(c).getString("repo", REPO) : REPO; }

    private long ultima; private volatile int cad, fallos;
    @Override public IBinder onBind(Intent i) { return null; }
    private Notification nota(String t, int h, int n) {
        PendingIntent p = PendingIntent.getActivity(this, 2, new Intent(this, Principal.class), PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = new Notification.Builder(this, "trabajo").setSmallIcon(android.R.drawable.stat_sys_download).setContentTitle(getString(R.string.app)).setContentText(t).setContentIntent(p).setOnlyAlertOnce(true); if (n > 0) b.setProgress(n, h, false); return b.build();
    }
    private void di(int id, Object... a) { di2(getString(id, a), 0, 0); }
    private void di2(String t, int h, int n) { pon(t, h, n); long x = SystemClock.elapsedRealtime(); if (n == 0 || x - ultima > 700) { ultima = x; getSystemService(NotificationManager.class).notify(7, nota(t, h, n)); } }

    @Override public int onStartCommand(Intent i, int f, int id) {
        getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("trabajo", getString(R.string.canal), NotificationManager.IMPORTANCE_LOW)); startForeground(7, nota(getString(R.string.preparando), 0, 0), ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE);
        String que = i == null ? "" : String.valueOf(i.getAction()); if (!ocupado.compareAndSet(false, true)) return START_NOT_STICKY;
        new Thread(() -> {
            String fin;
            try { if (que.equals("japones")) { japones(); fin = getString(R.string.quitada); } else { jugar(); fin = getString(R.string.abriendo); if (fallos > 0) fin += "\n" + getString(R.string.e_fallos, fallos); if (cad > 0) fin += "\n" + getString(R.string.caducadas, cad); } }
            catch (Adb.Aviso e) { fin = getString(e.id); }
            catch (Motor e) { fin = e.getMessage().contains("SINDATOS") || e.getMessage().contains("faltan datos") ? getString(R.string.e_datos) : e.getMessage().contains("ACTUALIZA") ? getString(R.string.e_version) : getString(R.string.e_otro, e.getMessage()); }
            catch (UnknownHostException | SocketTimeoutException | ConnectException | Falla e) { anota("red: " + e); fin = getString(R.string.e_red); }
            catch (Throwable e) { anota(android.util.Log.getStackTraceString(e)); fin = getString(R.string.e_otro, String.valueOf(e.getMessage())); }
            ocupado.set(false); pon(fin, 0, 0); stopForeground(STOP_FOREGROUND_REMOVE); stopSelf();
        }).start(); return START_NOT_STICKY;
    }
    static final class Motor extends Exception { Motor(String m) { super(m); } }

    // ---------- red
    static HttpURLConnection abre(String u, String metodo) throws IOException { HttpURLConnection h = (HttpURLConnection) new URL(u).openConnection(); h.setConnectTimeout(15000); h.setReadTimeout(30000); h.setRequestMethod(metodo); h.setRequestProperty("User-Agent", "Mozilla/5.0 (Android)"); return h; }
    interface Cosa<T> { T haz() throws Exception; }
    static <T> T insiste(Cosa<T> c) throws Exception { for (int i = 0; ; i++) try { return c.haz(); } catch (Falla e) { if (e.codigo < 500 || i == 2) throw e; Thread.sleep(1500); } catch (IOException e) { if (i == 2) throw e; Thread.sleep(1500); } }
    static byte[] baja(String u, AtomicLong cuenta) throws Exception { return insiste(() -> { HttpURLConnection h = abre(u, "GET"); long mios = 0; try { if (h.getResponseCode() != 200) throw new Falla(h.getResponseCode(), u); ByteArrayOutputStream o = new ByteArrayOutputStream(Math.max(8192, h.getContentLength())); byte[] b = new byte[65536]; int n; try (InputStream i = h.getInputStream()) { while ((n = i.read(b)) > 0) { o.write(b, 0, n); mios += n; if (cuenta != null) cuenta.addAndGet(n); } } return o.toByteArray(); } catch (IOException e) { if (cuenta != null) cuenta.addAndGet(-mios); throw e; } finally { h.disconnect(); } }); }
    static String texto(byte[] b) { return new String(b, StandardCharsets.UTF_8); }

    /** idiomas.tsv: codigo, nombre, manifiesto, carpeta de piezas («-» si aun no esta). Linea «app»: versionCode y pagina de descarga. */
    static String idiomas(Context c) throws Exception { String t = texto(baja(repo(c) + "idiomas.tsv", null)); pref(c).edit().putString("idiomas", t).apply(); return t; }
    static String[] idioma(String t, String cod) { for (String l : t.split("\n")) { String[] f = l.trim().split("\t"); if (f.length >= 3 && f[0].equals(cod)) return f; } return null; }

    private String apk() throws Adb.Aviso { try { return getPackageManager().getApplicationInfo(JUEGO, 0).sourceDir; } catch (PackageManager.NameNotFoundException e) { throw new Adb.Aviso(R.string.e_juego); } }
    private File carpeta() { File d = getExternalFilesDir(null); d.mkdirs(); return d; }
    private String motor(String que, java.util.function.Consumer<String> oye) throws Exception {
        String[] r = {"", null}; Adb.ejecuta(this, "CLASSPATH=" + getApplicationInfo().sourceDir + " app_process -Xmx768m / local.grisaia.es.nucleo.Motor " + que + " " + carpeta().getPath().replace("/storage/emulated/0", "/sdcard") + " " + DATOS + " " + apk() + " 2>&1", l -> {
            if (l.startsWith("RESUMEN ")) { r[0] = l; anota(que + ": " + l); } else if (l.equals("FIN")) r[1] = "si"; else if (l.startsWith("ERROR ")) { r[1] = l; anota(l); } else if (!l.startsWith("PIEZA ") && !l.startsWith("ORIG ") && !l.startsWith("PROGRESO ")) anota(l);
            oye.accept(l); });
        if (!"si".equals(r[1])) throw new Motor(r[1] == null ? "sin respuesta" : r[1]); return r[0];
    }
    private static int dato(String s, String k) { for (String p : s.split(" ")) if (p.startsWith(k + "=")) return Integer.parseInt(p.substring(k.length() + 1)); return 0; }
    static void borra(File f) { File[] q = f.listFiles(); if (q != null) for (File x : q) borra(x); f.delete(); }

    private void jugar() throws Exception {
        String apk = apk(), ver = getPackageManager().getPackageInfo(JUEGO, 0).versionName; if (!Adb.permiso(this)) throw new Adb.Aviso(R.string.sin_permiso); di(R.string.mirando);
        String cod = pref(this).getString("idioma", "es"), base = repo(this); String[] id = idioma(idiomas(this), cod); if (id == null || id.length < 4 || id[2].equals("-")) throw new Adb.Aviso(R.string.e_red);
        String man = texto(baja(id[2].startsWith("http") ? id[2] : base + id[2], null)), piezas = id[3].startsWith("http") ? id[3] : base + id[3]; File d = carpeta(), pz = new File(d, "piezas"), or = new File(d, "orig"); borra(or); pz.mkdirs(); or.mkdirs();
        Nucleo.escribe(new File(d, "manifiesto.tsv"), man.getBytes(StandardCharsets.UTF_8)); Nucleo.escribe(new File(d, "catalogo.bin"), baja(CDN + "asset/Android/" + ver + "/catalog_pjgs.bin", null));
        Map<String, String[]> packs = new HashMap<>(); List<String> web = new ArrayList<>(); for (String l : man.split("\n")) { String[] f = l.split("\t"); if (f[0].equals("L")) packs.put(f[1], f); else if (f[0].equals("I") && f[1].equals("W")) web.add(f[2]); }
        ExecutorService ex = Executors.newFixedThreadPool(8);
        try {
            List<Future<String>> fe = new ArrayList<>(); for (String n : web) fe.add(ex.submit(() -> insiste(() -> { HttpURLConnection h = abre(CDN + n, "HEAD"); try { int c = h.getResponseCode(); if (c == 403 || c == 404) return ""; if (c != 200) throw new Falla(c, n); return h.getLastModified() > 0 ? n + "\t" + h.getLastModified() / 1000 + "\n" : ""; } finally { h.disconnect(); } })));
            StringBuilder s = new StringBuilder(); for (Future<String> f : fe) s.append(espera(f)); Nucleo.escribe(new File(d, "fechas.tsv"), s.toString().getBytes(StandardCharsets.UTF_8));
            di(R.string.conectando); boolean apagar = Adb.conecta(this, this::di);
            try {
                Adb.ejecuta(this, "am force-stop " + JUEGO); di(R.string.preparando); List<String[]> cola = new ArrayList<>(); long[] tot = {0};
                String plan = motor("plan", l -> { String[] f = l.split(" "); if (f[0].equals("PIEZA")) { String[] q = packs.get(f[1]); File g = new File(pz, f[1]); if (q == null) return; if (!(g.length() == Long.parseLong(q[2]))) { cola.add(new String[]{piezas + f[1], g.getPath(), q[3]}); tot[0] += Long.parseLong(q[2]); } } else if (f[0].equals("ORIG")) cola.add(new String[]{f[2].startsWith("@") ? CDN + "asset/Android/" + ver + "/" + f[2].substring(1) : CDN + f[2], new File(or, f[1]).getPath(), ""}); });
                int faltan = dato(plan, "faltan"), tablas = dato(plan, "tablas"); cad = dato(plan, "caducadas"); fallos = 0; long pide = tot[0] / 1000000 + (faltan > 100 ? 450 : 50); if (d.getUsableSpace() / 1000000 < pide) throw new Motor(getString(R.string.e_espacio, (int) pide));
                if (faltan > 0 || tablas > 0 || !plan.contains("catalogo=bien")) {
                    if (!cola.isEmpty()) baja(ex, cola, tot[0]);
                    di(R.string.preparando); String r = motor("aplica", l -> { if (l.startsWith("PROGRESO ")) { String[] f = l.split(" "); int a = Integer.parseInt(f[1]), b = Integer.parseInt(f[2]); if (b > 0) di2(getString(R.string.poniendo, a, b), a, b); } }); fallos = dato(r, "fallos"); cad = dato(r, "caducadas");
                }
                borra(pz); borra(or); di(R.string.abriendo); anota(Adb.ejecuta(this, "am start -n " + getPackageManager().getLaunchIntentForPackage(JUEGO).getComponent().flattenToString() + " 2>&1"));
            } finally { if (apagar) Adb.apaga(this); else Adb.suelta(this); }
        } finally { ex.shutdownNow(); }
    }
    private static <T> T espera(Future<T> f) throws Exception { try { return f.get(); } catch (ExecutionException e) { throw e.getCause() instanceof Exception ? (Exception) e.getCause() : e; } }
    private void baja(ExecutorService ex, List<String[]> cola, long tot) throws Exception {
        AtomicLong n = new AtomicLong(); int mb = (int) (tot / 1000000) + 1; List<Future<Void>> fs = new ArrayList<>(); anota("descargas: " + cola.size() + ", " + mb + " MB conocidos");
        for (String[] q : cola) fs.add(ex.submit(() -> { byte[] b; try { b = baja(q[0], q[2].isEmpty() ? null : n); } catch (Falla e) { if (!q[2].isEmpty()) throw e; anota("sin original: " + e.getMessage()); return null; } if (!q[2].isEmpty() && !Nucleo.md5(b).equals(q[2])) throw new Falla(0, "descarga dañada " + q[0]); Nucleo.escribe(new File(q[1]), b); return null; }));
        for (Future<Void> f : fs) { while (true) try { f.get(500, TimeUnit.MILLISECONDS); break; } catch (TimeoutException e) { int h = (int) (n.get() / 1000000); di2(getString(R.string.bajando, Math.min(h, mb), mb), h, mb); } catch (ExecutionException e) { throw e.getCause() instanceof Exception ? (Exception) e.getCause() : e; } }
    }
    private void japones() throws Exception {
        if (!Adb.permiso(this)) throw new Adb.Aviso(R.string.sin_permiso); apk(); di(R.string.conectando); boolean apagar = Adb.conecta(this, this::di);
        try { Adb.ejecuta(this, "am force-stop " + JUEGO); di(R.string.quitando); String r = motor("restaura", l -> { }); if (dato(r, "fallos") > 0) throw new Motor(r); } finally { if (apagar) Adb.apaga(this); else Adb.suelta(this); }
    }
}
