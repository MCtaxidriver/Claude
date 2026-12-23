package ch.blockcity.activities.spiele;

/** ABRISS: Mit der Abrissbirne räume ich Hausfassaden weg. Der Bagger unten hält die Kugel im Spiel. */
final class Abriss extends Spiel {
    static final float W = 150, H = 98, SW = 12, SH = 5.6f, SX = 3, SY = 91, R = 1.9f, PY = 6;
    static final int SPALTEN = 12, REIHEN = 8, KUGELN = 4, GABEN = 5;
    static final int BREIT = 0, ZWEI = 1, GELD = 2;
    final byte[] stein = new byte[SPALTEN * REIHEN];
    final float[] kx = new float[KUGELN], ky = new float[KUGELN], vx = new float[KUGELN], vy = new float[KUGELN];
    final boolean[] da = new boolean[KUGELN];
    final float[] gx = new float[GABEN], gy = new float[GABEN];
    final int[] ga = new int[GABEN];
    float bagger, breitZeit, tempo, k, ox, oy, pause;
    int leben, level, uebrig, kette;
    boolean klebt;
    private int finger = -1;
    private float lx;

    @Override String id() { return "abriss"; }
    @Override public String titel() { return "ABRISS"; }
    @Override String[] anleitung() { return new String[]{"ZIEH DEN FINGER NACH LINKS UND RECHTS, DER BAGGER FOLGT.", "LASS LOS, DANN FLIEGT DIE ABRISSBIRNE.", "GRAUE STEINE BRAUCHEN ZWEI TREFFER. DU HAST DREI KUGELN."}; }

    @Override void masse(float b) {
        super.masse(b);
        k = Math.min(b / W, 1); ox = (b - W * k) / 2; oy = (100 - H * k) / 2;
    }

    @Override void neu() {
        punkte = 0; aus = false; leben = 3; level = 1; bagger = W / 2; breitZeit = 0; finger = -1;
        baue(); kleben();
    }

    /** Jede Stufe hat ein anderes Muster aus Fenstern und Beton. */
    private void baue() {
        java.util.Arrays.fill(stein, (byte) 0);
        java.util.Arrays.fill(ga, -1);
        uebrig = 0;
        int reihen = Math.min(REIHEN, 4 + (level + 1) / 2);
        for (int r = 0; r < reihen; r++) for (int s = 0; s < SPALTEN; s++) {
            boolean auf = switch ((level - 1) % 5) {
                case 1 -> (s % 4) != 3;
                case 2 -> Math.abs(s * 2 - 11) / 2 <= r + 2;
                case 3 -> (s + r) % 2 == 0 || r == 0;
                case 4 -> s / 2 % 2 == 0 || r % 3 == 0;
                default -> true;
            };
            if (!auf) continue;
            boolean beton = level > 1 && (r == 0 || (s * 7 + r * 5 + level) % Math.max(3, 9 - level) == 0);
            stein[r * SPALTEN + s] = (byte) (beton ? 2 : 1);
            uebrig++;
        }
        tempo = Math.min(112, 66 + level * 6);
    }

    private void kleben() {
        java.util.Arrays.fill(da, false);
        da[0] = true; klebt = true; kette = 0;
        kx[0] = bagger; ky[0] = PY + 1.7f + R;
    }

    float baggerBreite() { return breitZeit > 0 ? 34 : 23; }
    @Override int stufe() { return level; }

    void starte() {
        if (!klebt) return;
        klebt = false;
        vx[0] = tempo * 0.35f * (bagger > W / 2 ? -1 : 1);
        vy[0] = (float) Math.sqrt(tempo * tempo - vx[0] * vx[0]);
        ton("click", 0.5f, 0.8f);
    }

    @Override void schritt(float dt) {
        if (pause > 0) { pause -= dt; if (pause <= 0) { level++; baue(); kleben(); } return; }
        if (breitZeit > 0) breitZeit -= dt;
        float halb = baggerBreite() / 2;
        bagger = Math.max(halb, Math.min(W - halb, bagger));
        if (klebt) { kx[0] = bagger; ky[0] = PY + 1.7f + R; }
        else for (int i = 0; i < KUGELN; i++) if (da[i]) kugel(i, dt);
        for (int i = 0; i < GABEN; i++) if (ga[i] >= 0) {
            gy[i] -= 22 * dt;
            if (gy[i] < PY + 3 && gy[i] > PY - 4 && Math.abs(gx[i] - bagger) < halb + 3) nimm(i);
            else if (gy[i] < -4) ga[i] = -1;
        }
        if (uebrig == 0 && pause <= 0) { punkte += 100 * level; pause = 1.3f; ton("mission", 0.5f, 1f); return; }
        boolean noch = false;
        for (boolean d : da) noch |= d;
        if (!noch) {
            leben--;
            if (leben <= 0) vorbei("KEINE KUGEL MEHR");
            else { ton("back", 0.6f, 0.7f); kleben(); }
        }
    }

    private void nimm(int i) {
        if (ga[i] == BREIT) breitZeit = 14;
        else if (ga[i] == GELD) punkte += 50;
        else for (int n = 0, a = -1; n < KUGELN; n++) {
            if (a < 0) { for (int m = 0; m < KUGELN; m++) if (da[m]) a = m; if (a < 0) break; }
            if (da[n]) continue;
            da[n] = true; kx[n] = kx[a]; ky[n] = ky[a]; vx[n] = -vx[a]; vy[n] = Math.abs(vy[a]);
            break;
        }
        ga[i] = -1;
        ton("pickup", 0.5f, 1.1f);
    }

    private void kugel(int i, float dt) {
        kx[i] += vx[i] * dt;
        if (kx[i] < R) { kx[i] = R; vx[i] = Math.abs(vx[i]); ton("click", 0.2f, 0.7f); }
        if (kx[i] > W - R) { kx[i] = W - R; vx[i] = -Math.abs(vx[i]); ton("click", 0.2f, 0.7f); }
        int s = treffer(kx[i] + Math.signum(vx[i]) * R, ky[i]);
        if (s >= 0) { schlage(s); kx[i] -= vx[i] * dt; vx[i] = -vx[i]; }
        ky[i] += vy[i] * dt;
        if (ky[i] > H - R) { ky[i] = H - R; vy[i] = -Math.abs(vy[i]); ton("click", 0.2f, 0.7f); }
        s = treffer(kx[i], ky[i] + Math.signum(vy[i]) * R);
        if (s >= 0) { schlage(s); ky[i] -= vy[i] * dt; vy[i] = -vy[i]; }
        float halb = baggerBreite() / 2 + R * 0.6f;
        if (vy[i] < 0 && ky[i] < PY + 1.7f + R && ky[i] > PY - 2 && Math.abs(kx[i] - bagger) < halb) {
            float w = (kx[i] - bagger) / halb * 1.05f, v = Math.min(125, tempo + kette * 0.4f);
            vx[i] = (float) Math.sin(w) * v; vy[i] = (float) Math.cos(w) * v;
            ky[i] = PY + 1.7f + R; kette = 0;
            ton("hit", 0.25f, 1.4f);
        }
        if (ky[i] < -5) da[i] = false;
    }

    int treffer(float x, float y) {
        int s = (int) Math.floor((x - SX) / SW), r = (int) Math.floor((SY - y) / SH);
        return s >= 0 && s < SPALTEN && r >= 0 && r < REIHEN && stein[r * SPALTEN + s] > 0 ? r * SPALTEN + s : -1;
    }

    private void schlage(int s) {
        kette++;
        if (--stein[s] > 0) { ton("hit", 0.35f, 0.7f); return; }
        uebrig--; punkte += 5 * level;
        ton("step", 0.6f, 0.8f + 0.04f * Math.min(12, kette));
        if (z.nextInt(8) != 0) return;
        for (int i = 0; i < GABEN; i++) if (ga[i] < 0) {
            ga[i] = z.nextInt(3); gx[i] = SX + (s % SPALTEN + 0.5f) * SW; gy[i] = SY - (s / SPALTEN + 0.5f) * SH;
            break;
        }
    }

    @Override void runter(float x, float y, int f) { finger = f; lx = x; }
    @Override void gezogen(float x, float y, int f) { if (f == finger) { bagger += (x - lx) / k * 1.35f; lx = x; } }
    @Override void los(float x, float y, int f) { if (f == finger) { finger = -1; if (pause <= 0) starte(); } }
}
