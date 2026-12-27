package local.grisaia.es.nucleo;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;
import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/** Claves de cifrado, encontradas en el juego que cada uno tiene instalado. Aqui no hay ninguna escrita. */
public final class Claves {
    private byte[] clave, iv, tClave, tIv;

    /** Tablas de tamanos variados: las mas pequenas casi no tienen contenido y no distinguen una clave buena de una parecida. */
    public static List<byte[]> muestras(File carpeta) throws IOException {
        File[] f = carpeta.listFiles(x -> x.length() >= 64 && x.length() % 16 == 0 && x.length() < 400000); if (f == null || f.length < 20) throw new IOException("faltan datos del juego");
        Arrays.sort(f, Comparator.comparingLong(File::length).thenComparing(File::getName)); List<byte[]> r = new ArrayList<>(); int n = Math.min(60, f.length); for (int i = n - 1; i >= 0; i--) r.add(Nucleo.lee(f[(int) ((long) i * (f.length - 1) / (n - 1))])); return r;
    }
    /** muestra: principio de un paquete cifrado (16 bytes). tablas: unas cuantas tablas cifradas. */
    public static Claves busca(File apk, byte[] muestra, List<byte[]> tablas) throws Exception {
        byte[] m; try (ZipFile z = new ZipFile(apk)) { ZipEntry e = z.getEntry("assets/bin/Data/Managed/Metadata/global-metadata.dat"); if (e == null) throw new IOException("juego no reconocido"); try (InputStream i = z.getInputStream(e)) { m = Nucleo.todo(i, (int) e.getSize()); } }
        Claves c = new Claves(); int n = m.length; int[] seg = new int[n + 1];       // seg[i] = letras y cifras seguidas desde i
        for (int i = n - 1; i >= 0; i--) { int b = m[i]; seg[i] = b >= '0' && b <= '9' || b >= 'A' && b <= 'Z' || b >= 'a' && b <= 'z' ? seg[i + 1] + 1 : 0; }
        byte[] mark = "UnityFS".getBytes(StandardCharsets.US_ASCII), suf = ":iv".getBytes(StandardCharsets.US_ASCII);
        for (int i = 0; i < n && c.clave == null; i++) if (seg[i] >= 43) {
            byte[] f = Arrays.copyOfRange(m, i, i + 43), k = Nucleo.resumen("SHA-256", f), v = Arrays.copyOf(Nucleo.resumen("SHA-256", f, suf), 16); Cipher x = Cipher.getInstance("AES/ECB/NoPadding"); x.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(k, "AES")); byte[] s = x.doFinal(v); boolean ok = true;
            for (int j = 0; j < 7 && ok; j++) ok = (byte) (s[j] ^ muestra[j]) == mark[j];
            if (ok) { c.clave = k; c.iv = v; }
        }
        if (c.clave == null) throw new IOException("clave de paquetes no encontrada");
        // tablas: con la clave buena, el relleno del ultimo bloque es valido en todas; luego el IV que deje la tabla legible
        for (int i = 0; i < n && c.tIv == null; i++) if (seg[i] >= 32) {
            byte[] k = Arrays.copyOfRange(m, i, i + 32); Cipher x = Cipher.getInstance("AES/ECB/NoPadding"); x.init(Cipher.DECRYPT_MODE, new SecretKeySpec(k, "AES")); boolean ok = !tablas.isEmpty();
            for (byte[] t : tablas) { byte[] u = x.doFinal(t, t.length - 16, 16); int p = (u[15] ^ t[t.length - 17]) & 255; ok = p >= 1 && p <= 16; for (int j = 1; ok && j <= p; j++) ok = ((u[16 - j] ^ t[t.length - 16 - j]) & 255) == p; if (!ok) break; }
            if (!ok) continue;
            byte[] u = x.doFinal(tablas.get(0), 0, 16);
            for (int j = 0; j < n; j++) if (seg[j] >= 16) {
                int b0 = (u[0] ^ m[j]) & 255; if (b0 != 0xdc && b0 != 0xdd && (b0 & 0xf0) != 0x90) continue;      // una tabla empieza por una lista
                c.tClave = k; c.tIv = Arrays.copyOfRange(m, j, j + 16); int malas = 0;       // alguna suelta puede tener otro formato
                for (byte[] t : tablas) if (!Tablas.valida(c.tabla(t, false)) && ++malas > tablas.size() / 20) break;
                if (malas <= tablas.size() / 20) return c;
                c.tIv = null;
            }
        }
        throw new IOException("clave de tablas no encontrada");
    }
    /** Cifra o descifra un paquete: es la misma operacion. */
    public byte[] paquete(byte[] d) throws Exception { Cipher x = Cipher.getInstance("AES/CTR/NoPadding"); x.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(clave, "AES"), new IvParameterSpec(iv)); return x.doFinal(d); }
    public byte[] tabla(byte[] d, boolean cifra) throws Exception { Cipher x = Cipher.getInstance("AES/CBC/PKCS5Padding"); x.init(cifra ? Cipher.ENCRYPT_MODE : Cipher.DECRYPT_MODE, new SecretKeySpec(tClave, "AES"), new IvParameterSpec(tIv)); return x.doFinal(d); }
}
