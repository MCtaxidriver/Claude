package ch.blockcity.activities.spiele;

/** HOCHHAUS: Der Kran schwenkt ein Stockwerk hin und her. Was übersteht, bricht ab. */
final class Hochhaus extends Spiel {
    static final int MAX = 600;
    static final float SH = 8, ANFANG = 44, FALL = 13;
    final float[] sx = new float[MAX], sw = new float[MAX];
    int stock, serie;
    /** Schwebendes Stockwerk: Mitte, Breite und Höhe über der Dachkante. */
    float x, w, hoch, phase, kamera, jubel;
    boolean faellt;
    /** Abgebrochenes Stück. */
    float rx, rw, ry, rv;

    @Override String id() { return "turm"; }
    @Override public String titel() { return "HOCHHAUS"; }
    @Override String[] anleitung() { return new String[]{"TIPPE, DANN LÄSST DER KRAN DAS STOCKWERK FALLEN.", "WAS ÜBERSTEHT, BRICHT AB. DER TURM WIRD SCHMALER.", "DREIMAL GENAU GETROFFEN MACHT IHN WIEDER BREITER."}; }

    @Override void neu() {
        punkte = 0; aus = false; stock = 1; serie = 0; kamera = 0; rw = 0; jubel = 0;
        sx[0] = 0; sw[0] = ANFANG; w = ANFANG;
        haenge();
    }

    private void haenge() { faellt = false; hoch = FALL; phase = z.nextBoolean() ? 0 : 2; bewege(); }
    /** Überall gleich weit, damit der Rekord auf jedem Handy gleich schwer ist. */
    static final float AUSSCHLAG = 46;
    float tempo() { return Math.min(3.1f, 1.05f + stock * 0.035f); }
    private void bewege() { float p = phase % 4; x = (p < 2 ? p - 1 : 3 - p) * AUSSCHLAG; }
    @Override int stufe() { return 1 + (stock - 1) / 10; }

    @Override void schritt(float dt) {
        if (jubel > 0) jubel -= dt;
        float ziel = Math.max(0, (stock - 4) * SH);
        kamera += (ziel - kamera) * Math.min(1, dt * 6);
        if (rw > 0) { rv += 160 * dt; ry -= rv * dt; if (ry < kamera - 30) rw = 0; }
        if (!faellt) { phase += dt * tempo(); bewege(); return; }
        hoch -= 150 * dt;
        if (hoch <= 0) aufsetzen();
    }

    void loslassen() { if (!faellt && !aus) { faellt = true; ton("click", 0.4f, 0.8f); } }

    private void aufsetzen() {
        float ux = sx[stock - 1], uw = sw[stock - 1], d = x - ux;
        if (Math.abs(d) >= (uw + w) / 2 - 0.6f) {
            rx = x; rw = w; ry = stock * SH; rv = 60; w = 0;
            vorbei("DANEBEN GEBAUT"); return;
        }
        if (Math.abs(d) < 1.3f) {
            x = ux; serie++; punkte += 2; jubel = 0.6f;
            if (serie >= 3 && uw < ANFANG) w = Math.min(ANFANG, uw + 4); else w = uw;
            ton("pickup", 0.5f, 0.85f + 0.06f * Math.min(10, serie));
        } else {
            float l = Math.max(x - w / 2, ux - uw / 2), r = Math.min(x + w / 2, ux + uw / 2);
            rw = w - (r - l); rx = d > 0 ? r + rw / 2 : l - rw / 2; ry = stock * SH; rv = 0;
            w = r - l; x = (l + r) / 2; serie = 0; punkte++;
            ton("hit", 0.5f, 0.9f);
        }
        sx[stock] = x; sw[stock] = w; stock++;
        if (stock >= MAX) { vorbei("HÖHER GEHT ES NICHT"); return; }
        haenge();
    }

    @Override void runter(float a, float b, int f) { loslassen(); }
}
