package local.grisaia.es;

import android.content.Context;
import android.content.pm.PackageManager;
import android.provider.Settings;
import io.github.muntashirakon.adb.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;

/** Conexion con la depuracion inalambrica del propio movil. */
final class Adb {
    static final String ON = "adb_wifi_enabled";
    static final class Aviso extends Exception { final int id; Aviso(int id) { super("aviso"); this.id = id; } }

    static boolean permiso(Context c) { return c.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS") == PackageManager.PERMISSION_GRANTED; }
    static boolean encendida(Context c) { return Settings.Global.getInt(c.getContentResolver(), ON, 0) == 1; }

    /** Ejecuta una orden como «shell» y entrega cada linea segun sale. */
    static void ejecuta(Context c, String orden, Consumer<String> linea) throws Exception {
        try (AdbStream s = AdbConnectionManager.getInstance(c).openStream("shell:" + orden); BufferedReader r = new BufferedReader(new InputStreamReader(s.openInputStream(), StandardCharsets.UTF_8))) { String l; while ((l = r.readLine()) != null) linea.accept(l); }
    }
    static String ejecuta(Context c, String orden) throws Exception { StringBuilder s = new StringBuilder(); ejecuta(c, orden, l -> s.append(l).append('\n')); return s.toString().trim(); }

    /** Enciende la depuracion inalambrica si hace falta y conecta. Devuelve true si la ha encendido la app (y por tanto hay que apagarla). */
    static boolean conecta(Context c, Consumer<Integer> di) throws Exception {
        AbsAdbConnectionManager m = AdbConnectionManager.getInstance(c); boolean era = encendida(c), mia = era && Trabajo.pref(c).getBoolean("encendida", false);      // mia: la encendio la app y se corto antes de apagarla
        if (m.isConnected()) m.disconnect();
        m.setTimeout(20, java.util.concurrent.TimeUnit.SECONDS); m.setThrowOnUnauthorised(true);
        if (!era) {
            if (!permiso(c)) throw new Aviso(R.string.sin_permiso);
            Settings.Global.putInt(c.getContentResolver(), "development_settings_enabled", 1); Trabajo.pref(c).edit().putBoolean("encendida", true).commit(); Settings.Global.putInt(c.getContentResolver(), ON, 1); Thread.sleep(1500);
            // en una wifi nueva Android la vuelve a apagar y pregunta; al aceptar, la enciende el
            if (!encendida(c)) di.accept(R.string.wifi_pregunta);
            for (int k = 0; k < 90 && !encendida(c); k++) Thread.sleep(1000);
            if (!encendida(c)) throw new Aviso(R.string.e_wifi);
            di.accept(R.string.conectando);
        }
        Exception ult = null;
        for (int k = 0; k < 4; k++) {
            try { if (m.connectTls(c, 8000)) return !era || mia; } catch (AdbPairingRequiredException | AdbAuthenticationFailedException e) { ult = new Aviso(R.string.e_empareja); } catch (InterruptedException | IOException e) { if (!(ult instanceof Aviso)) ult = e; }
            Thread.sleep(1000);
        }
        if (!era) apaga(c);
        if (ult instanceof Aviso) throw ult;
        Trabajo.anota("conexión: " + ult); throw new Aviso(R.string.e_wifi);
    }
    static void apaga(Context c) { try { AdbConnectionManager.getInstance(c).disconnect(); } catch (Exception ignored) { } if (permiso(c)) { Settings.Global.putInt(c.getContentResolver(), ON, 0); Trabajo.pref(c).edit().remove("encendida").apply(); } }
    static void suelta(Context c) { try { AdbConnectionManager.getInstance(c).disconnect(); } catch (Exception ignored) { } }

    /** Tras emparejar: la app se concede el permiso para encender ella la depuracion las siguientes veces. */
    static void prepara(Context c) throws Exception {
        conecta(c, i -> { }); String r = ejecuta(c, "pm grant " + c.getPackageName() + " android.permission.WRITE_SECURE_SETTINGS 2>&1");
        if (!permiso(c)) { suelta(c); throw new IOException("permiso no concedido: " + r); }
        Settings.Global.putLong(c.getContentResolver(), "adb_allowed_connection_time", 0);      // si no, Android olvida el emparejamiento a los 7 dias sin usarse
        apaga(c);
    }
}
