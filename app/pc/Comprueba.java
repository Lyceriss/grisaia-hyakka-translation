import java.io.File; import java.nio.file.*; import java.util.*; import local.grisaia.es.nucleo.*;
public class Comprueba { public static void main(String[] v) throws Exception {
    Path s = Path.of(v[0]); File[] ft = new File(v[2]).listFiles(); List<byte[]> tm = Claves.muestras(new File(v[2]));
    Claves k = Claves.busca(new File(v[1]), Files.readAllBytes(s.resolve("muestra")), tm); Tablas t = new Tablas(Files.readAllBytes(s.resolve("dic.bin"))); Files.createDirectories(s.resolve("t")); int n = 0, id = 0, rev = 0;
    for (File f : ft) { byte[] c = Files.readAllBytes(f.toPath()), j = k.tabla(c, false); byte[] r = t.traduce(j); if (r == null) continue; n++; Files.write(s.resolve("t").resolve(f.getName()), k.tabla(r, true)); if (t.traduce(r) == null) id++; if (Arrays.equals(Tablas.original(r, j, r), j)) rev++; }
    System.out.println("tablas " + n + ", segunda pasada sin cambios " + id + ", vuelta exacta al japones " + rev);
    byte[] c = Files.readAllBytes(Path.of(v[3])); for (int i = 4; i < v.length; i++) c = Nucleo.redirige(c, v[i], "{UnityEngine.Application.persistentDataPath}/aal/" + v[i]); Files.write(s.resolve("cat.bin"), c); System.out.println(String.join(" ", Nucleo.nombresCatalogo("/storage/emulated/0/Android/data/jp.clyre.pjgs/files/aa_encrypted_catalog_cache/catalog_pjgs")));
    for (String l : Files.readAllLines(s.resolve("lista.tsv"))) { String[] f = l.split("\t", -1); if (!f[0].equals("W")) continue; Files.createDirectories(s.resolve("w")); String b = Nucleo.md5(f[1].getBytes()); Nucleo.Imagen o = Nucleo.png(Files.readAllBytes(Path.of(f[2]))); Files.write(s.resolve("w").resolve(b + ".o"), o.px); Files.write(s.resolve("w").resolve(b + ".png"), Nucleo.png(Nucleo.png(Files.readAllBytes(Path.of(f[3]))))); }
} }
