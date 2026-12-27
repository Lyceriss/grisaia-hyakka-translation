package local.grisaia.es.nucleo;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.*;

/** Hace el trabajo en la carpeta del juego. Corre como «shell» (app_process), lanzado por la app a traves de la depuracion inalambrica.
 *    Motor plan|aplica|restaura trabajo juego apk
 *  trabajo: carpeta de la app, con manifiesto.tsv, catalogo.bin (tal cual lo da el servidor), fechas.tsv, piezas/ y orig/.
 *  Regla general: solo se toca lo que coincide exactamente con el original para el que se hizo la traduccion; lo demas se queda en japones. */
public final class Motor {
    static final class Pieza { String tipo, nombre, pack, id, md5, url; int off, len, tam; long crc; boolean hecha, vale; int pos = -1; File dest; long fecha; }
    static final class Hecho { String id; long tam, mt; }
    static final String CAT = "aa_encrypted_catalog_cache/catalog_pjgs", TABLAS = "0f9631400e81bc8c", RED = "{UnityEngine.Application.persistentDataPath}/aal/";

    final File tr, ju, apk, me, est; final PrintStream di; final Map<String, Hecho> hechos = new TreeMap<>(); final List<Pieza> piezas = new ArrayList<>(); Claves cl; byte[] remoto; Pieza dic; int caducadas;
    Motor(File tr, File ju, File apk, PrintStream di) { this.tr = tr; this.ju = ju; this.apk = apk; this.di = di; me = new File(ju, "aal/traduccion"); est = new File(me, "estado.tsv"); }      // memoria junto al juego: Android borra la carpeta de la app al desinstalarla y sin ella no se podria volver al japones

    public static void main(String[] v) throws Exception {
        PrintStream o = new PrintStream(new FileOutputStream(FileDescriptor.out), true, "UTF-8"); int r = 0;
        try (RandomAccessFile cf = new RandomAccessFile("/data/local/tmp/grisaia_traduccion.lock", "rw")) {       // uno solo a la vez, aunque la app se haya cerrado a medias
            for (int i = 0; cf.getChannel().tryLock() == null; i++) { if (i > 240) throw new IOException("ya hay otro trabajo en marcha"); Thread.sleep(500); }
            Motor m = new Motor(new File(v[1]), new File(v[2]), new File(v[3]), o); if (v[0].equals("plan")) m.plan(true); else if (v[0].equals("aplica")) m.aplica(); else if (v[0].equals("restaura")) m.restaura(); else throw new IllegalArgumentException(v[0]); o.println("FIN"); }
        catch (Throwable e) { o.println("ERROR " + e); StackTraceElement[] s = e.getStackTrace(); for (int i = 0; i < Math.min(4, s.length); i++) o.println("  en " + s[i]); r = 1; }
        o.flush(); System.exit(r);
    }

    // ---------- estado de lo ya puesto
    void leeEstado() throws IOException { if (est.exists()) for (String l : new String(Nucleo.lee(est), StandardCharsets.UTF_8).split("\n")) { String[] f = l.split("\t"); if (f.length == 4) { Hecho h = new Hecho(); h.id = f[1]; h.tam = Long.parseLong(f[2]); h.mt = Long.parseLong(f[3]); hechos.put(f[0], h); } } }
    synchronized void guarda() throws IOException { StringBuilder s = new StringBuilder(); for (Map.Entry<String, Hecho> e : hechos.entrySet()) s.append(e.getKey()).append('\t').append(e.getValue().id).append('\t').append(e.getValue().tam).append('\t').append(e.getValue().mt).append('\n'); me.mkdirs(); File n = new File(me, "estado.n"); Nucleo.escribe(n, s.toString().getBytes(StandardCharsets.UTF_8)); if (!n.renameTo(est)) { Nucleo.escribe(est, Nucleo.lee(n)); n.delete(); } }
    synchronized void apunta(String k, String id, File f) { Hecho h = new Hecho(); h.id = id; h.tam = f.length(); h.mt = f.lastModified() / 1000; hechos.put(k, h); }
    boolean igual(String k, String id, File f) { Hecho h = hechos.get(k); return h != null && (id == null || h.id.equals(id)) && f.isFile() && f.length() == h.tam && f.lastModified() / 1000 == h.mt; }

    void carga() throws Exception {
        File t = new File(ju, TABLAS), p = new File(ju, "aa_encrypted_cache"); File[] q = p.listFiles(); byte[] mu = null;
        if (!t.isDirectory() || q == null) throw new IOException("SINDATOS");
        for (File f : q) if (f.length() > 64 && !hechos.containsKey("P:" + f.getName())) { mu = new byte[16]; try (DataInputStream i = new DataInputStream(new FileInputStream(f))) { i.readFully(mu); } break; }
        if (mu == null) throw new IOException("SINDATOS");
        cl = Claves.busca(apk, mu, Claves.muestras(t)); remoto = cl.paquete(Nucleo.lee(new File(tr, "catalogo.bin")));
    }

    // ---------- que hay que hacer
    void plan(boolean cuenta) throws Exception {
        leeEstado(); carga(); Map<String, Long> fe = new HashMap<>(); File ff = new File(tr, "fechas.tsv");
        if (ff.exists()) for (String l : new String(Nucleo.lee(ff), StandardCharsets.UTF_8).split("\n")) { String[] x = l.split("\t"); if (x.length == 2) fe.put(x[0], Long.parseLong(x[1])); }
        for (String l : new String(Nucleo.lee(new File(tr, "manifiesto.tsv")), StandardCharsets.UTF_8).split("\n")) {
            String[] f = l.split("\t", -1); if (f[0].equals("V") && !f[1].equals("1")) throw new IOException("ACTUALIZA"); if (!f[0].equals("I")) continue;
            Pieza p = new Pieza(); p.tipo = f[1]; p.nombre = f[2]; p.pack = f[3]; p.off = Integer.parseInt(f[4]); p.len = Integer.parseInt(f[5]); p.id = f[6]; p.crc = Long.parseLong(f[7]); p.tam = Integer.parseInt(f[8]); p.md5 = f[9]; p.url = f[10];
            if (p.nombre.contains("..") || p.nombre.startsWith("/") || p.pack.contains("/")) throw new IOException("manifiesto no válido"); if (p.tipo.equals("T")) dic = p; else piezas.add(p);
        }
        List<long[]> pares = new ArrayList<>(); for (Pieza p : piezas) if (!p.tipo.equals("W")) pares.add(new long[]{p.crc, p.tam}); Map<Long, Integer> en = Nucleo.entradas(remoto, pares);
        Set<String> packs = new TreeSet<>(); int hay = 0, faltan = 0;
        try (ZipFile z = new ZipFile(apk)) {
            for (Pieza p : piezas) {
                String k = p.tipo + ":" + p.nombre; File org = new File(tr, "orig/" + Nucleo.md5(p.nombre.getBytes(StandardCharsets.UTF_8)));
                if (p.tipo.equals("W")) {
                    p.dest = new File(ju, "CacheWebTextures/" + p.nombre); Long s = fe.get(p.nombre); p.fecha = s == null ? -1 : s; if (s == null || !p.dest.getParentFile().isDirectory()) { if (s == null) caducadas++; continue; }
                    p.vale = true; if (igual(k, p.id, p.dest) && hechos.get(k).mt == s) { p.hecha = true; hay++; continue; }
                    if (s != p.crc && org.exists() && !es(org, p)) { p.vale = false; caducadas++; continue; }      // cartel cambiado en el servidor
                    if (s != p.crc || !es(p.dest, p)) { if (!es(org, p)) di.println("ORIG " + org.getName() + " " + p.url); }
                } else {
                    Integer pos = en.get(p.crc & 0xffffffffL | (long) p.tam << 32); if (pos == null) { caducadas++; continue; } p.pos = pos;
                    if (p.tipo.equals("P")) p.dest = new File(ju, "aa_encrypted_cache/" + p.nombre); else { p.dest = new File(ju, "aal/" + p.nombre); if (Nucleo.redirige(remoto, p.nombre, "x") == null) { caducadas++; continue; } }
                    if (p.tipo.equals("A")) { ZipEntry e = z.getEntry("assets/aa/Android/" + p.nombre); if (e == null || e.getSize() != p.tam) { caducadas++; continue; } }
                    p.vale = true; if (igual(k, p.id, p.dest)) { p.hecha = true; hay++; continue; }
                    if (!p.tipo.equals("A") && !(p.tipo.equals("P") && es(p.dest, p)) && !es(org, p)) di.println("ORIG " + org.getName() + " @" + p.url);
                }
                faltan++; packs.add(p.pack);
            }
        }
        int tablas = 0; for (File f : tablas()) if (!igual("T:" + f.getName(), dic.id, f)) tablas++;
        if (tablas > 0) packs.add(dic.pack); if (!cuenta) return;
        for (String s : packs) di.println("PIEZA " + s);
        di.println("RESUMEN hechas=" + hay + " faltan=" + faltan + " tablas=" + tablas + " caducadas=" + caducadas + " catalogo=" + (catalogos(false) ? "bien" : "poner"));
    }
    File[] tablas() { File[] f = new File(ju, TABLAS).listFiles(File::isFile); return f == null ? new File[0] : f; }
    static boolean es(File f, Pieza p) throws IOException { return f.isFile() && f.length() == p.tam && Nucleo.md5(Nucleo.lee(f)).equals(p.md5); }

    byte[] diferencia(Pieza p) throws IOException { byte[] b = new byte[p.len]; try (RandomAccessFile r = new RandomAccessFile(new File(tr, "piezas/" + p.pack), "r")) { r.seek(p.off); r.readFully(b); } if (!Nucleo.md5(b).startsWith(p.id)) throw new IOException("descarga dañada: " + p.pack); return Nucleo.xz(b, 0, b.length); }
    byte[] original(Pieza p) throws IOException {
        byte[] b = null; File org = new File(tr, "orig/" + Nucleo.md5(p.nombre.getBytes(StandardCharsets.UTF_8)));
        if (p.tipo.equals("A")) try (ZipFile z = new ZipFile(apk); InputStream i = z.getInputStream(z.getEntry("assets/aa/Android/" + p.nombre))) { b = Nucleo.todo(i, p.tam); }
        else for (File f : new File[]{org, p.tipo.equals("E") ? null : p.dest}) if (f != null && f.isFile() && f.length() == p.tam) { b = Nucleo.lee(f); if (Nucleo.md5(b).equals(p.md5)) break; b = null; }
        if (b == null || !Nucleo.md5(b).equals(p.md5)) throw new IOException("no coincide con el original"); return b;
    }

    // ---------- aplicar
    void aplica() throws Exception {
        plan(false); List<Pieza> L = new ArrayList<>(); boolean toca = false; for (Pieza p : piezas) if (p.vale && !p.hecha) { L.add(p); toca |= !p.tipo.equals("W"); }
        Set<String> valen = new HashSet<>(); for (Pieza p : piezas) if (p.vale) valen.add(p.tipo + ":" + p.nombre); List<String> sobran = new ArrayList<>(); for (String k : hechos.keySet()) if (k.charAt(0) != 'T' && !valen.contains(k)) sobran.add(k);
        for (String k : sobran) if (k.charAt(0) != 'W') toca = true;
        if (toca) borra(new File(ju, "com.unity.addressables"));      // mientras se trabaja, el juego no debe ver un catalogo que no cuadre
        for (String k : sobran) quita(k);
        guarda(); File aal = new File(ju, "aal"); aal.mkdirs(); int n = L.size(); L.sort((a, b) -> b.tam - a.tam); di.println("PROGRESO 0 " + n);
        Semaphore mem = new Semaphore(100, true); ExecutorService ex = Executors.newFixedThreadPool(4); List<Future<?>> fs = new ArrayList<>(); int[] c = {0, 0};
        for (Pieza p : L) fs.add(ex.submit(() -> {
            int pide = Math.min(100, 4 + p.tam / 100000); String k = p.tipo + ":" + p.nombre;
            try {
                mem.acquire(pide);
                try {
                    byte[] o = original(p), d = diferencia(p), r;
                    if (p.tipo.equals("W")) r = Nucleo.parcheaPng(o, d); else { if (p.tipo.equals("P")) o = cl.paquete(o); r = Nucleo.parchea(o, d); o = null; d = null; if (p.tipo.equals("P")) r = cl.paquete(r); }
                    synchronized (hechos) { hechos.remove(k); }
                    if (p.tipo.equals("W")) { p.dest.delete(); Nucleo.escribe(p.dest, r); if (!p.dest.setLastModified(p.fecha * 1000) || p.dest.lastModified() / 1000 != p.fecha) { p.dest.delete(); throw new IOException("no se puede poner la fecha"); } }
                    else Nucleo.escribe(p.dest, r);
                    if (p.dest.length() != r.length) throw new IOException("no se ha escrito entero"); synchronized (hechos) { apunta(k, p.id, p.dest); } p.hecha = true;
                } finally { mem.release(pide); }
            } catch (Throwable e) { synchronized (c) { c[1]++; di.println("FALLO " + k + " " + e); } }
            synchronized (c) { if (++c[0] % 10 == 0 || c[0] == n) di.println("PROGRESO " + c[0] + " " + n); if (c[0] % 50 == 0) synchronized (hechos) { try { guarda(); } catch (IOException e) { di.println("AVISO " + e); } } }
        }));
        for (Future<?> f : fs) f.get(); ex.shutdown(); guarda();
        int t = tablasEs(); guarda(); boolean cat = catalogos(true);
        if (!cat) { borra(new File(ju, "com.unity.addressables")); throw new IOException("no se ha podido escribir el catálogo"); }
        int h = 0; for (Pieza p : piezas) if (p.hecha) h++; di.println("RESUMEN hechas=" + h + " fallos=" + c[1] + " tablas=" + t + " caducadas=" + caducadas);
    }
    /** Quita algo nuestro que ya no vale; el juego lo vuelve a bajar. Solo si sigue siendo el archivo que pusimos. */
    void quita(String k) { String n = k.substring(2); File f = new File(ju, (k.charAt(0) == 'P' ? "aa_encrypted_cache/" : k.charAt(0) == 'W' ? "CacheWebTextures/" : "aal/") + n); if (igual(k, null, f)) f.delete(); hechos.remove(k); }
    static void borra(File f) { File[] q = f.listFiles(); if (q != null) for (File x : q) borra(x); f.delete(); }

    int tablasEs() throws Exception {
        List<File> L = new ArrayList<>(); for (File f : tablas()) if (!igual("T:" + f.getName(), dic.id, f)) L.add(f); if (L.isEmpty()) return 0;
        Tablas t = new Tablas(diferencia(dic)); File cp = new File(me, "copias"); cp.mkdirs(); int n = 0;
        for (File f : L) try {
            File ja = new File(cp, f.getName() + ".ja"), es = new File(cp, f.getName() + ".es"); byte[] j;
            try { j = cl.tabla(Nucleo.lee(f), false); if (ja.exists() && es.exists()) j = Tablas.original(j, Nucleo.lee(ja), Nucleo.lee(es)); } catch (java.security.GeneralSecurityException e) { if (!ja.exists()) throw e; j = Nucleo.lee(ja); }      // archivo a medias: vale la copia
            byte[] r = t.traduce(j);
            if (r != null) { Nucleo.escribe(ja, j); Nucleo.escribe(es, r); Nucleo.escribe(f, cl.tabla(r, true)); n++; }
            else if (ja.exists()) { Nucleo.escribe(f, cl.tabla(j, true)); ja.delete(); es.delete(); }
            apunta("T:" + f.getName(), dic.id, f);
        } catch (Exception e) { di.println("FALLO T:" + f.getName() + " " + e); }
        return n;
    }

    /** Catalogos con los tamanos nuevos y las rutas a aal/. escribe=false: solo dice si los que hay son los que tocan. */
    boolean catalogos(boolean escribe) throws Exception {
        Map<String, byte[]> q = new LinkedHashMap<>(); byte[] loc; try (ZipFile z = new ZipFile(apk); InputStream i = z.getInputStream(z.getEntry("assets/aa/catalog.bin"))) { loc = Nucleo.todo(i, 2000000); }
        byte[] rem = remoto.clone();
        for (Pieza p : piezas) if (p.hecha && !p.tipo.equals("W")) {
            Nucleo.ponTamano(rem, p.pos, (int) p.dest.length()); if (p.tipo.equals("P")) continue; byte[] x = Nucleo.redirige(rem, p.nombre, RED + p.nombre); if (x == null) return false; rem = x;
            if (p.tipo.equals("A")) { int a = Nucleo.entrada(loc, p.crc, p.tam); byte[] y = a < 0 ? null : Nucleo.redirige(loc, p.nombre, RED + p.nombre); if (y == null) return false; Nucleo.ponTamano(y, a, (int) p.dest.length()); loc = y; }
        }
        q.put("catalog_pjgs", loc); for (String s : Nucleo.nombresCatalogo("/storage/emulated/0/Android/data/jp.clyre.pjgs/files/" + CAT)) q.put(s, rem);
        File d = new File(ju, "com.unity.addressables"); if (escribe) d.mkdirs(); boolean bien = true;
        for (Map.Entry<String, byte[]> e : q.entrySet()) { byte[] h = Nucleo.md5(e.getValue()).getBytes(StandardCharsets.US_ASCII); File b = new File(d, e.getKey() + ".bin"), g = new File(d, e.getKey() + ".hash"); if (escribe && !(son(b, e.getValue()) && son(g, h))) { Nucleo.escribe(b, e.getValue()); Nucleo.escribe(g, h); } bien &= son(b, e.getValue()) && son(g, h); }
        return bien;
    }
    static boolean son(File f, byte[] d) throws IOException { return f.isFile() && f.length() == d.length && Arrays.equals(Nucleo.lee(f), d); }

    // ---------- volver al japones
    void restaura() throws Exception {
        leeEstado(); borra(new File(ju, "com.unity.addressables")); int n = 0; for (String k : new ArrayList<>(hechos.keySet())) if (k.charAt(0) != 'T') { quita(k); n++; }
        File cp = new File(me, "copias"); File[] q = cp.listFiles((d, x) -> x.endsWith(".ja")); int t = 0, mal = 0;
        if (q != null && q.length > 0) {
            File[] pk = new File(ju, "aa_encrypted_cache").listFiles(); byte[] mu = new byte[16]; if (pk == null || pk.length == 0) throw new IOException("SINDATOS"); for (File f : pk) if (f.length() > 64) { try (DataInputStream i = new DataInputStream(new FileInputStream(f))) { i.readFully(mu); } break; }
            cl = Claves.busca(apk, mu, Claves.muestras(new File(ju, TABLAS)));
            for (File c : q) { String b = c.getName().substring(0, c.getName().length() - 3); File f = new File(ju, TABLAS + "/" + b), es = new File(cp, b + ".es"); try { if (f.exists()) Nucleo.escribe(f, cl.tabla(Tablas.original(cl.tabla(Nucleo.lee(f), false), Nucleo.lee(c), Nucleo.lee(es)), true)); c.delete(); es.delete(); t++; } catch (Exception e) { mal++; di.println("FALLO T:" + b + " " + e); } }
        }
        if (mal == 0) borra(new File(ju, "aal")); else guarda();      // si algo falla, las copias se quedan para reintentarlo
        di.println("RESUMEN quitadas=" + n + " tablas=" + t + " fallos=" + mal);
    }
}
