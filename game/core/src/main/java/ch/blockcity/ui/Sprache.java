package ch.blockcity.ui;

import com.badlogic.gdx.Gdx;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;

/**
 * Übersetzt Texte erst beim Zeichnen. Im Code, im Spielstand und im Netz bleibt alles Deutsch, darum kann jeder Spieler seine
 * eigene Sprache haben. Das Wörterbuch liegt in assets/sprache/en.txt: links Deutsch, rechts Englisch, {} steht für etwas Wechselndes.
 */
public final class Sprache {
    private Sprache() {}

    public static final int DEUTSCH = 0, ENGLISCH = 1;
    /** Steht vor Zeilen, die schon übersetzt und umgebrochen sind. */
    private static final char FERTIG = '\u200B';
    private static final char ZAHL = '#', Z0 = '\uE000', W0 = '\uE800';

    private static int sprache = DEUTSCH;
    /** Zählt bei jedem Wechsel hoch, damit gemerkte Zeilen neu umgebrochen werden. */
    public static int stand;
    private static HashMap<String, String> genau;
    private static List<Muster> muster;
    private static final HashMap<String, String> roh = new HashMap<>(), gemerkt = new HashMap<>();
    /** Nur zum Testen: hier landen Texte, für die es keine Übersetzung gibt. */
    public static java.util.function.BiConsumer<String, String> pruefer;

    private static final class Muster { String[] fest; int[] ersteZahl; String ziel, stark; int gewicht; }

    public static boolean englisch() { return sprache == ENGLISCH; }
    public static int sprache() { return sprache; }

    /** Deutsch auf deutschen Geräten, sonst Englisch. */
    /** Im Browser kennt Java die Sprache nicht, darum sagt sie mir die Startseite. */
    public static String geraet;
    public static int vomGeraet() { try { String l = geraet != null ? geraet : Locale.getDefault().getLanguage(); return l.equals("de") || l.equals("gsw") ? DEUTSCH : ENGLISCH; } catch (Throwable t) { return DEUTSCH; } }

    public static synchronized void setze(int neu) {
        if (neu == ENGLISCH && genau == null) try { lade(Gdx.files.internal("sprache/en.txt").readString("UTF-8")); } catch (Throwable t) { if (Gdx.app != null) Gdx.app.error("Sprache", "en.txt", t); neu = DEUTSCH; }
        if (neu != sprache) { sprache = neu; stand++; }
        roh.clear();
    }

    static synchronized void lade(String datei) {
        genau = new HashMap<>(16384); muster = new ArrayList<>(); gemerkt.clear(); roh.clear();
        for (String z : datei.split("\n")) {
            int t = z.indexOf('\t'); if (t <= 0) continue;
            String de = z.substring(0, t).replace("\\n", "\n"), en = z.substring(t + 1).replace("\r", "").replace("\\n", "\n"); eintrag(de, en);
            // Steht der gleiche Text zeilenweise irgendwo, soll auch die einzelne Zeile bekannt sein
            if (de.indexOf('\n') >= 0) { String[] a = de.split("\n"), b = en.split("\n"); if (a.length == b.length) for (int i = 0; i < a.length; i++) if (mitBuchstaben(a[i]) && !genau.containsKey(norm(a[i], null))) eintrag(a[i].trim(), b[i].trim()); }
        }
        muster.sort((a, b) -> b.gewicht - a.gewicht);
    }

    private static boolean mitBuchstaben(String s) { int n = 0; for (int i = 0; i < s.length(); i++) if (Character.isLetter(s.charAt(i)) && ++n > 1) return true; return false; }

    private static void eintrag(String de, String en) {
        ArrayList<String> zd = new ArrayList<>(), ze = new ArrayList<>(); String k = norm(de, zd), e = norm(en, ze, false); StringBuilder b = new StringBuilder(); int n = 0, w = 0; boolean[] weg = new boolean[zd.size()];
        for (int i = 0; i < e.length(); i++) {
            char c = e.charAt(i);
            if (c == ZAHL && n < ze.size() && istZahl(ze.get(n))) { String z = ze.get(n++); int j = -1; for (int q = 0; q < weg.length; q++) if (!weg[q] && zd.get(q).equals(z)) { j = q; break; } if (j >= 0) { weg[j] = true; b.append((char) (Z0 + j)); } else b.append(z); }
            else if (c == ZAHL) { n++; b.append(c); }
            else if (c == '{' && i + 1 < e.length() && e.charAt(i + 1) == '}') { b.append((char) (W0 + w++)); i++; }
            else b.append(c);
        }
        if (k.indexOf("{}") < 0) { genau.putIfAbsent(k, b.toString()); return; }
        Muster m = new Muster(); m.fest = k.split("\\{\\}", -1); m.ersteZahl = new int[m.fest.length]; m.stark = ""; int zahlen = 0;
        for (int i = 0; i < m.fest.length; i++) { String f = m.fest[i]; m.ersteZahl[i] = zahlen; for (int q = 0; q < f.length(); q++) { char c = f.charAt(q); if (c == ZAHL) zahlen++; if (Character.isLetter(c)) m.gewicht += 3; else if (c != ' ') m.gewicht++; } if (f.length() > m.stark.length()) m.stark = f; }
        m.ziel = b.toString(); if (m.gewicht >= 3) muster.add(m);
    }

    private static boolean istZahl(String s) { return !s.isEmpty() && Character.isDigit(s.charAt(0)); }
    private static String norm(String s, List<String> zahlen) { return norm(s, zahlen, true); }
    /** Gross geschrieben und mit # an Stelle jeder Zahl. Die Zahlen kommen der Reihe nach in die Liste, ein echtes # auch. */
    private static String norm(String s, List<String> zahlen, boolean gross) {
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0, n = s.length(); i < n; i++) {
            char c = s.charAt(i);
            if (c >= '0' && c <= '9') {
                int j = i + 1;
                while (j < n) { char d = s.charAt(j); if (d >= '0' && d <= '9') j++; else if ((d == '\'' || d == '.' || d == ',' || d == ':') && j + 1 < n && s.charAt(j + 1) >= '0' && s.charAt(j + 1) <= '9') j += 2; else break; }
                if (zahlen != null) zahlen.add(s.substring(i, j)); b.append(ZAHL); i = j - 1;
            } else if (c == ZAHL) { if (zahlen != null) zahlen.add("#"); b.append(c); }
            else if (!gross) b.append(c);
            else if (c == 'ß') b.append("SS");
            else b.append(Character.toUpperCase(c));
        }
        return b.toString();
    }

    /** Der Text in der gewählten Sprache. Unbekanntes bleibt, wie es ist. */
    public static String t(String s) {
        if (sprache == DEUTSCH || s == null || s.isEmpty()) return s;
        if (s.indexOf(FERTIG) >= 0) return s.replace(String.valueOf(FERTIG), "");
        synchronized (Sprache.class) {
            String r = roh.get(s); if (r != null) return r;
            r = mitBuchstaben(s) ? uebersetze(s) : s; if (roh.size() > 3000) roh.clear(); roh.put(s, r); return r;
        }
    }

    /** Schilder in der Welt haben festen Platz, darum nur, wenn das englische Wort nicht länger ist. */
    public static String schild(String s) { String e = t(s); return e == null || e.length() > s.length() + 1 ? s : e; }
    /** Umgebrochene Zeilen sind schon übersetzt und werden beim Zeichnen nicht noch einmal nachgeschlagen. */
    public static String[] fertig(String[] z) { if (sprache != DEUTSCH) for (int i = 0; i < z.length; i++) z[i] = fertig(z[i]); return z; }
    public static String fertig(String z) { return sprache == DEUTSCH || z.isEmpty() || z.charAt(0) == FERTIG ? z : FERTIG + z; }

    private static String uebersetze(String s) {
        ArrayList<String> zahlen = new ArrayList<>(); String n = norm(s, zahlen), r = gemerkt.get(n);
        if (r == null) { r = suche(n, 0); if (r == null) r = ""; if (gemerkt.size() > 6000) gemerkt.clear(); gemerkt.put(n, r); if (pruefer != null) pruefer.accept(s, r.isEmpty() ? null : fuelle(r, zahlen)); }
        return r.isEmpty() ? s : fuelle(r, zahlen);
    }
    private static String fuelle(String r, List<String> zahlen) { StringBuilder b = new StringBuilder(r.length() + 8); for (int i = 0; i < r.length(); i++) { char c = r.charAt(i); if (c >= Z0 && c < W0) { int k = c - Z0; if (k < zahlen.size()) b.append(zahlen.get(k)); } else b.append(c); } return b.toString(); }

    /** Sucht eine Übersetzung für den genormten Text. null heisst unbekannt. Zahlen stehen im Ergebnis als Platzhalter mit ihrer Nummer. */
    private static String suche(String n, int tief) {
        int a = 0, e = n.length(); while (a < e && n.charAt(a) <= ' ') a++; while (e > a && n.charAt(e - 1) <= ' ') e--;
        if (a == e) return null; if (a > 0 || e < n.length()) { String r = suche(n.substring(a, e), tief); return r == null ? null : n.substring(0, a) + r + n.substring(e); }
        String r = genau.get(n); if (r != null) return r; if (tief > 6) return null;
        for (Muster m : muster) { if (m.stark.length() > n.length() || n.indexOf(m.stark) < 0) continue; r = passt(m, n, tief); if (r != null) return r; }
        // Zusammengesetztes: Zeilen, Spalten, "Titel: Inhalt", ganze Sätze
        for (String t : TRENNER) { int p = n.indexOf(t); if (p <= 0 || p + t.length() >= n.length()) continue; if (t.charAt(0) != ' ' && !mitBuchstaben(n.substring(0, p))) continue; String x = n.substring(0, p + (t.charAt(0) == '.' || t.charAt(0) == '!' || t.charAt(0) == '?' ? 1 : 0)), y = n.substring(p + t.length()), u = suche(x, tief + 1), v = suche(y, tief + 1); if (u == null && v == null) continue; return (u == null ? nummern(x, 0) : u) + n.substring(x.length(), p + t.length()) + versetzt(v == null ? nummern(y, 0) : v, zahlen(x)); }
        // Aufzählungsstriche, Nummern und Pfeile vorn und hinten
        int v = 0, h = n.length(); while (v < h && !Character.isLetter(n.charAt(v)) && n.charAt(v) != '"') v++; while (h > v && !Character.isLetter(n.charAt(h - 1)) && ".!?\"%".indexOf(n.charAt(h - 1)) < 0) h--;
        if (v < h && (v > 0 || h < n.length())) { r = suche(n.substring(v, h), tief + 1); if (r != null) { String x = n.substring(0, v), y = n.substring(h); int k = zahlen(x); return nummern(x, 0) + versetzt(r, k) + nummern(y, k + zahlen(n.substring(v, h))); } }
        return null;
    }
    private static final String[] TRENNER = {"\n", "   ", "  ", ". ", "! ", "? ", ": ", " (", ", "};

    private static int zahlen(String s) { int k = 0; for (int i = 0; i < s.length(); i++) if (s.charAt(i) == ZAHL) k++; return k; }
    private static String nummern(String s, int ab) { StringBuilder b = new StringBuilder(s.length()); for (int i = 0; i < s.length(); i++) { char c = s.charAt(i); b.append(c == ZAHL ? (char) (Z0 + ab++) : c); } return b.toString(); }
    private static String versetzt(String s, int um) { if (um == 0) return s; StringBuilder b = new StringBuilder(s.length()); for (int i = 0; i < s.length(); i++) { char c = s.charAt(i); b.append(c >= Z0 && c < W0 ? (char) (c + um) : c); } return b.toString(); }

    private static String passt(Muster m, String n, int tief) {
        String[] f = m.fest; int k = f.length; if (!n.startsWith(f[0]) || !n.endsWith(f[k - 1])) return null;
        int[] von = new int[k], bis = new int[k]; int p = f[0].length(), ende = n.length() - f[k - 1].length(); if (p > ende) return null;
        for (int i = 1; i < k; i++) { int q = i == k - 1 ? ende : f[i].isEmpty() ? p : n.indexOf(f[i], p); if (q < p || q > ende) return null; von[i] = p; bis[i] = q; p = q + f[i].length(); if (n.substring(von[i], q).contains("  ")) return null; } // Spalten werden einzeln übersetzt
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < m.ziel.length(); i++) {
            char c = m.ziel.charAt(i);
            if (c >= W0 && c < W0 + k) { int w = c - W0 + 1; if (w >= k) continue; String x = n.substring(von[w], bis[w]), y = suche(x, tief + 1); b.append(y == null ? nummern(x, zahlen(n.substring(0, von[w]))) : versetzt(y, zahlen(n.substring(0, von[w])))); }
            else if (c >= Z0 && c < W0) { int z = c - Z0, stueck = 0; while (stueck + 1 < k && m.ersteZahl[stueck + 1] <= z) stueck++; int start = stueck == 0 ? 0 : bis[stueck]; b.append((char) (Z0 + zahlen(n.substring(0, start)) + z - m.ersteZahl[stueck])); }
            else b.append(c);
        }
        return b.toString();
    }
}
