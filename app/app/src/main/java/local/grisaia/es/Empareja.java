package local.grisaia.es;

import android.app.*;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.IBinder;
import io.github.muntashirakon.adb.android.AdbMdns;

/** Espera a que se abra «Vincular con código» y pide las 6 cifras en una notificacion, sin salir de Ajustes. */
public class Empareja extends Service {
    static final String CANAL = "emparejar"; static final int ID = 1;
    private AdbMdns busca; private volatile int puerto; private volatile String host = "127.0.0.1";
    @Override public IBinder onBind(Intent i) { return null; }

    private Notification nota(String t, boolean pide) {
        Notification.Builder b = new Notification.Builder(this, CANAL).setSmallIcon(android.R.drawable.stat_sys_download_done).setContentTitle(getString(R.string.app)).setContentText(t).setOnlyAlertOnce(!pide);
        if (pide) {
            PendingIntent p = PendingIntent.getForegroundService(this, 1, new Intent(this, Empareja.class).setAction("codigo"), PendingIntent.FLAG_MUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            b.addAction(new Notification.Action.Builder(null, getString(R.string.n_boton), p).addRemoteInput(new RemoteInput.Builder("c").setLabel(getString(R.string.n_cifras)).build()).build());
        }
        return b.build();
    }
    private void avisa(String t, boolean pide) { Trabajo.pon(t, 0, 0); getSystemService(NotificationManager.class).notify(ID, nota(t, pide)); }

    @Override public int onStartCommand(Intent i, int f, int id) {
        getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(CANAL, getString(R.string.permiso), NotificationManager.IMPORTANCE_HIGH));
        if (i != null && "codigo".equals(i.getAction())) {
            android.os.Bundle b = RemoteInput.getResultsFromIntent(i); String c = b == null ? i.getStringExtra("c") : String.valueOf(b.getCharSequence("c"));
            startForeground(ID, nota(getString(R.string.n_empareja), false), ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE);
            new Thread(() -> empareja(c == null ? "" : c.replaceAll("\\D", ""))).start(); return START_NOT_STICKY;
        }
        startForeground(ID, nota(getString(R.string.n_espera), false), ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE);
        if (busca == null) { busca = new AdbMdns(this, AdbMdns.SERVICE_TYPE_TLS_PAIRING, (h, p) -> { if (p > 0 && p != puerto) { puerto = p; if (h != null) host = h.getHostAddress(); avisa(getString(R.string.n_codigo), true); } }); busca.start(); }
        return START_NOT_STICKY;
    }
    private void empareja(String c) {
        try {
            if (!AdbConnectionManager.getInstance(this).pair(host, puerto, c)) throw new Exception("rechazado");
            Adb.prepara(this); avisa(getString(R.string.n_bien), false); stopForeground(STOP_FOREGROUND_DETACH); stopSelf();
        } catch (Throwable e) { Trabajo.anota("emparejar: " + e); avisa(getString(R.string.n_mal), true); }
    }
    @Override public void onDestroy() { if (busca != null) busca.stop(); super.onDestroy(); }
}
