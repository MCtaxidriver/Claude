package ch.blockcity.activities.spiele;

/** LAGERHAUS: Kisten fallen ins Regal. Volle Reihen fährt der Lift weg. */
final class Lagerhaus extends Spiel {
    static final int B = 10, H = 18;
    /** Formen als Zellen x,y in einem Quadrat der Kantenlänge KANTE. Die letzte ist die seltene Einzelkiste. */
    static final int[][] FORM = {
            {0, 2, 1, 2, 2, 2, 3, 2}, {0, 0, 1, 0, 0, 1, 1, 1}, {0, 1, 1, 1, 2, 1, 1, 2}, {0, 1, 1, 1, 2, 1, 2, 2},
            {0, 1, 1, 1, 2, 1, 0, 2}, {0, 1, 1, 1, 1, 2, 2, 2}, {0, 2, 1, 2, 1, 1, 2, 1}, {0, 0}};
    static final int[] KANTE = {4, 2, 3, 3, 3, 3, 3, 1};
    final byte[][] regal = new byte[H][B];
    int art, naechste, px, py, reihen, dreh;
    final int[] stein = new int[8];
    int zellen;
    private final int[] sack = new int[7];
    private int nSack;
    private float fall, liegt;
    /** Volle Reihen blinken kurz, bevor sie verschwinden. */
    final boolean[] voll = new boolean[H];
    float blink;
    // Raster und Tasten
    float c, ox, oy;
    final float[] links = new float[4], rechts = new float[4], drehen = new float[4], fallen = new float[4], vorschau = new float[4];
    /** Gedrückte Taste für die Anzeige: 1 links, 2 rechts. */
    int halt;
    private int haltFinger = -1, wisch = -1;
    private float haltZeit, sx, sy, startX, startY, wischZeit;
    private boolean bewegt;

    @Override String id() { return "lager"; }
    @Override public String titel() { return "LAGERHAUS"; }
    @Override String[] anleitung() { return new String[]{"FÜLLE GANZE REIHEN, DANN VERSCHWINDEN SIE.", "ZIEHEN SCHIEBT, TIPPEN DREHT, NACH UNTEN WISCHEN WIRFT AB.", "DIE TASTEN RECHTS KÖNNEN DASSELBE."}; }

    @Override void masse(float b) {
        super.masse(b);
        c = 96f / H;
        float rb = Math.min(b - B * c - 10, 74), ganz = B * c + 6 + rb;
        ox = (b - ganz) / 2; oy = 2;
        float rx = ox + B * c + 6, tw = (rb - 3) / 2;
        setze(vorschau, rx, 74, rb, 24);
        setze(drehen, rx, 39, tw, 32); setze(fallen, rx + tw + 3, 39, tw, 32);
        setze(links, rx, 3, tw, 33); setze(rechts, rx + tw + 3, 3, tw, 33);
    }

    @Override void neu() {
        punkte = 0; aus = false; reihen = 0; nSack = 0; blink = 0; halt = 0; haltFinger = wisch = -1;
        for (byte[] r : regal) java.util.Arrays.fill(r, (byte) 0);
        java.util.Arrays.fill(voll, false);
        naechste = ziehe();
        neuerStein();
    }

    private int ziehe() {
        if (reihen > 3 && z.nextInt(14) == 0) return 7;
        if (nSack == 0) {
            for (int i = 0; i < 7; i++) sack[i] = i;
            for (int i = 6; i > 0; i--) { int j = z.nextInt(i + 1), s = sack[i]; sack[i] = sack[j]; sack[j] = s; }
            nSack = 7;
        }
        return sack[--nSack];
    }

    private void neuerStein() {
        art = naechste; naechste = ziehe(); dreh = 0;
        zellen = FORM[art].length / 2;
        System.arraycopy(FORM[art], 0, stein, 0, zellen * 2);
        px = (B - KANTE[art]) / 2; py = H - 1 - hoechste();
        fall = 0; liegt = 0;
        if (!passt(px, py, stein)) vorbei("DAS REGAL IST VOLL");
    }
    private int hoechste() { int h = 0; for (int i = 0; i < zellen; i++) h = Math.max(h, stein[i * 2 + 1]); return h; }

    boolean passt(int x, int y, int[] s) {
        for (int i = 0; i < zellen; i++) {
            int a = x + s[i * 2], b = y + s[i * 2 + 1];
            if (a < 0 || a >= B || b < 0 || b < H && regal[b][a] != 0) return false;
        }
        return true;
    }

    boolean schiebe(int d) {
        if (aus || blink > 0 || !passt(px + d, py, stein)) return false;
        px += d; liegt = 0; ton("step", 0.25f, 1.5f);
        return true;
    }

    private final int[] probe = new int[8];
    boolean drehe() {
        if (aus || blink > 0) return false;
        int n = KANTE[art];
        for (int i = 0; i < zellen; i++) { probe[i * 2] = stein[i * 2 + 1]; probe[i * 2 + 1] = n - 1 - stein[i * 2]; }
        for (int k = 0; k < 6; k++) {
            int dx = k == 1 ? 1 : k == 2 ? -1 : k == 4 ? 2 : k == 5 ? -2 : 0, dy = k == 3 ? 1 : 0;
            if (!passt(px + dx, py + dy, probe)) continue;
            px += dx; py += dy; System.arraycopy(probe, 0, stein, 0, zellen * 2);
            dreh = (dreh + 1) & 3; liegt = 0; ton("click", 0.35f, 1.2f);
            return true;
        }
        return false;
    }

    int schatten() { int y = py; while (passt(px, y - 1, stein)) y--; return y; }

    void wirfAb() {
        if (aus || blink > 0) return;
        int y = schatten();
        punkte += (py - y) * 2;
        py = y;
        ton("hit", 0.45f, 0.8f);
        ablegen();
    }

    private void ablegen() {
        for (int i = 0; i < zellen; i++) {
            int a = px + stein[i * 2], b = py + stein[i * 2 + 1];
            if (b >= H) { vorbei("DAS REGAL IST VOLL"); return; }
            regal[b][a] = (byte) (art + 1);
        }
        int n = 0;
        for (int y = 0; y < H; y++) {
            voll[y] = true;
            for (int x = 0; x < B; x++) if (regal[y][x] == 0) { voll[y] = false; break; }
            if (voll[y]) n++;
        }
        if (n == 0) { neuerStein(); return; }
        punkte += (n == 1 ? 100 : n == 2 ? 300 : n == 3 ? 500 : 800) * stufe();
        reihen += n; blink = 0.25f;
        ton(n >= 4 ? "mission" : "pickup", 0.5f, 0.9f + 0.1f * n);
    }

    private void raeume() {
        int ziel = 0;
        for (int y = 0; y < H; y++) if (!voll[y]) { if (ziel != y) System.arraycopy(regal[y], 0, regal[ziel], 0, B); ziel++; }
        for (; ziel < H; ziel++) java.util.Arrays.fill(regal[ziel], (byte) 0);
        java.util.Arrays.fill(voll, false);
        neuerStein();
    }

    float fallzeit() { return Math.max(0.07f, 0.75f * (float) Math.pow(0.84, stufe() - 1)); }
    @Override int stufe() { return 1 + reihen / 8; }

    @Override void schritt(float dt) {
        wischZeit += dt;
        if (blink > 0) { blink -= dt; if (blink <= 0) raeume(); return; }
        if (halt != 0 && (haltZeit -= dt) <= 0) { haltZeit += 0.07f; schiebe(halt == 1 ? -1 : 1); }
        if (passt(px, py - 1, stein)) {
            liegt = 0; fall += dt;
            if (fall >= fallzeit()) { fall = 0; py--; }
        } else if ((liegt += dt) > 0.45f) { ton("hit", 0.3f, 1.2f); ablegen(); }
    }

    @Override void runter(float x, float y, int f) {
        if (drin(links, x, y) || drin(rechts, x, y)) { halt = drin(links, x, y) ? 1 : 2; haltFinger = f; haltZeit = 0.22f; schiebe(halt == 1 ? -1 : 1); return; }
        if (drin(drehen, x, y)) { drehe(); return; }
        if (drin(fallen, x, y)) { wirfAb(); return; }
        wisch = f; sx = startX = x; sy = startY = y; wischZeit = 0; bewegt = false;
    }
    @Override void gezogen(float x, float y, int f) {
        if (f != wisch) return;
        while (x - sx > c) { sx += c; schiebe(1); bewegt = true; }
        while (sx - x > c) { sx -= c; schiebe(-1); bewegt = true; }
        while (sy - y > c * 1.3f) {
            sy -= c * 1.3f; bewegt = true;
            if (blink <= 0 && !aus && passt(px, py - 1, stein)) { py--; punkte++; fall = 0; }
        }
        if (y > sy) sy = y;
    }
    @Override void los(float x, float y, int f) {
        if (f == haltFinger) { haltFinger = -1; halt = 0; }
        if (f != wisch) return;
        wisch = -1;
        if (startY - y > 14 && wischZeit < 0.32f && Math.abs(x - startX) < startY - y) wirfAb();
        else if (!bewegt && Math.abs(x - startX) < 4 && Math.abs(y - startY) < 4) drehe();
    }
}
