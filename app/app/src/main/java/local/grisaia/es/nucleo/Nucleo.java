package local.grisaia.es.nucleo;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.*;
import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.tukaani.xz.LZMAInputStream;
import org.tukaani.xz.XZInputStream;

/** Formatos del juego y aplicacion de las diferencias. Sin nada de Android: lo usan igual el movil y el PC.
 *  Las claves NO estan aqui: se buscan en el juego instalado (ver Claves). */
public final class Nucleo {
    private Nucleo() { }

    // ---------- utilidades
    public static byte[] lee(File f) throws IOException {
        try (RandomAccessFile r = new RandomAccessFile(f, "r")) { byte[] b = new byte[(int) r.length()]; r.readFully(b); return b; }
    }
    public static byte[] todo(InputStream i, int pista) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream(Math.max(pista, 8192)); byte[] b = new byte[65536]; int n;
        while ((n = i.read(b)) > 0) o.write(b, 0, n);
        return o.toByteArray();
    }
    /** Sin recrear el archivo: conserva dueno y permisos. */
    public static void escribe(File f, byte[] d) throws IOException { try (FileOutputStream o = new FileOutputStream(f)) { o.write(d); } }
    public static String md5(byte[] d) { return hex(resumen("MD5", d)); }
    static byte[] resumen(String alg, byte[]... d) {
        try { MessageDigest m = MessageDigest.getInstance(alg); for (byte[] x : d) m.update(x); return m.digest(); } catch (Exception e) { throw new IllegalStateException(e); }
    }
    static String hex(byte[] b) { StringBuilder s = new StringBuilder(); for (byte x : b) s.append(Character.forDigit((x >> 4) & 15, 16)).append(Character.forDigit(x & 15, 16)); return s.toString(); }
    public static long crc(byte[] d) { CRC32 c = new CRC32(); c.update(d); return c.getValue(); }
    static ByteBuffer le(byte[] b) { return ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN); }

    // ---------- UnityFS
    public static final class Paquete { public String motor; public List<String> nodos = new ArrayList<>(); public List<long[]> medidas = new ArrayList<>(); public byte[] datos; }

    static byte[] descomprime(byte[] p, int o, int cz, int uz, int modo) throws IOException {
        byte[] r = new byte[uz];
        if (modo == 0) System.arraycopy(p, o, r, 0, uz);
        else if (modo == 1) {
            int dic = le(p).getInt(o + 1);
            try (LZMAInputStream z = new LZMAInputStream(new ByteArrayInputStream(p, o + 5, cz - 5), uz, p[o], dic)) { z.enableRelaxedEndCondition(); new DataInputStream(z).readFully(r); }
        } else lz4(p, o, cz, r);
        return r;
    }
    static void lz4(byte[] s, int i, int n, byte[] d) throws IOException {
        int fin = i + n, o = 0;
        while (i < fin) {
            int t = s[i++] & 255, l = t >> 4, b;
            if (l == 15) do { b = s[i++] & 255; l += b; } while (b == 255);
            System.arraycopy(s, i, d, o, l); i += l; o += l;
            if (i >= fin) break;
            int dist = (s[i] & 255) | (s[i + 1] & 255) << 8; i += 2; l = t & 15;
            if (l == 15) do { b = s[i++] & 255; l += b; } while (b == 255);
            l += 4; if (dist == 0 || dist > o) throw new IOException("lz4 dañado");
            for (int k = 0; k < l; k++, o++) d[o] = d[o - dist];
        }
        if (o != d.length) throw new IOException("lz4 incompleto");
    }
    /** Bloque LZ4 de d[a, a+n); devuelve los bytes escritos en s, o -1 si no ahorra nada. */
    static int comprimeLz4(byte[] d, int a, int n, byte[] s, int[] tabla) {
        Arrays.fill(tabla, -1); int i = a, anc = a, fin = a + n, lim = fin - 12, o = 0, fallos = 0;
        while (i < lim) {
            int v = (d[i] & 255) | (d[i + 1] & 255) << 8 | (d[i + 2] & 255) << 16 | d[i + 3] << 24, h = (v * -1640531535) >>> 16, r = tabla[h]; tabla[h] = i;
            if (r < 0 || i - r > 65535 || d[r] != d[i] || d[r + 1] != d[i + 1] || d[r + 2] != d[i + 2] || d[r + 3] != d[i + 3]) { i += 1 + (fallos++ >> 6); continue; }
            fallos = 0;
            while (i > anc && r > a && d[i - 1] == d[r - 1]) { i--; r--; }
            int m = 4; while (i + m < fin - 5 && d[r + m] == d[i + m]) m++;
            int lit = i - anc; if (o + lit + lit / 255 + m / 255 + 16 > n) return -1;
            int tk = o++; o = largo(s, o, lit); System.arraycopy(d, anc, s, o, lit); o += lit; s[o++] = (byte) (i - r); s[o++] = (byte) ((i - r) >> 8);
            o = largo(s, o, m - 4); s[tk] = (byte) (Math.min(lit, 15) << 4 | Math.min(m - 4, 15)); i += m; anc = i;
        }
        int lit = fin - anc; if (o + lit + lit / 255 + 2 > n) return -1;
        s[o++] = (byte) (Math.min(lit, 15) << 4); o = largo(s, o, lit); System.arraycopy(d, anc, s, o, lit); return o + lit;
    }
    private static int largo(byte[] s, int o, int l) { if (l < 15) return o; l -= 15; while (l >= 255) { s[o++] = (byte) 255; l -= 255; } s[o++] = (byte) l; return o; }

    static String cad(ByteBuffer b) { int a = b.position(); while (b.get() != 0) { } return new String(b.array(), a, b.position() - 1 - a, StandardCharsets.UTF_8); }

    public static Paquete abre(byte[] p) throws IOException {
        if (p.length < 64 || p[0] != 'U' || p[5] != 'F') throw new IOException("no es un paquete UnityFS");
        ByteBuffer b = ByteBuffer.wrap(p); cad(b); int ver = b.getInt(); cad(b); Paquete r = new Paquete(); r.motor = cad(b);
        b.getLong(); int cz = b.getInt(), uz = b.getInt(), fl = b.getInt(), o = b.position();
        if (ver >= 7) o = (o + 15) & ~15;
        int oi = o; if ((fl & 0x80) != 0) oi = p.length - cz; else o += cz;
        ByteBuffer q = ByteBuffer.wrap(descomprime(p, oi, cz, uz, fl & 63)); q.position(16);
        int n = q.getInt(); int[][] bl = new int[n][]; long total = 0;
        for (int i = 0; i < n; i++) { bl[i] = new int[]{q.getInt(), q.getInt(), q.getShort()}; total += bl[i][0]; }
        int m = q.getInt(); for (int i = 0; i < m; i++) { r.medidas.add(new long[]{q.getLong(), q.getLong(), q.getInt()}); r.nodos.add(cad(q)); }
        if ((fl & 0x200) != 0) o = (o + 15) & ~15;
        r.datos = new byte[(int) total]; int d = 0;
        for (int[] x : bl) { byte[] t = descomprime(p, o, x[1], x[0], x[2] & 63); System.arraycopy(t, 0, r.datos, d, t.length); d += t.length; o += x[1]; }
        return r;
    }

    /** Monta un paquete UnityFS con bloques LZ4 de 128 KB. */
    public static byte[] monta(Paquete p) throws IOException {
        int T = 131072, n = (p.datos.length + T - 1) / T; ByteArrayOutputStream cuerpo = new ByteArrayOutputStream(p.datos.length / 2), info = new ByteArrayOutputStream();
        DataOutputStream di = new DataOutputStream(info); di.write(new byte[16]); di.writeInt(n); byte[] s = new byte[T + 1024]; int[] tabla = new int[65536];
        for (int i = 0; i < n; i++) {
            int a = i * T, l = Math.min(T, p.datos.length - a), c = comprimeLz4(p.datos, a, l, s, tabla);
            di.writeInt(l); di.writeInt(c < 0 ? l : c); di.writeShort(c < 0 ? 0 : 2); cuerpo.write(c < 0 ? p.datos : s, c < 0 ? a : 0, c < 0 ? l : c);
        }
        di.writeInt(p.nodos.size());
        for (int i = 0; i < p.nodos.size(); i++) { long[] m = p.medidas.get(i); di.writeLong(m[0]); di.writeLong(m[1]); di.writeInt((int) m[2]); di.write(p.nodos.get(i).getBytes(StandardCharsets.UTF_8)); di.write(0); }
        byte[] inf = info.toByteArray(), ci = new byte[inf.length + 1024]; int c = comprimeLz4(inf, 0, inf.length, ci, tabla), modo = 2; if (c < 0) { ci = inf; c = inf.length; modo = 0; }
        int cab = 8 + 4 + 6 + p.motor.length() + 1 + 20, o1 = (cab + 15) & ~15, o2 = (o1 + c + 15) & ~15; long tam = (long) o2 + cuerpo.size();
        ByteArrayOutputStream o = new ByteArrayOutputStream((int) tam); DataOutputStream d = new DataOutputStream(o);
        d.write("UnityFS\0".getBytes(StandardCharsets.US_ASCII)); d.writeInt(8); d.write("5.x.x\0".getBytes(StandardCharsets.US_ASCII)); d.write(p.motor.getBytes(StandardCharsets.US_ASCII)); d.write(0);
        d.writeLong(tam); d.writeInt(c); d.writeInt(inf.length); d.writeInt(0x240 | modo); d.write(new byte[o1 - cab]); d.write(ci, 0, c); d.write(new byte[o2 - o1 - c]); cuerpo.writeTo(o);
        return o.toByteArray();
    }

    // ---------- diferencias: xz de [n control][control][literales]; control = (literales, copia, salto desde donde iba)
    static void vari(ByteArrayOutputStream o, long v) { while (v > 127) { o.write((int) (v & 127 | 128)); v >>>= 7; } o.write((int) v); }
    static long vari(ByteBuffer b) { long r = 0; int s = 0, x; do { x = b.get(); r |= (long) (x & 127) << s; s += 7; } while ((x & 128) != 0); return r; }

    static byte[] une(byte[] a, ByteBuffer d) throws IOException {
        int tam = d.getInt(), nc = d.getInt(); ByteBuffer c = d.duplicate(); c.limit(d.position() + nc); int l = d.position() + nc, o = 0; long p = 0; byte[] r = new byte[tam], f = d.array();
        while (c.hasRemaining()) {
            int nl = (int) vari(c), cp = (int) vari(c); long z = vari(c); System.arraycopy(f, l, r, o, nl); l += nl; o += nl;
            p += (z >>> 1) ^ -(z & 1); System.arraycopy(a, (int) p, r, o, cp); o += cp; p += cp;
        }
        if (o != tam) throw new IOException("diferencia incompleta");
        return r;
    }
    public static byte[] xz(byte[] b, int o, int n) throws IOException { try (XZInputStream x = new XZInputStream(new ByteArrayInputStream(b, o, n))) { return todo(x, n * 3); } }

    /** Aplica a un paquete (sin cifrar) su diferencia y lo devuelve montado. El CRC del contenido no puede cambiar: el juego lo comprueba. */
    public static byte[] parchea(byte[] orig, byte[] dif) throws IOException {
        Paquete a = abre(orig), r = new Paquete(); long crc = crc(a.datos); ByteBuffer d = ByteBuffer.wrap(dif); r.motor = a.motor; int n = d.getInt();
        for (int i = 0; i < n; i++) { r.medidas.add(new long[]{d.getLong(), d.getLong(), d.getInt()}); r.nodos.add(cad(d)); }
        r.datos = une(a.datos, d); a.datos = null; if (crc(r.datos) != crc) throw new IOException("el resultado no es el esperado");
        return monta(r);
    }

    // ---------- PNG: a pixeles RGBA y vuelta
    public static final class Imagen { public int w, h; public byte[] px; }
    public static Imagen png(byte[] p) throws IOException {
        ByteBuffer b = ByteBuffer.wrap(p); b.position(8); Imagen r = new Imagen(); int bits = 0, tipo = 0; byte[] pal = null, tr = null; ByteArrayOutputStream z = new ByteArrayOutputStream(p.length);
        while (b.remaining() >= 12) {
            int n = b.getInt(), t = b.getInt(), o = b.position();
            if (t == 0x49484452) { r.w = b.getInt(); r.h = b.getInt(); bits = b.get(); tipo = b.get(); b.get(); b.get(); if (b.get() != 0 || bits == 16) throw new IOException("PNG no admitido"); }
            else if (t == 0x504c5445) pal = Arrays.copyOfRange(p, o, o + n); else if (t == 0x74524e53) tr = Arrays.copyOfRange(p, o, o + n); else if (t == 0x49444154) z.write(p, o, n);
            b.position(o + n + 4);
        }
        int can = tipo == 6 ? 4 : tipo == 2 ? 3 : tipo == 4 ? 2 : 1, bpp = Math.max(1, can * bits / 8), fila = (r.w * can * bits + 7) / 8; byte[] ant = new byte[fila], act = new byte[fila]; r.px = new byte[r.w * r.h * 4]; int k = 0;
        try (DataInputStream i = new DataInputStream(new InflaterInputStream(new ByteArrayInputStream(z.toByteArray())))) {
            for (int y = 0; y < r.h; y++) {
                int f = i.readUnsignedByte(); i.readFully(act);
                for (int x = 0; x < fila; x++) { int iz = x >= bpp ? act[x - bpp] & 255 : 0, ar = ant[x] & 255, di = x >= bpp ? ant[x - bpp] & 255 : 0; act[x] += f == 1 ? iz : f == 2 ? ar : f == 3 ? (iz + ar) / 2 : f == 4 ? paeth(iz, ar, di) : 0; }
                for (int x = 0; x < r.w; x++, k += 4) {
                    int R, G, B, A = 255;
                    if (tipo == 6 || tipo == 2) { int q = x * can; R = act[q]; G = act[q + 1]; B = act[q + 2]; if (tipo == 6) A = act[q + 3]; else if (tr != null && (R & 255) == (tr[1] & 255) && (G & 255) == (tr[3] & 255) && (B & 255) == (tr[5] & 255)) A = 0; }
                    else {
                        int v = bits == 8 ? act[x * can] & 255 : (act[x * bits / 8] & 255) >> (8 - bits - x * bits % 8) & (1 << bits) - 1;
                        if (tipo == 3) { R = pal[v * 3]; G = pal[v * 3 + 1]; B = pal[v * 3 + 2]; if (tr != null && v < tr.length) A = tr[v]; } else { R = G = B = v * 255 / ((1 << bits) - 1); if (tipo == 4) A = act[x * 2 + 1]; }
                    }
                    r.px[k] = (byte) R; r.px[k + 1] = (byte) G; r.px[k + 2] = (byte) B; r.px[k + 3] = (byte) A;
                }
                byte[] t = ant; ant = act; act = t;
            }
        }
        return r;
    }
    private static int paeth(int a, int b, int c) { int p = a + b - c, x = Math.abs(p - a), y = Math.abs(p - b), z = Math.abs(p - c); return x <= y && x <= z ? a : y <= z ? b : c; }
    public static byte[] png(Imagen m) throws IOException {
        int fila = m.w * 4; ByteArrayOutputStream z = new ByteArrayOutputStream(m.px.length / 3); byte[][] c = new byte[3][fila + 1]; Deflater df = new Deflater(6);
        try (DeflaterOutputStream o = new DeflaterOutputStream(z, df, 65536)) {
            for (int y = 0; y < m.h; y++) {      // de los filtros 1, 2 y 4, el de menor suma
                int mejor = 0; long sm = Long.MAX_VALUE;
                for (int f = 0; f < 3; f++) {
                    byte[] s = c[f]; s[0] = (byte) (f == 0 ? 1 : f == 1 ? 2 : 4); long t = 0; int b = y * fila;
                    for (int x = 0; x < fila; x++) { int iz = x >= 4 ? m.px[b + x - 4] & 255 : 0, ar = y > 0 ? m.px[b + x - fila] & 255 : 0, di = x >= 4 && y > 0 ? m.px[b + x - fila - 4] & 255 : 0; s[x + 1] = (byte) (m.px[b + x] - (f == 0 ? iz : f == 1 ? ar : paeth(iz, ar, di))); t += Math.abs(s[x + 1]); }
                    if (t < sm) { sm = t; mejor = f; }
                }
                o.write(c[mejor]);
            }
        } finally { df.end(); }
        ByteArrayOutputStream r = new ByteArrayOutputStream(z.size() + 64); r.write(new byte[]{(byte) 137, 80, 78, 71, 13, 10, 26, 10});
        trozo(r, "IHDR", ByteBuffer.allocate(13).putInt(m.w).putInt(m.h).put(new byte[]{8, 6, 0, 0, 0}).array()); trozo(r, "IDAT", z.toByteArray()); trozo(r, "IEND", new byte[0]); return r.toByteArray();
    }
    private static void trozo(ByteArrayOutputStream r, String t, byte[] d) throws IOException { DataOutputStream o = new DataOutputStream(r); byte[] n = t.getBytes(StandardCharsets.US_ASCII); CRC32 c = new CRC32(); c.update(n); c.update(d); o.writeInt(d.length); o.write(n); o.write(d); o.writeInt((int) c.getValue()); }
    public static byte[] parcheaPng(byte[] orig, byte[] dif) throws IOException { Imagen a = png(orig), r = new Imagen(); ByteBuffer d = ByteBuffer.wrap(dif); r.w = d.getInt(); r.h = d.getInt(); r.px = une(a.px, d); return png(r); }

    // ---------- catalogo binario de Addressables
    static int busca(byte[] h, byte[] n, int desde) { sig: for (int i = desde; i <= h.length - n.length; i++) { for (int k = 0; k < n.length; k++) if (h[i + k] != n[k]) continue sig; return i; } return -1; }
    static int unica(byte[] h, byte[] n) { int p = busca(h, n, 0); return p < 0 || busca(h, n, p + 1) >= 0 ? -1 : p; }
    static byte[] par(long a, long b) { return ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putInt((int) a).putInt((int) b).array(); }
    /** Posicion de la entrada [crc][tamano] de un paquete, o -1 si el catalogo ya no tiene justo esa version. */
    public static int entrada(byte[] c, long crc, long tam) { return unica(c, par(crc, tam)); }
    /** Todas las entradas de una vez (el catalogo pesa 1,6 MB y hay cientos). */
    public static Map<Long, Integer> entradas(byte[] c, Collection<long[]> pares) {
        Map<Long, Integer> r = new HashMap<>(); for (long[] p : pares) r.put(p[0] & 0xffffffffL | p[1] << 32, -1); ByteBuffer b = le(c);
        for (int i = 0; i + 8 <= c.length; i++) { long v = b.getLong(i); Integer x = r.get(v); if (x != null) r.put(v, x == -1 ? i : -2); }
        r.values().removeIf(x -> x < 0); return r;
    }
    public static void ponTamano(byte[] c, int pos, int nuevo) { le(c).putInt(pos + 4, nuevo); }
    /** Cambia la ruta de un paquete por otra (cadena nueva al final). null si no se puede hacer con seguridad. */
    public static byte[] redirige(byte[] c, String nombre, String ruta) {
        byte[] n = nombre.getBytes(StandardCharsets.UTF_8), k = ByteBuffer.allocate(4 + n.length).order(ByteOrder.LITTLE_ENDIAN).putInt(n.length).put(n).array(); int on = unica(c, k); if (on < 0) return null;
        int nodo = on + k.length; if (nodo + 4 > c.length || le(c).getInt(nodo) != on + 4) return null;
        int campo = unica(c, ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(nodo | 0x40000000).array()); if (campo < 0) return null;
        int fin = (c.length + 3) & ~3; byte[] rb = ruta.getBytes(StandardCharsets.UTF_8), r = Arrays.copyOf(c, fin + 4 + rb.length + 4); ByteBuffer b = le(r); b.putInt(fin, rb.length); System.arraycopy(rb, 0, r, fin + 4, rb.length); b.putInt(campo, fin + 4); return r;
    }
    /** Nombres con los que Addressables guarda el catalogo remoto (string.GetHashCode de Mono, 64 y 32 bits). */
    public static Set<String> nombresCatalogo(String ruta) {
        Set<String> r = new LinkedHashSet<>();
        for (String pre : new String[]{"", "file://"}) for (String ext : new String[]{".hash", ".bin"}) {
            String s = pre + ruta + ext; int a = 5381, b = 5381;
            for (int i = 0; i < s.length(); i += 2) { a = (a << 5) + a ^ s.charAt(i); if (i + 1 < s.length()) b = (b << 5) + b ^ s.charAt(i + 1); }
            r.add(String.valueOf(a + b * 1566083941)); a = b = (5381 << 16) + 5381; String q = s + "\0\0\0\0";
            for (int n = s.length(), k = 0; n > 0; n -= 4, k += 4) { a = (a << 5) + a + (a >> 27) ^ (q.charAt(k) | q.charAt(k + 1) << 16); if (n > 2) b = (b << 5) + b + (b >> 27) ^ (q.charAt(k + 2) | q.charAt(k + 3) << 16); }
            r.add(String.valueOf(a + b * 1566083941));
        }
        return r;
    }
}
