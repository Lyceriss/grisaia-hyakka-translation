package local.grisaia.es.nucleo;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Tablas de datos (MessagePack). La traduccion es un diccionario {huella del texto japones: texto traducido}, sin textos originales. */
public final class Tablas {
    final Map<Long, byte[]> dic = new HashMap<>(); int cambios;
    static long huella(byte[] b, int o, int n) { return ByteBuffer.wrap(Nucleo.resumen("SHA-256", Arrays.copyOfRange(b, o, o + n))).getLong(); }
    public Tablas(byte[] d) { ByteBuffer b = ByteBuffer.wrap(d); while (b.hasRemaining()) { long h = b.getLong(); byte[] t = new byte[b.getInt()]; b.get(t); dic.put(h, t); } }

    /** Fin del valor que empieza en p; si o no es null, lo copia traduciendo las cadenas (nunca las claves de un mapa). */
    private int valor(byte[] d, int p, ByteArrayOutputStream o, boolean clave) throws IOException {
        int a = p, t = d[p++] & 255; long n; int fijo = 0;
        if (t < 0x80 || t >= 0xe0 || t == 0xc0 || t == 0xc2 || t == 0xc3) { }
        else if (t < 0x90 || t == 0xde || t == 0xdf) { n = t < 0x90 ? t & 15 : num(d, p, t == 0xde ? 2 : 4); p += t < 0x90 ? 0 : t == 0xde ? 2 : 4; if (o != null) o.write(d, a, p - a); for (long i = 0; i < n; i++) { p = valor(d, p, o, true); p = valor(d, p, o, false); } return p; }
        else if (t < 0xa0 || t == 0xdc || t == 0xdd) { n = t < 0xa0 ? t & 15 : num(d, p, t == 0xdc ? 2 : 4); p += t < 0xa0 ? 0 : t == 0xdc ? 2 : 4; if (o != null) o.write(d, a, p - a); for (long i = 0; i < n; i++) p = valor(d, p, o, false); return p; }
        else if (t < 0xc0 || t >= 0xd9 && t <= 0xdb) {
            int w = t < 0xc0 ? 0 : 1 << t - 0xd9, l = (int) (w == 0 ? t & 31 : num(d, p, w)); p += w; if (l < 0 || l > d.length - p) throw new EOFException();
            byte[] r = o == null || clave ? null : texto(d, p, l);
            if (r != null) { cambios++; cadena(o, r); return p + l; }
            fijo = l;
        } else if (t >= 0xc4 && t <= 0xc6) { int w = 1 << t - 0xc4; fijo = (int) num(d, p, w); p += w; }
        else if (t >= 0xc7 && t <= 0xc9) { int w = 1 << t - 0xc7; fijo = (int) num(d, p, w) + 1; p += w; }
        else if (t == 0xca) fijo = 4; else if (t == 0xcb) fijo = 8; else if (t <= 0xcf) fijo = 1 << t - 0xcc; else if (t <= 0xd3) fijo = 1 << t - 0xd0; else if (t <= 0xd8) fijo = 1 + (1 << t - 0xd4); else throw new IOException("tabla ilegible");
        p += fijo; if (fijo < 0 || p > d.length) throw new EOFException();
        if (o != null) o.write(d, a, p - a);
        return p;
    }
    private static long num(byte[] d, int p, int n) throws IOException { if (p + n > d.length) throw new EOFException(); long r = 0; for (int i = 0; i < n; i++) r = r << 8 | d[p + i] & 255; return r; }
    private static void cadena(ByteArrayOutputStream o, byte[] r) {
        int l = r.length; if (l < 32) o.write(0xa0 | l); else if (l < 256) { o.write(0xd9); o.write(l); } else if (l < 65536) { o.write(0xda); o.write(l >> 8); o.write(l); } else { o.write(0xdb); o.write(l >> 24); o.write(l >> 16); o.write(l >> 8); o.write(l); }
        o.write(r, 0, l);
    }
    /** Traduccion de una cadena, o null si se queda igual. Las que llevan JSON dentro se traducen por piezas. */
    private byte[] texto(byte[] d, int p, int l) {
        boolean alto = false; for (int i = p; i < p + l && !alto; i++) alto = d[i] < 0;
        int a = p, z = p + l - 1; while (a < z && d[a] <= 32 && d[a] >= 0) a++; while (z > a && d[z] <= 32 && d[z] >= 0) z--;
        boolean json = l > 1 && (d[a] == '[' && d[z] == ']' || d[a] == '{' && d[z] == '}');
        if (json) { byte[] r = json(new String(d, p, l, StandardCharsets.UTF_8)); if (r != null) return r; }
        return alto ? dic.get(huella(d, p, l)) : null;
    }
    private byte[] json(String s) {
        StringBuilder o = new StringBuilder(); boolean algo = false; int i = 0, n = s.length();
        while (i < n) {
            char c = s.charAt(i); if (c != '"') { o.append(c); i++; continue; }
            int a = i++; StringBuilder v = new StringBuilder();
            while (i < n && (c = s.charAt(i)) != '"') {
                if (c == '\\' && i + 1 < n) { char e = s.charAt(++i); if (e == 'u') { if (i + 4 >= n) return null; try { v.append((char) Integer.parseInt(s.substring(i + 1, i + 5), 16)); } catch (NumberFormatException x) { return null; } i += 4; } else v.append(e == 'n' ? '\n' : e == 't' ? '\t' : e == 'r' ? '\r' : e == 'b' ? '\b' : e == 'f' ? '\f' : e); }
                else v.append(c);
                i++;
            }
            if (i++ >= n) return null;
            int k = i; while (k < n && s.charAt(k) <= ' ') k++;
            byte[] u = v.toString().getBytes(StandardCharsets.UTF_8), r = k < n && s.charAt(k) == ':' ? null : texto(u, 0, u.length);
            if (r == null) { o.append(s, a, i); continue; }
            algo = true; o.append('"');
            for (char x : new String(r, StandardCharsets.UTF_8).toCharArray()) { if (x == '"' || x == '\\') o.append('\\').append(x); else if (x == '\n') o.append("\\n"); else if (x == '\r') o.append("\\r"); else if (x == '\t') o.append("\\t"); else if (x < 32) o.append(String.format("\\u%04x", (int) x)); else o.append(x); }
            o.append('"');
        }
        return algo ? o.toString().getBytes(StandardCharsets.UTF_8) : null;
    }
    public static boolean valida(byte[] d) { try { return new Tablas(new byte[0]).valor(d, 0, null, false) == d.length; } catch (IOException | RuntimeException e) { return false; } }
    /** Tabla traducida, o null si no hay nada que traducir en ella o tiene otro formato. */
    public byte[] traduce(byte[] d) throws IOException { cambios = 0; ByteArrayOutputStream o = new ByteArrayOutputStream(d.length + d.length / 4); if (!valida(d)) return null; valor(d, 0, o, false); return cambios == 0 ? null : o.toByteArray(); }

    /** Trozos de una tabla [[fila, fila...], ...]: [0] cabecera, [1..] filas, [ultimo] resto. null si tiene otra forma. */
    private static List<byte[]> filas(byte[] d) throws IOException {
        Tablas t = new Tablas(new byte[0]); if ((d[0] & 0xf0) != 0x90 || d.length < 2) return null; int c = d[1] & 255, w = c == 0xdc ? 2 : c == 0xdd ? 4 : 0; if (w == 0 && (c & 0xf0) != 0x90) return null;
        long n = w == 0 ? c & 15 : num(d, 2, w); int p = 2 + w; List<byte[]> r = new ArrayList<>(); r.add(Arrays.copyOf(d, p)); for (long i = 0; i < n; i++) { int f = t.valor(d, p, null, false); r.add(Arrays.copyOfRange(d, p, f)); p = f; } r.add(Arrays.copyOfRange(d, p, d.length)); return r;
    }
    /** El juego actualiza las tablas fila a fila: devuelve la tabla del movil con nuestras filas otra vez en japones, usando la copia guardada. */
    public static byte[] original(byte[] movil, byte[] copiaJa, byte[] copiaEs) throws IOException {
        List<byte[]> m = filas(movil), j = filas(copiaJa), e = filas(copiaEs); if (m == null || j == null || e == null || j.size() != e.size()) return movil;
        Map<ByteBuffer, byte[]> v = new HashMap<>(); for (int i = 1; i < j.size() - 1; i++) v.put(ByteBuffer.wrap(e.get(i)), j.get(i));
        ByteArrayOutputStream o = new ByteArrayOutputStream(movil.length); for (int i = 0; i < m.size(); i++) { byte[] f = m.get(i), x = i == 0 || i == m.size() - 1 ? null : v.get(ByteBuffer.wrap(f)); o.write(x == null ? f : x); } return o.toByteArray();
    }
}
