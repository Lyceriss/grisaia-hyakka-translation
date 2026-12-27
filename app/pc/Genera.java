import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import local.grisaia.es.nucleo.*;
import org.tukaani.xz.*;

/** Genera los paquetes de diferencias. Lo llama herramientas/publica.py:
 *    java Genera apk lista.tsv muestra tablas/ salida/
 *  lista.tsv: tipo, nombre, original, traducido, url, extra (separados por tabulador). Cada diferencia se aplica y se comprueba antes de guardarla. */
public class Genera {
    static void vari(ByteArrayOutputStream o, long v) { while (v > 127) { o.write((int) (v & 127 | 128)); v >>>= 7; } o.write((int) v); }
    static int h(byte[] d, int i) { long a = 0; for (int k = 0; k < 12; k++) a = a * 0x100000001b3L + d[i + k]; a *= 0x9E3779B97F4A7C15L; return (int) (a >>> 42); }
    static int igual(byte[] a, int p, byte[] b, int i) { int n = Math.min(a.length - p, b.length - i); int m = Arrays.mismatch(a, p, p + n, b, i, i + n); return m < 0 ? n : m; }

    static byte[] dif(byte[] a, byte[] b) {
        int[] t = new int[1 << 22]; Arrays.fill(t, -1); int paso = a.length > 16000000 ? 8 : 4;
        for (int i = (a.length - 12) / paso * paso; i >= 0 && a.length >= 12; i -= paso) t[h(a, i)] = i;
        ByteArrayOutputStream c = new ByteArrayOutputStream(), l = new ByteArrayOutputStream(); int anc = 0, i = 0, esp = 0, fallos = 0;
        while (i + 12 <= b.length) {
            int mej = 0, pos = 0, x = esp + (i - anc);                       // primero, seguir por donde iba (cambios en el sitio)
            if (x >= 0 && x < a.length) { int m = igual(a, x, b, i); if (m >= 12) { mej = m; pos = x; } }
            if (mej < 64) { int p = t[h(b, i)]; if (p >= 0) { int m = igual(a, p, b, i); if (m > mej + 8 && m >= 20) { mej = m; pos = p; } } }
            if (mej == 0) { i++; continue; }
            int q = i; while (q > anc && pos > 0 && a[pos - 1] == b[q - 1]) { q--; pos--; mej++; }
            vari(c, q - anc); vari(c, mej); long z = (long) pos - esp; vari(c, z << 1 ^ z >> 63); l.write(b, anc, q - anc); i = anc = q + mej; esp = pos + mej;
        }
        vari(c, b.length - anc); vari(c, 0); vari(c, 0); l.write(b, anc, b.length - anc);
        return ByteBuffer.allocate(8 + c.size() + l.size()).putInt(b.length).putInt(c.size()).put(c.toByteArray()).put(l.toByteArray()).array();
    }
    static byte[] xz(byte[] d) throws IOException { ByteArrayOutputStream o = new ByteArrayOutputStream(); LZMA2Options p = new LZMA2Options(6); p.setDictSize(Math.max(1 << 20, Math.min(1 << 25, Integer.highestOneBit(Math.max(d.length, 1)) * 2))); try (XZOutputStream x = new XZOutputStream(o, p, XZ.CHECK_CRC32)) { x.write(d); } return o.toByteArray(); }

    static byte[] dato(String[] f, Claves k, String[] info) throws Exception {
        String tipo = f[0]; byte[] cruda = Files.readAllBytes(Path.of(f[2])), nueva = Files.readAllBytes(Path.of(f[3])), d; info[1] = String.valueOf(cruda.length); info[2] = Nucleo.md5(cruda);
        if (tipo.equals("W")) {
            Nucleo.Imagen a = Nucleo.png(cruda), b = Nucleo.png(nueva); byte[] e = dif(a.px, b.px); d = ByteBuffer.allocate(8 + e.length).putInt(b.w).putInt(b.h).put(e).array(); info[0] = f[5];
            if (!Arrays.equals(Nucleo.png(Nucleo.parcheaPng(cruda, d)).px, b.px)) throw new IOException("cartel mal");
        } else {
            if (tipo.equals("P")) { cruda = k.paquete(cruda); nueva = k.paquete(nueva); }
            Nucleo.Paquete a = Nucleo.abre(cruda), b = Nucleo.abre(nueva); ByteArrayOutputStream n = new ByteArrayOutputStream(); DataOutputStream o = new DataOutputStream(n); o.writeInt(b.nodos.size());
            for (int i = 0; i < b.nodos.size(); i++) { long[] m = b.medidas.get(i); o.writeLong(m[0]); o.writeLong(m[1]); o.writeInt((int) m[2]); o.write(b.nodos.get(i).getBytes(StandardCharsets.UTF_8)); o.write(0); }
            o.write(dif(a.datos, b.datos)); d = n.toByteArray(); info[0] = String.valueOf(Nucleo.crc(a.datos));
            byte[] r = Nucleo.parchea(cruda, d); if (!Arrays.equals(Nucleo.abre(r).datos, b.datos)) throw new IOException("paquete mal"); info[3] = String.valueOf(r.length);
        }
        byte[] x = xz(d); if (!Arrays.equals(Nucleo.xz(x, 0, x.length), d)) throw new IOException("xz mal"); return x;
    }

    public static void main(String[] v) throws Exception {
        long t0 = System.currentTimeMillis(); List<byte[]> tm = Claves.muestras(new File(v[3]));
        Claves k = Claves.busca(new File(v[0]), Files.readAllBytes(Path.of(v[2])), tm); System.out.println("claves encontradas en el juego: " + (System.currentTimeMillis() - t0) + " ms");
        List<String[]> L = new ArrayList<>(); for (String s : Files.readAllLines(Path.of(v[1]))) L.add(s.split("\t", -1));
        ExecutorService ex = Executors.newFixedThreadPool(6); List<Future<Object[]>> fs = new ArrayList<>();
        for (String[] f : L) fs.add(ex.submit(() -> { String[] i = {"0", "0", "-", "0"}; try { return new Object[]{f, f[0].equals("T") ? xz(Files.readAllBytes(Path.of(f[3]))) : dato(f, k, i), i}; } catch (Throwable e) { throw new Exception(f[0] + " " + f[1] + ": " + e, e); } }));
        TreeMap<String, List<Object[]>> g = new TreeMap<>(); Map<String, long[]> tot = new TreeMap<>(); int mal = 0;
        for (Future<Object[]> q : fs) try { Object[] r = q.get(); String[] f = (String[]) r[0], i = (String[]) r[2]; byte[] x = (byte[]) r[1];
            g.computeIfAbsent(f[0] + (f[0].equals("P") ? f[1].substring(0, 1) : f[0].equals("W") ? Nucleo.md5(f[1].getBytes()).substring(0, 1) : ""), z -> new ArrayList<>()).add(r); long[] s = tot.computeIfAbsent(f[0], z -> new long[3]); s[0]++; s[1] += x.length; s[2] += Long.parseLong(i[3]); } catch (ExecutionException e) { mal++; System.out.println("FALLO " + e.getCause().getMessage()); }
        ex.shutdown(); if (mal > 0) System.exit(1);
        Path sal = Path.of(v[4]); Files.createDirectories(sal); StringBuilder m = new StringBuilder();
        for (Map.Entry<String, List<Object[]>> e : g.entrySet()) {
            ByteArrayOutputStream o = new ByteArrayOutputStream(); List<String> lin = new ArrayList<>();
            for (Object[] r : e.getValue()) { String[] f = (String[]) r[0], i = (String[]) r[2]; byte[] x = (byte[]) r[1]; lin.add(o.size() + "\t" + x.length + "\t" + Nucleo.md5(x).substring(0, 12) + "\t" + i[0] + "\t" + i[1] + "\t" + i[2] + "\t" + f[4] + "\t" + f[0] + "\t" + f[1]); o.write(x); }
            byte[] b = o.toByteArray(); String n = e.getKey() + "_" + Nucleo.md5(b).substring(0, 16) + ".bin"; Files.write(sal.resolve(n), b); m.append("L\t" + n + "\t" + b.length + "\t" + Nucleo.md5(b) + "\n");
            for (String s : lin) { int p = s.lastIndexOf('\t', s.lastIndexOf('\t') - 1); m.append("I\t").append(s.substring(p + 1)).append('\t').append(n).append('\t').append(s, 0, p).append('\n'); }
        }
        Files.writeString(sal.resolve("piezas.tsv"), m); for (Map.Entry<String, long[]> e : tot.entrySet()) System.out.printf("%s: %d, descarga %.1f MB, montado %.1f MB%n", e.getKey(), e.getValue()[0], e.getValue()[1] / 1e6, e.getValue()[2] / 1e6);
        System.out.println((System.currentTimeMillis() - t0) / 1000 + " s");
    }
}
