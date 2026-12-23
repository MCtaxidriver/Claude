package ch.blockcity.audio;

import ch.blockcity.audio.Klaenge.Klang;
import com.badlogic.gdx.utils.Array;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/** Hören kann der Test nicht, darum misst er jeden Klang. Mit BLOCKCITY_KLANG=Ordner legt er alles als WAV ab. */
class KlangTest {
    /** Schwerpunkt des Spektrums in Hertz über mehrere Fenster. */
    static double schwerpunkt(float[] o, int sr) {
        double[] s = spektrum(o, 1024);
        double a = 0, b = 0;
        for (int i = 1; i < s.length; i++) { a += s[i] * i * sr / 1024.0; b += s[i]; }
        return a / b;
    }
    static double[] spektrum(float[] o, int n) {
        double[] s = new double[n / 2];
        for (int start = 0, k = 0; start < Math.max(1, o.length - n) && k < 40; start += Math.max(n / 2, o.length / 40), k++) {
            double[] re = new double[n], im = new double[n];
            for (int i = 0; i < n && start + i < o.length; i++) re[i] = o[start + i] * (0.5 - 0.5 * Math.cos(2 * Math.PI * i / n));
            fft(re, im);
            for (int i = 0; i < n / 2; i++) s[i] += re[i] * re[i] + im[i] * im[i];
        }
        for (int i = 0; i < s.length; i++) s[i] = Math.sqrt(s[i]);
        return s;
    }
    static void fft(double[] re, double[] im) {
        int n = re.length;
        for (int i = 1, j = 0; i < n; i++) { int b = n >> 1; for (; (j & b) != 0; b >>= 1) j ^= b; j ^= b; if (i < j) { double t = re[i]; re[i] = re[j]; re[j] = t; t = im[i]; im[i] = im[j]; im[j] = t; } }
        for (int l = 2; l <= n; l <<= 1) for (int i = 0; i < n; i += l) for (int k = 0; k < l / 2; k++) {
            double w = -2 * Math.PI * k / l, c = Math.cos(w), s = Math.sin(w), x = re[i + k + l / 2] * c - im[i + k + l / 2] * s, y = re[i + k + l / 2] * s + im[i + k + l / 2] * c;
            re[i + k + l / 2] = re[i + k] - x; im[i + k + l / 2] = im[i + k] - y; re[i + k] += x; im[i + k] += y;
        }
    }
    /** Ähnlichkeit zweier Spektren, 1 heisst gleich. */
    static double gleich(double[] a, double[] b) { double x = 0, y = 0, z = 0; for (int i = 1; i < a.length; i++) { x += a[i] * b[i]; y += a[i] * a[i]; z += b[i] * b[i]; } return x / Math.sqrt(y * z); }

    @Test void alleKlaengeSindSauber() throws Exception {
        String ordner = System.getenv("BLOCKCITY_KLANG");
        if (ordner != null) Files.createDirectories(Path.of(ordner));
        List<String> fehler = new ArrayList<>();
        Map<String, float[]> da = new HashMap<>();
        long t0 = System.nanoTime(), bytes = 0, groesste = 0, rechnen = 0;
        int dateien = 0;
        Array<Klang> alle = Klaenge.neu();
        for (Klang k : alle) for (int v = 0; v < k.varianten; v++) {
            long t = System.nanoTime();
            float[] o = k.mach(v);
            rechnen += t = System.nanoTime() - t;
            String n = k.datei(v);
            da.put(n, o);
            dateien++; bytes += o.length * 2L; groesste = Math.max(groesste, o.length * 2L);
            pruefe(n, o, k.sr, k.schleife, fehler);
            if (o.length * 2 > 700_000) fehler.add(n + " zu gross");
            if (t > 400_000_000L) fehler.add(n + " rechnet " + t / 1000000 + " ms");
            if (ordner != null) Files.write(Path.of(ordner, n + ".wav"), Synth.wav(o, k.sr));
            if (v > 0 && java.util.Arrays.equals(o, da.get(k.datei(0)))) fehler.add(n + " gleicht der ersten Variante");
        }
        long musikBytes = 0, tm = System.nanoTime();
        for (int m = 0; m < Musik.NAMEN.length; m++) {
            float[] o = Musik.stueck(new Synth(Synth.SR, 5 + m), Musik.NAMEN[m]);
            musikBytes += o.length * 2L;
            pruefe(Musik.NAMEN[m], o, Synth.SR, true, fehler);
            if (ordner != null) Files.write(Path.of(ordner, Musik.NAMEN[m] + ".wav"), Synth.wav(o, Synth.SR));
        }
        System.out.printf("KLANG: %d Dateien, %d kB im Speicher, grösste %d kB, Rechenzeit %d ms, Musik %d kB in %d ms%n", dateien, bytes / 1024, groesste / 1024, rechnen / 1000000, musikBytes / 1024, (System.nanoTime() - tm) / 1000000);
        if (bytes > 12_000_000) fehler.add("zusammen " + bytes + " Bytes");
        if (rechnen > 8_000_000_000L) fehler.add("Rechenzeit " + rechnen / 1000000 + " ms");

        // Klassen müssen sich im Spektrum unterscheiden
        paare(da, "motor_%s_last0", Klaenge.MOTOR, 0.93, fehler);
        paare(da, "%s0", new String[]{"pistole", "mp", "schrot", "gewehr", "scharf", "minigun", "revolver", "fern_klein", "fern_gross"}, 0.995, fehler);
        paare(da, "schritt_%s0", Klaenge.BODEN, 0.97, fehler);
        paare(da, "treffer_%s0", new String[]{"mensch", "blech", "glas", "beton", "holz", "erde", "wasser", "quer"}, 0.95, fehler);
        paare(da, "hupe_%s0", new String[]{"klein", "limo", "sport", "laster", "toeff", "roller", "boot"}, 0.93, fehler);
        paare(da, "gegend_%s0", new String[]{"stadt", "wald", "meer", "wind", "grillen", "feld", "regen", "raum"}, 0.985, fehler);
        // Reihenfolgen, die man hören soll
        String[] reihe = {"laster", "limo", "sport", "toeff"};
        for (int i = 1; i < 4; i++) if (sp(da, "motor_" + reihe[i - 1] + "_last0") >= sp(da, "motor_" + reihe[i] + "_last0")) fehler.add("Motoren falsch gereiht: " + reihe[i - 1] + " " + sp(da, "motor_" + reihe[i - 1] + "_last0") + ", " + reihe[i] + " " + sp(da, "motor_" + reihe[i] + "_last0"));
        for (String m : Klaenge.MOTOR) if (sp(da, "motor_" + m + "_schub0") >= sp(da, "motor_" + m + "_last0")) fehler.add(m + ": Schub klingt nicht dumpfer als Last");
        if (sp(da, "fern_klein0") > sp(da, "pistole0") * 0.6) fehler.add("ferner Schuss nicht dumpf");
        if (sp(da, "explosion_fern0") > sp(da, "explosion0") * 0.75) fehler.add("ferne Explosion nicht dumpf");
        if (sp(da, "stimme_tief_schmerz0") > sp(da, "stimme_hoch_schmerz0")) fehler.add("Stimmen falsch gereiht");
        assertTrue(fehler.isEmpty(), fehler.size() + " Fehler:\n" + String.join("\n", fehler));
    }
    private static double sp(Map<String, float[]> da, String n) { return schwerpunkt(da.get(n), Synth.SR); }

    private static void paare(Map<String, float[]> da, String muster, String[] arten, double grenze, List<String> fehler) {
        for (int i = 0; i < arten.length; i++) for (int j = 0; j < i; j++) {
            String a = String.format(muster, arten[i]), b = String.format(muster, arten[j]);
            double g = gleich(spektrum(da.get(a), 1024), spektrum(da.get(b), 1024));
            if (g > grenze) fehler.add(a + " und " + b + " ähneln sich zu sehr: " + g);
        }
    }

    private static void pruefe(String n, float[] o, int sr, boolean schleife, List<String> fehler) {
        double summe = 0, quadrat = 0; float spitze = 0;
        for (float v : o) { if (!Float.isFinite(v)) { fehler.add(n + " nicht endlich"); return; } summe += v; quadrat += v * v; spitze = Math.max(spitze, Math.abs(v)); }
        double eff = Math.sqrt(quadrat / o.length);
        if (spitze >= 1) fehler.add(n + " übersteuert " + spitze);
        if (spitze < 0.12 || eff < 0.012) fehler.add(n + " fast stumm " + spitze + "/" + eff);
        if (Math.abs(summe / o.length) > 0.002) fehler.add(n + " Gleichanteil " + summe / o.length);
        if (!schleife) {
            if (Math.abs(o[0]) > 0.02 || Math.abs(o[o.length - 1]) > 0.02) fehler.add(n + " klickt am Rand " + o[0] + " " + o[o.length - 1]);
            return;
        }
        // Naht: Der Sprung über die Grenze darf nicht grösser sein als die grössten Schritte im Inneren
        float[] d = new float[o.length - 1];
        for (int i = 0; i < d.length; i++) d[i] = Math.abs(o[i + 1] - o[i]);
        java.util.Arrays.sort(d);
        float sprung = Math.abs(o[0] - o[o.length - 1]), normal = d[(int) (d.length * 0.999)];
        if (sprung > normal * 1.2f + 0.002f) fehler.add(n + " Naht springt " + sprung + " statt höchstens " + normal);
        // Lautstärke vor und nach der Naht im üblichen Rahmen
        int f = sr / 10;
        double min = 9, max = 0;
        for (int i = 0; i + f <= o.length; i += f / 2) { double e = eff(o, i, f); min = Math.min(min, e); max = Math.max(max, e); }
        double naht = eff(o, o.length - f / 2, f);
        if (naht < min * 0.75 || naht > max * 1.25) fehler.add(n + " Pegel an der Naht " + naht + " ausserhalb " + min + ".." + max);
    }
    private static double eff(float[] o, int a, int n) { double s = 0; for (int i = 0; i < n; i++) { float v = o[(a + i) % o.length]; s += v * v; } return Math.sqrt(s / n); }

    /** Jeder Name, der irgendwo im Spiel gerufen wird, muss im Verzeichnis stehen. */
    @Test void alleGerufenenNamenGibtEs() throws Exception {
        var da = Klaenge.verzeichnis(Klaenge.neu());
        for (var e : da) assertNotNull(e.value, e.key);
        Path p = Path.of("src/main/java");
        if (!Files.exists(p)) p = Path.of("core/src/main/java");
        Pattern ruf = Pattern.compile("(?:AudioSystem\\.play(?:At)?\\(|\\bton\\(|\\bklang\\(|spaeter\\()([^;]*)"), name = Pattern.compile("\"([a-z_0-9]+)\"");
        List<String> fehlt = new ArrayList<>();
        int n = 0;
        try (var s = Files.walk(p)) {
            for (Path q : s.filter(x -> x.toString().endsWith(".java")).toList()) {
                Matcher m = ruf.matcher(Files.readString(q));
                while (m.find()) {
                    Matcher w = name.matcher(m.group(1).split("\\btoast|\\baddMoney")[0].replaceAll("equals\\(\"[a-z_]+\"\\)", ""));
                    while (w.find()) { n++; if (!w.group(1).endsWith("_") && !w.group(1).startsWith("_") && !da.containsKey(w.group(1)) && !w.group(1).equals("aufprall")) fehlt.add(q.getFileName() + ": " + w.group(1)); }
                }
            }
        }
        assertTrue(fehlt.isEmpty(), fehlt.toString());
        assertTrue(n > 80, "nur " + n + " Rufe gefunden");
    }
}
