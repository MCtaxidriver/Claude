package ch.blockcity.activities.spiele;

import ch.blockcity.netz.Netz;
import ch.blockcity.netz.Truppe;

/** VIERERREIHE: Ich gegen den Computer. Wer zuerst vier Münzen in einer Linie hat, gewinnt die Runde. */
final class Viererreihe extends Spiel {
    static final int B = 7, H = 6, ICH = 1, ER = 2;
    final byte[] feld = new byte[B * H];
    int level, zeiger = -1, faelltSpalte = -1, faelltZeile, faelltWer, zuege;
    /** Höhe der fallenden Münze in Zellen über ihrem Ziel. */
    float hoehe, tempo, denkt, ende;
    final int[] linie = new int[4];
    int sieger;
    private boolean ichBeginne = true;
    private int finger = -1;
    float c, ox, oy;

    @Override String id() { return "vierer"; }
    @Override public String titel() { return "VIERERREIHE"; }
    @Override String[] anleitung() { return new String[]{"TIPPE AUF EINE SPALTE, DANN FÄLLT DEINE MÜNZE HINEIN.", "VIER IN EINER LINIE GEWINNEN DIE RUNDE.", "NACH JEDEM SIEG DENKT DER COMPUTER EINEN ZUG WEITER."}; }

    @Override void masse(float b) { super.masse(b); c = Math.min(14, (b - 4) / B); ox = (b - B * c) / 2; oy = (100 - (H + 1) * c) / 2; }
    @Override void neu() { punkte = 0; aus = false; level = 1; netz = Truppe.gegen("vierer"); ichBeginne = !netz || Netz.inst.truppe.ichBeginne; runde(); }
    /** Statt dem Computer spielt ein Mitspieler. */
    boolean netz;
    String gegner() { return netz ? Netz.inst.truppe.gegnerName() : "DEN COMPUTER"; }

    private void runde() {
        java.util.Arrays.fill(feld, (byte) 0);
        zeiger = faelltSpalte = -1; zuege = 0; sieger = 0; ende = 0;
        denkt = ichBeginne ? 0 : 0.7f;
    }

    int oben(int s) { for (int y = 0; y < H; y++) if (feld[y * B + s] == 0) return y; return -1; }
    boolean ichDran() { return !aus && ende <= 0 && denkt <= 0 && faelltSpalte < 0; }

    boolean wirf(int s, int wer) {
        int y = s < 0 || s >= B ? -1 : oben(s);
        if (y < 0 || faelltSpalte >= 0 || ende > 0) return false;
        faelltSpalte = s; faelltZeile = y; faelltWer = wer; hoehe = H - y; tempo = 0;
        return true;
    }

    @Override int stufe() { return level; }
    @Override void schritt(float dt) {
        if (netz && !Truppe.gegen("vierer")) netz = false; // er ist gegangen, der Computer übernimmt
        if (ende > 0) {
            ende -= dt;
            if (ende > 0) return;
            if (sieger == ER && !netz) { vorbei("DER COMPUTER HAT GEWONNEN"); return; }
            if (sieger == ICH) level++;
            ichBeginne = !ichBeginne; runde();
            return;
        }
        if (faelltSpalte >= 0) {
            tempo += 60 * dt; hoehe -= tempo * dt;
            if (hoehe <= 0) landen();
            return;
        }
        if (denkt <= 0) return;
        if (netz) { String[] q = Netz.inst.truppe.zug(); if (q != null && q[0].equals("V")) { denkt = 0; if (!wirf(Integer.parseInt(q[1]), ER)) denkt = .1f; } return; }
        if ((denkt -= dt) <= 0) wirf(waehle(), ER);
    }

    private void landen() {
        int s = faelltSpalte, wer = faelltWer;
        feld[faelltZeile * B + s] = (byte) wer; faelltSpalte = -1; zuege++;
        ton("hit", 0.35f, wer == ICH ? 1.5f : 1.1f);
        if (gewonnen(wer)) {
            sieger = wer; ende = 1.7f;
            if (wer == ICH) { punkte += 100 * level + (B * H - zuege) * 2; ton("mission", 0.5f, 1f); } else ton("wanted", 0.4f, 1f);
        } else if (zuege == B * H) { sieger = 0; ende = 1.7f; punkte += 30 * level; ton("back", 0.6f, 1f); }
        else if (wer == ICH) denkt = 0.45f;
    }

    /** Sucht vier in einer Linie und merkt sie sich für die Anzeige. */
    boolean gewonnen(int wer) {
        for (int i = 0; i < B * H; i++) for (int d = 0; d < 4; d++) {
            int dx = d == 1 ? 0 : d == 3 ? -1 : 1, dy = d == 0 ? 0 : 1, x = i % B, y = i / B;
            if (x + 3 * dx < 0 || x + 3 * dx >= B || y + 3 * dy >= H) continue;
            boolean ja = true;
            for (int k = 0; k < 4 && ja; k++) ja = feld[(y + k * dy) * B + x + k * dx] == wer;
            if (!ja) continue;
            for (int k = 0; k < 4; k++) linie[k] = (y + k * dy) * B + x + k * dx;
            return true;
        }
        return false;
    }

    // ---------- Computer ----------
    private static final int[] FOLGE = {3, 2, 4, 1, 5, 0, 6};
    /** In der ersten Stufe schaut der Computer zwei Züge voraus und übersieht ab und zu etwas. */
    int waehle() {
        if (level == 1 && z.nextInt(5) == 0) { int s = z.nextInt(B); if (oben(s) >= 0) return s; }
        int tiefe = Math.min(7, 1 + level), beste = -1, wert = Integer.MIN_VALUE;
        for (int s : FOLGE) {
            int y = oben(s);
            if (y < 0) continue;
            feld[y * B + s] = ER;
            int v = vier(s, y, ER) ? 100000 : -suche(ICH, tiefe - 1, -1000000, 1000000);
            feld[y * B + s] = 0;
            v = v * 8 + z.nextInt(8);
            if (v > wert) { wert = v; beste = s; }
        }
        return beste;
    }

    private int suche(int wer, int tiefe, int a, int b) {
        boolean voll = true;
        for (int s = 0; s < B; s++) if (feld[(H - 1) * B + s] == 0) voll = false;
        if (voll) return 0;
        if (tiefe <= 0) return wer == ER ? lage() : -lage();
        for (int s : FOLGE) {
            int y = oben(s);
            if (y < 0) continue;
            feld[y * B + s] = (byte) wer;
            int v = vier(s, y, wer) ? 10000 + tiefe : -suche(3 - wer, tiefe - 1, -b, -a);
            feld[y * B + s] = 0;
            if (v > a) a = v;
            if (a >= b) break;
        }
        return a;
    }

    boolean vier(int x, int y, int wer) {
        for (int d = 0; d < 4; d++) {
            int dx = d == 1 ? 0 : d == 3 ? -1 : 1, dy = d == 0 ? 0 : 1, n = 1;
            for (int k = 1; k < 4 && ist(x + k * dx, y + k * dy, wer); k++) n++;
            for (int k = 1; k < 4 && ist(x - k * dx, y - k * dy, wer); k++) n++;
            if (n >= 4) return true;
        }
        return false;
    }
    private boolean ist(int x, int y, int wer) { return x >= 0 && y >= 0 && x < B && y < H && feld[y * B + x] == wer; }

    /** Offene Zweier und Dreier zählen, aus Sicht des Computers. */
    private int lage() {
        int w = 0;
        for (int y = 0; y < H; y++) for (int x = 0; x < B; x++) for (int d = 0; d < 4; d++) {
            int dx = d == 1 ? 0 : d == 3 ? -1 : 1, dy = d == 0 ? 0 : 1;
            if (x + 3 * dx < 0 || x + 3 * dx >= B || y + 3 * dy >= H) continue;
            int er = 0, ich = 0;
            for (int k = 0; k < 4; k++) { int v = feld[(y + k * dy) * B + x + k * dx]; if (v == ER) er++; else if (v == ICH) ich++; }
            if (ich == 0) w += er == 3 ? 12 : er == 2 ? 3 : er; else if (er == 0) w -= ich == 3 ? 12 : ich == 2 ? 3 : ich;
        }
        return w;
    }

    private int spalte(float x) { int s = (int) Math.floor((x - ox) / c); return s < 0 || s >= B ? -1 : s; }
    @Override void runter(float x, float y, int f) { finger = f; zeiger = spalte(x); }
    @Override void gezogen(float x, float y, int f) { if (f == finger) zeiger = spalte(x); }
    @Override void los(float x, float y, int f) {
        if (f != finger) return;
        finger = -1;
        if (ichDran() && zeiger >= 0) { if (!wirf(zeiger, ICH)) ton("empty", 0.5f, 1f); else if (netz) Netz.inst.truppe.zug("V|" + zeiger); }
        zeiger = -1;
    }
}
