package ch.blockcity.activities.spiele;

/** GELDSTAPEL: Zwei gleiche Noten werden zur nächstgrösseren. Später flattern Rechnungen herein, die im Weg liegen. */
final class Geldstapel extends Spiel {
    static final int N = 4;
    static final int[] WERT = {0, 5, 10, 20, 50, 100, 200, 500, 1000, 2000, 5000, 10000, 20000, 50000, 100000};
    /** 0 leer, positiv ist die Note, negativ eine Rechnung mit so vielen Zügen bis sie verschwindet. */
    final int[] feld = new int[N * N];
    /** Für die Bewegung: von welchen Feldern der Stein kam. */
    final int[] von = new int[N * N], von2 = new int[N * N], alt = new int[N * N];
    /** Feld der frisch erschienenen Note. */
    int neues = -1, zuege, beste;
    float weg;
    private int naechsteRechnung, warteschlange = -1, finger = -1;
    private float sx, sy;
    float c, ox, oy;

    @Override String id() { return "geld"; }
    @Override public String titel() { return "GELDSTAPEL"; }
    @Override String[] anleitung() { return new String[]{"WISCHE, DANN RUTSCHEN ALLE NOTEN IN DIESE RICHTUNG.", "ZWEI GLEICHE NOTEN WERDEN ZUR NÄCHSTGRÖSSEREN.", "RECHNUNGEN LIEGEN IM WEG, BIS IHRE ZÜGE ABGELAUFEN SIND."}; }

    @Override void masse(float b) { super.masse(b); c = 24; ox = (b - N * c) / 2; oy = 2; }

    @Override void neu() {
        punkte = 0; aus = false; zuege = 0; beste = 1; naechsteRechnung = 45; warteschlange = -1; weg = 0; neues = -1;
        java.util.Arrays.fill(feld, 0);
        lege(); lege();
        for (int i = 0; i < N * N; i++) { von[i] = i; von2[i] = -1; alt[i] = feld[i]; }
    }

    private int leer() {
        int n = 0;
        for (int v : feld) if (v == 0) n++;
        if (n == 0) return -1;
        n = z.nextInt(n);
        for (int i = 0; i < feld.length; i++) if (feld[i] == 0 && n-- == 0) return i;
        return -1;
    }
    private void lege() { int i = leer(); if (i >= 0) { feld[i] = z.nextInt(8) == 0 ? 2 : 1; neues = i; } }

    /** r: 0 rechts, 1 hoch, 2 links, 3 runter. */
    boolean ziehe(int r) {
        System.arraycopy(feld, 0, alt, 0, feld.length);
        java.util.Arrays.fill(von, -1); java.util.Arrays.fill(von2, -1);
        boolean bewegt = false; int gewinn = 0;
        for (int l = 0; l < N; l++) {
            int ziel = 0; boolean fest = true;
            for (int i = 0; i < N; i++) {
                int a = platz(r, l, i), v = alt[a];
                if (v == 0) continue;
                int vor = ziel > 0 ? platz(r, l, ziel - 1) : -1;
                if (!fest && v > 0 && feld[vor] == v && v < WERT.length - 1) {
                    feld[vor] = v + 1; von2[vor] = a; feld[a] = 0;
                    gewinn += WERT[v + 1]; beste = Math.max(beste, v + 1); fest = true; bewegt = true;
                    continue;
                }
                int n = platz(r, l, ziel++);
                feld[a] = 0; feld[n] = v; von[n] = a; fest = false;
                if (n != a) bewegt = true;
            }
        }
        if (!bewegt) return false;
        punkte += gewinn; zuege++; weg = 0.1f;
        for (int i = 0; i < feld.length; i++) if (feld[i] < 0) feld[i]++;
        lege();
        if (zuege >= naechsteRechnung) {
            int i = leer();
            if (i >= 0) feld[i] = -(8 + z.nextInt(6));
            naechsteRechnung = zuege + Math.max(12, 32 - zuege / 25);
        }
        ton(gewinn > 0 ? "cash" : "step", gewinn > 0 ? 0.35f : 0.4f, gewinn > 0 ? 0.9f + 0.05f * beste : 1.4f);
        if (!kannZiehen()) vorbei("KEIN ZUG MEHR MÖGLICH");
        return true;
    }

    private static int platz(int r, int l, int i) {
        return switch (r) { case 0 -> l * N + N - 1 - i; case 2 -> l * N + i; case 1 -> (N - 1 - i) * N + l; default -> i * N + l; };
    }

    boolean kannZiehen() {
        for (int i = 0; i < feld.length; i++) {
            if (feld[i] == 0) return true;
            if (feld[i] > 0 && feld[i] < WERT.length - 1 && (i % N < N - 1 && feld[i + 1] == feld[i] || i + N < feld.length && feld[i + N] == feld[i])) return true;
        }
        return false;
    }

    @Override int stufe() { return 1 + zuege / 40; }
    @Override void schritt(float dt) {
        if (weg > 0) weg -= dt;
        if (weg <= 0 && warteschlange >= 0) { int r = warteschlange; warteschlange = -1; ziehe(r); }
    }
    @Override void runter(float x, float y, int f) { finger = f; sx = x; sy = y; }
    @Override void gezogen(float x, float y, int f) {
        if (f != finger) return;
        float dx = x - sx, dy = y - sy;
        if (Math.max(Math.abs(dx), Math.abs(dy)) < 8) return;
        finger = -1;
        int r = Math.abs(dx) > Math.abs(dy) ? dx > 0 ? 0 : 2 : dy > 0 ? 1 : 3;
        if (weg > 0) warteschlange = r; else ziehe(r);
    }
}
