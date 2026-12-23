package ch.blockcity.activities.spiele;

/** STADTTAUBE: Eine Taube flattert zwischen Hochhäusern und Kranhaken hindurch. */
final class Stadttaube extends Spiel {
    static final int N = 7;
    static final float X = 32, R = 3.2f, ABSTAND = 58, HB = 15, BODEN = 5;
    final float[] hx = new float[N], mitte = new float[N], luecke = new float[N];
    final boolean[] vorbei = new boolean[N], brot = new boolean[N];
    float y, vy, strecke, fluegel;
    int haeuser;
    /** Nummer des zuletzt gestellten Hauses, danach richtet sich die Lücke. */
    private int nr;

    @Override String id() { return "taube"; }
    @Override public String titel() { return "STADTTAUBE"; }
    @Override String[] anleitung() { return new String[]{"TIPPE IRGENDWO, DANN SCHLÄGT DIE TAUBE MIT DEN FLÜGELN.", "FLIEG DURCH DIE LÜCKEN ZWISCHEN HAUS UND KRANLAST.", "EIN BROTKRÜMEL GIBT ZWEI PUNKTE EXTRA."}; }
    @Override boolean breit() { return true; }

    @Override void neu() {
        punkte = 0; aus = false; y = 58; vy = 30; strecke = 0; haeuser = 0; fluegel = 0;
        for (int i = 0; i < N; i++) stelle(i, 110 + i * ABSTAND, i);
        nr = N - 1;
    }

    private void stelle(int i, float x, int nr) {
        hx[i] = x; vorbei[i] = false; brot[i] = nr % 3 == 2;
        luecke[i] = Math.max(27, 42 - nr * 0.45f);
        float vor = nr == 0 ? 52 : mitte[(i + N - 1) % N], halb = luecke[i] / 2;
        float neu = vor + (z.nextFloat() - 0.5f) * Math.min(62, 34 + nr * 1.5f);
        mitte[i] = Math.max(BODEN + 9 + halb, Math.min(93 - halb, neu));
    }

    float tempo() { return Math.min(66, 40 + haeuser * 0.7f); }
    @Override int stufe() { return 1 + haeuser / 10; }

    @Override void schritt(float dt) {
        float v = tempo() * dt;
        strecke += v; fluegel = Math.max(0, fluegel - dt);
        vy -= 175 * dt; y += vy * dt;
        if (y > 97) { y = 97; vy = Math.min(vy, 0); }
        if (y < BODEN + R) { y = BODEN + R; ton("hit", 0.5f, 0.8f); vorbei("AUF DER STRASSE GELANDET"); return; }
        for (int i = 0; i < N; i++) {
            hx[i] -= v;
            if (hx[i] < -30) { float weit = 0; for (float x : hx) weit = Math.max(weit, x); stelle(i, weit + ABSTAND, ++nr); continue; }
            float dx = Math.abs(hx[i] - X), halb = luecke[i] / 2;
            if (dx < HB / 2 + R * 0.75f && Math.abs(y - mitte[i]) > halb - R * 0.75f) { ton("hit", 0.5f, 0.8f); vorbei(y < mitte[i] ? "INS HAUS GEFLOGEN" : "IN DIE KRANLAST GEFLOGEN"); return; }
            if (!vorbei[i] && hx[i] < X) { vorbei[i] = true; haeuser++; punkte++; ton("click", 0.35f, 1.3f); }
            float bx = hx[i] + ABSTAND / 2;
            if (brot[i] && Math.abs(bx - X) < R + 2 && Math.abs(brotY(i) - y) < R + 3.5f) { brot[i] = false; punkte += 2; ton("pickup", 0.45f, 1.2f); }
        }
    }

    float brotY(int i) { return (mitte[i] + mitte[(i + 1) % N]) / 2; }

    void flattere() { vy = 58; fluegel = 0.22f; ton("step", 0.45f, 1.6f); }
    @Override void runter(float x, float y, int f) { flattere(); }
}
