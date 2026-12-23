package ch.blockcity.activities.spiele;

/** TRÄMLI: Ich steuere ein Tram durch die Stadt. Jeder Fahrgast hängt einen Wagen an. */
final class Tram extends Spiel {
    static final int B = 16, H = 11, FREI = 0, HAUS = 1;
    static final int[] DX = {1, 0, -1, 0}, DY = {0, 1, 0, -1};
    final int[] xs = new int[B * H], ys = new int[B * H];
    /** Letzter Platz des Schlusswagens, damit er weich nachrollt. */
    int altX, altY;
    int laenge, richtung, gaeste, warte, gastX, gastY, goldX = -1, goldY;
    float goldZeit;
    final byte[] feld = new byte[B * H];
    private final int[] kommt = new int[2];
    private int nk;
    float t, takt;
    /** Zellgrösse und linke untere Ecke. */
    float c, ox, oy;
    private float sx, sy;
    private int finger = -1;

    @Override String id() { return "tram"; }
    @Override public String titel() { return "TRÄMLI"; }
    @Override String[] anleitung() { return new String[]{"WISCHE IN DIE RICHTUNG, IN DIE DAS TRAM FAHREN SOLL.", "JEDER FAHRGAST GIBT 10 PUNKTE UND EINEN WAGEN MEHR.", "FAHR NICHT IN HÄUSER, IN DEN RAND ODER IN DICH SELBER."}; }

    @Override void masse(float b) {
        super.masse(b);
        c = Math.min((b - 4) / B, 96f / H);
        ox = (b - B * c) / 2; oy = (100 - H * c) / 2;
    }

    @Override void neu() {
        punkte = 0; aus = false; gaeste = 0; warte = 0; richtung = 0; nk = 0; t = 0; takt = 0.24f; laenge = 3; goldX = -1; goldZeit = 0;
        java.util.Arrays.fill(feld, (byte) FREI);
        for (int i = 0; i < laenge; i++) { xs[i] = 5 - i; ys[i] = H / 2; }
        altX = 2; altY = H / 2;
        gastX = 10; gastY = H / 2;
    }

    boolean tram(int x, int y) {
        for (int i = 0; i < laenge; i++) if (xs[i] == x && ys[i] == y) return true;
        return false;
    }
    boolean frei(int x, int y) { return x >= 0 && y >= 0 && x < B && y < H && feld[y * B + x] == FREI; }
    private boolean leer(int x, int y) { return frei(x, y) && !tram(x, y) && !(x == gastX && y == gastY) && !(x == goldX && y == goldY); }

    void lenke(int r) {
        int zuletzt = nk > 0 ? kommt[nk - 1] : richtung;
        if (nk >= 2 || (r + 2) % 4 == zuletzt || r == zuletzt) return;
        kommt[nk++] = r;
    }

    @Override void schritt(float dt) {
        if (goldX >= 0 && (goldZeit -= dt) <= 0) goldX = -1;
        t += dt;
        if (t < takt) return;
        t -= takt;
        if (nk > 0) { richtung = kommt[0]; kommt[0] = kommt[1]; nk--; }
        int x = xs[0] + DX[richtung], y = ys[0] + DY[richtung];
        boolean waechst = warte > 0;
        if (!frei(x, y)) { t = 0; ton("crash", 0.5f, 1f); vorbei(x < 0 || y < 0 || x >= B || y >= H ? "ENTGLEIST" : "IN EIN HAUS GEFAHREN"); return; }
        for (int i = 0; i < laenge - (waechst ? 0 : 1); i++) if (xs[i] == x && ys[i] == y) { t = 0; vorbei("INS EIGENE TRAM GEFAHREN"); return; }
        altX = xs[laenge - 1]; altY = ys[laenge - 1];
        if (waechst && laenge < xs.length) { laenge++; warte--; }
        for (int i = laenge - 1; i > 0; i--) { xs[i] = xs[i - 1]; ys[i] = ys[i - 1]; }
        xs[0] = x; ys[0] = y;
        if (x == gastX && y == gastY) {
            gaeste++; warte++; punkte += 10;
            takt = Math.max(0.09f, 0.24f - gaeste * 0.0045f);
            ton("pickup", 0.4f, 0.9f + 0.02f * Math.min(20, gaeste));
            if (gaeste % 4 == 0) baue();
            neuerGast();
            if (gaeste % 6 == 0 && goldX < 0) gold();
        } else if (x == goldX && y == goldY) { goldX = -1; punkte += 50; ton("cash", 0.5f, 1.1f); }
    }

    private void neuerGast() {
        for (int i = 0; i < 400; i++) {
            int x = z.nextInt(B), y = z.nextInt(H);
            if (leer(x, y) && ausgaenge(x, y) >= 2) { gastX = x; gastY = y; return; }
        }
        vorbei("DIE STADT IST VOLL");
    }
    private int ausgaenge(int x, int y) { int n = 0; for (int r = 0; r < 4; r++) if (frei(x + DX[r], y + DY[r])) n++; return n; }

    private void gold() {
        for (int i = 0; i < 60; i++) {
            int x = z.nextInt(B), y = z.nextInt(H);
            if (leer(x, y) && ausgaenge(x, y) >= 2) { goldX = x; goldY = y; goldZeit = 7; return; }
        }
    }

    /** Neues Haus mit Abstand zur Spitze. Ich baue nur dort, wo keine Sackgasse entsteht. */
    private void baue() {
        for (int i = 0; i < 80; i++) {
            int x = 1 + z.nextInt(B - 2), y = 1 + z.nextInt(H - 2);
            if (!leer(x, y) || Math.abs(x - xs[0]) + Math.abs(y - ys[0]) < 5) continue;
            boolean allein = true;
            for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) if (!frei(x + a, y + b)) allein = false;
            if (allein) { feld[y * B + x] = HAUS; return; }
        }
    }

    @Override int stufe() { return 1 + gaeste / 4; }
    @Override void runter(float x, float y, int f) { finger = f; sx = x; sy = y; }
    @Override void gezogen(float x, float y, int f) {
        if (f != finger) return;
        float dx = x - sx, dy = y - sy;
        if (Math.max(Math.abs(dx), Math.abs(dy)) < 5) return;
        lenke(Math.abs(dx) > Math.abs(dy) ? dx > 0 ? 0 : 2 : dy > 0 ? 1 : 3);
        sx = x; sy = y;
    }
}
