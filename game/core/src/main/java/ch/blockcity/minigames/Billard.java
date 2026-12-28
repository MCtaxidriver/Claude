package ch.blockcity.minigames;

import ch.blockcity.netz.Netz;
import ch.blockcity.netz.Truppe;
import ch.blockcity.render.RenderContext;
import ch.blockcity.ui.Hud;
import ch.blockcity.weltraum.Bau;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/**
 * Billard gegen einen Gast. Ich spiele die roten Kugeln, der Gegner die blauen, die schwarze kommt am Schluss.
 * Wischen zielt, STOSSEN halten bestimmt die Kraft.
 */
final class Billard extends Buehne {
    static final int ZIEL = 0, KRAFT = 1, ROLLEN = 2, DENKEN = 3, ENDE = 4, WARTEN = 5;
    static final int N = 12, SCHWARZ = 11;
    static final float R = .034f, BX = .64f, BZ = 1.27f, LOCH = .075f, HOCH = .86f;
    private static final float[][] LOECHER = {{-BX - .012f, -BZ - .012f}, {BX + .012f, -BZ - .012f}, {-BX - .03f, 0}, {BX + .03f, 0}, {-BX - .012f, BZ + .012f}, {BX + .012f, BZ + .012f}};

    /** 0 weiss, 1 bis 5 rot, 6 bis 10 blau, 11 schwarz. */
    final float[] x = new float[N], z = new float[N], vx = new float[N], vz = new float[N], dreh = new float[N];
    final boolean[] weg = new boolean[N];
    int phase, sieger;
    boolean ich;
    float winkel, kraft, richtung, warte, ab, stoss, zielWinkel, zielKraft;
    private int versenktIch, versenktEr;
    private boolean weissWeg, schwarzWeg, getroffen;
    private ModelInstance raum;
    private final ModelInstance[] kugeln = new ModelInstance[N];
    private ModelInstance queue, linie, ring;
    private final Vector3 cam = new Vector3(), blick = new Vector3();
    private boolean camNeu;

    Billard(Minigames mg) { super(mg); }

    private void bauen() {
        if (raum != null) return;
        Bau b = new Bau();
        stube(b, 3.6f, 4.2f);
        b.q(0x5a3018, 0, HOCH - .13f, 0, BX * 2 + .3f, .2f, BZ * 2 + .3f);
        for (int s = -1; s <= 1; s += 2) for (int e = -1; e <= 1; e += 2) b.q(0x40220f, s * .55f, .32f, e * 1.15f, .16f, .64f, .16f);
        b.q(0x1f8050, 0, HOCH - .02f, 0, BX * 2 + .1f, .04f, BZ * 2 + .1f);
        // Banden mit Lücken für die sechs Löcher
        float d = .05f, l = .085f;
        for (int s = -1; s <= 1; s += 2) {
            b.q(0x186a40, 0, HOCH + .02f, s * (BZ + d / 2 + .002f), BX * 2 - l * 1.4f, .045f, d);
            b.q(0x6e3c1e, 0, HOCH + .022f, s * (BZ + d + .055f), BX * 2 + .32f, .05f, .11f);
            for (int e = -1; e <= 1; e += 2) b.q(0x186a40, s * (BX + d / 2 + .002f), HOCH + .02f, e * (BZ / 2), d, .045f, BZ - l * 1.7f);
            b.q(0x6e3c1e, s * (BX + d + .055f), HOCH + .022f, 0, .11f, .05f, BZ * 2 + .32f);
            for (int k = 1; k < 8; k++) if (k != 4) b.q(0xf0e8d0, s * (BX + d + .055f), HOCH + .048f, -BZ + k * BZ / 4, .018f, .004f, .018f);
        }
        for (float[] o : LOECHER) { b.rohr(0x0a0a0a, o[0], HOCH - .1f, o[1], .068f, HOCH + .003f, .068f, 14); b.rohr(0x101010, o[0], HOCH + .003f, o[1], .052f, HOCH + .0485f, .052f, 14); }
        b.q(0xd8d8c8, 0, HOCH + .001f, -BZ / 2, BX * 2, .002f, .006f);
        // Lampe über dem Tisch
        for (int s = -1; s <= 1; s++) b.rohr(0x1c6a48, 0, 2.05f, s * .75f, .24f, 2.25f, .06f, 14).q(0x202020, 0, 2.6f, s * .75f, .02f, .7f, .02f);
        // Queues an der Wand und ein Tischchen
        b.q(0x5a3018, -3.5f, 1.3f, -1, .06f, .1f, 1.2f);
        for (int i = 0; i < 5; i++) b.q(i % 2 == 0 ? 0xd8a860 : 0xb87838, -3.44f, 1.1f, -1.4f + i * .2f, .03f, 1.45f, .03f);
        raum = new ModelInstance(b.modell(Bau.glatt()));
        for (int i = 0; i < N; i++) {
            int f = i == 0 ? 0xf8f6ec : i == SCHWARZ ? 0x16161a : i < 6 ? 0xd02a22 : 0x2450c8;
            boolean punkt = i > 0;
            kugeln[i] = new ModelInstance(kugelModell((a, c, e) -> punkt && c > .8f ? 0xf4f0e4 : f, R));
        }
        queue = new ModelInstance(new Bau().q(0xe0b070, 0, 0, -.75f, .018f, .018f, .9f).q(0x5a2a14, 0, 0, -1.35f, .026f, .026f, .4f).q(0xf0f0e8, 0, 0, -.31f, .017f, .017f, .03f).q(0x3a70b0, 0, 0, -.29f, .016f, .016f, .012f).modell(Bau.glatt()));
        linie = leuchtklotz(0xf0f0e0); ring = leuchtklotz(0xffd040);
    }

    /** Beizenstube: Holzboden, Täfer, Theke mit Flaschen. */
    static void stube(Bau b, float a, float c) {
        java.util.Random zf = new java.util.Random(5);
        for (int i = 0; i < 18; i++) b.q(zf.nextBoolean() ? 0x6a4628 : 0x5e3d22, -a + (i + .5f) * a / 9, -.05f, 0, a / 9 - .01f, .1f, c * 2);
        for (int s = -1; s <= 1; s += 2) {
            b.q(0x7a2e2a, s * (a + .05f), 1.6f, 0, .1f, 3.2f, c * 2); b.q(0x7a2e2a, 0, 1.6f, s * (c + .05f), a * 2, 3.2f, .1f);
            b.q(0x4a2c18, s * (a - .02f), .55f, 0, .06f, 1.1f, c * 2); b.q(0x4a2c18, 0, .55f, s * (c - .02f), a * 2, 1.1f, .06f);
            b.q(0x8a5a30, s * (a - .04f), 1.12f, 0, .1f, .06f, c * 2); b.q(0x8a5a30, 0, 1.12f, s * (c - .04f), a * 2, .06f, .1f);
        }
        b.q(0x2a2220, 0, 3.25f, 0, a * 2, .1f, c * 2);
        for (int i = 0; i < 4; i++) b.q(0x4a2c18, 0, 3.1f, -c + c * 2 * (i + .5f) / 4, a * 2, .2f, .14f);
        // Theke hinten rechts mit Flaschenregal
        b.q(0x5a3420, a - .95f, .52f, c - 1.5f, .5f, 1.04f, 2.4f); b.q(0x2e1c10, a - .95f, 1.07f, c - 1.5f, .62f, .06f, 2.5f);
        int[] farben = {0x3a8a48, 0xc88a30, 0x8a2a2a, 0xe0d8b0, 0x3a60a0, 0x6a3a20};
        for (int r = 0; r < 3; r++) {
            b.q(0x3a2416, a - .14f, 1.45f + r * .42f, c - 1.5f, .22f, .04f, 2.3f);
            for (int i = 0; i < 13; i++) { int f = farben[zf.nextInt(6)]; float y = 1.47f + r * .42f, h = .2f + zf.nextFloat() * .08f; b.rohr(f, a - .14f, y, c - 2.5f + i * .165f, .035f, y + h, .035f, 6).rohr(f, a - .14f, y + h, c - 2.5f + i * .165f, .035f, y + h + .08f, .012f, 6); }
        }
        for (int i = 0; i < 3; i++) b.rohr(0x303030, a - 1.7f, 0, c - 2.3f + i * .8f, .16f, .04f, .16f, 8).rohr(0x505050, a - 1.7f, .04f, c - 2.3f + i * .8f, .03f, .72f, .03f, 6).rohr(0x9a2a2a, a - 1.7f, .72f, c - 2.3f + i * .8f, .18f, .8f, .18f, 10);
        // Bilder
        for (int i = 0; i < 3; i++) { float zz = -c + 1 + i * 2; b.q(0x2a1a10, -a + .02f, 1.95f, zz + .9f, .06f, .7f, .95f).q(new int[]{0x5a90c0, 0xc0a050, 0x6a9a58}[i], -a + .06f, 1.95f, zz + .9f, .02f, .58f, .83f).q(0xf0f0f0, -a + .08f, 1.95f, zz + .9f, .01f, .1f, .5f); }
    }

    @Override public void begin() {
        bauen();
        phase = ZIEL; ich = true; fertig = false; versenktIch = versenktEr = 0; stoss = 0; camNeu = true;
        x[0] = 0; z[0] = -BZ / 2;
        int[] reihe = {1, 6, 2, 7, SCHWARZ, 3, 8, 4, 9, 5, 10};
        int k = 0;
        for (int r = 0; r < 5 && k < 11; r++) for (int c = 0; c <= r && k < 11; c++) {
            int i = reihe[k++];
            x[i] = (c - r / 2f) * (R * 2 + .001f) + MathUtils.random(-.0006f, .0006f); z[i] = .55f + r * (R * 1.75f);
        }
        for (int i = 0; i < N; i++) { weg[i] = false; vx[i] = vz[i] = 0; }
        winkel = 0; sag("DU SPIELST ROT", 2.5f);
        netz = Truppe.gegen("billard");
        if (!netz) return;
        ich = Netz.inst.truppe.ichBeginne;
        if (ich) tischSenden(); else phase = WARTEN;
    }

    // ---------------- Gegen einen Mitspieler ----------------
    /** Wer stösst, dessen Tisch gilt. Der andere sieht den gleichen Stoss und bekommt danach die genauen Plätze. */
    private boolean netz;
    /** Jeder sieht seine eigenen Kugeln rot. */
    private static int tausch(int i) { return i == 0 || i == SCHWARZ ? i : i < 6 ? i + 5 : i - 5; }
    private void tischSenden() {
        StringBuilder b = new StringBuilder("T|").append(ich ? 1 : 0).append('|').append(sieger != 0 && phase == ENDE ? sieger : 0).append('|');
        for (int i = 0; i < N; i++) b.append(i > 0 ? ";" : "").append(Math.round(x[i] * 10000)).append(',').append(Math.round(z[i] * 10000)).append(',').append(weg[i] ? 1 : 0);
        Netz.inst.truppe.zug(b.toString());
    }
    private void warten() {
        String[] q = Netz.inst.truppe.zug();
        if (q == null) return;
        switch (q[0]) {
            case "S" -> { winkel = Float.parseFloat(q[1]); stossen(winkel, MathUtils.clamp(Float.parseFloat(q[2]), 0, 6)); }
            case "T" -> {
                String[] k = q[3].split(";");
                for (int i = 0; i < N && i < k.length; i++) { String[] e = k[i].split(","); int j = tausch(i); x[j] = Integer.parseInt(e[0]) / 10000f; z[j] = Integer.parseInt(e[1]) / 10000f; weg[j] = e[2].equals("1"); vx[j] = vz[j] = 0; }
                int s = Integer.parseInt(q[2]);
                if (s != 0) { sieger = 3 - s; phase = ENDE; fertig = true; if (sieger == 1) { w.addMoney(150, "Billard"); Freizeit.billardSiege++; ton("cash", .7f); } mg.save(); return; }
                ich = !q[1].equals("1");
                if (ich) { phase = ZIEL; aufNaechste(); sag("DU BIST DRAN", 1.5f); }
            }
            case "N" -> begin();
            default -> { }
        }
    }

    @Override public void layout(float W, float H) {
        leer();
        if (phase == ENDE) { knoepfeSchluss(W, H); return; }
        ende(W, H);
        if (phase == ZIEL) { Ui.setRect(mg.rLeft, W * .03f, H * .06f, W * .14f, H * .26f); Ui.setRect(mg.rRight, W * .16f, H * .06f, W * .27f, H * .26f); }
        if (phase == ZIEL || phase == KRAFT) Ui.setRect(mg.rMain, W * .68f, H * .06f, W * .97f, H * .28f);
    }

    @Override public void update(float dt) {
        if (meldungT > 0) meldungT -= dt;
        if (netz && !Truppe.gegen("billard")) { netz = false; if (phase == WARTEN) { phase = DENKEN; warte = 1; planen(); } } // er ist gegangen, ein Gast übernimmt
        if (phase == ENDE) {
            if (netz && mg.mainPressed) { Netz.inst.truppe.ichBeginne = !Netz.inst.truppe.ichBeginne; Netz.inst.truppe.zug("N"); }
            if (netz) { String[] q = Netz.inst.truppe.zug(); if (q != null && q[0].equals("N")) { Netz.inst.truppe.ichBeginne = !Netz.inst.truppe.ichBeginne; begin(); return; } }
            schluss(); return;
        }
        if (mg.exitPressed) { onBack(); return; }
        if (stoss > 0) stoss -= dt;
        switch (phase) {
            case ZIEL -> {
                winkel -= mg.dragDx * .0028f * (720f / Math.max(400, com.badlogic.gdx.Gdx.graphics.getHeight()));
                if (mg.leftDown) winkel += .22f * dt;
                if (mg.rightDown) winkel -= .22f * dt;
                if (mg.mainPressed) { phase = KRAFT; kraft = 0; richtung = 1; }
            }
            case KRAFT -> {
                kraft += richtung * dt * .85f;
                if (kraft > 1) { kraft = 1; richtung = -1; } else if (kraft < 0) { kraft = 0; richtung = 1; }
                if (!mg.mainDown) { float k = .35f + kraft * 4.4f; if (netz) Netz.inst.truppe.zug("S|" + winkel + "|" + k); stossen(winkel, k); }
            }
            case ROLLEN -> {
                float rest = Math.min(dt, .05f);
                boolean ruhe = true;
                for (int s = 0; s < 14; s++) ruhe = schritt(rest / 14);
                if (ruhe && (ab += dt) > .35f) auswerten();
            }
            case WARTEN -> warten();
            case DENKEN -> {
                warte -= dt;
                float d = zielWinkel - winkel; d -= MathUtils.PI2 * Math.round(d / MathUtils.PI2);
                winkel += d * Math.min(1, dt * 4);
                if (warte <= 0) { winkel = zielWinkel; stossen(zielWinkel, zielKraft); }
            }
            default -> { }
        }
        kamera(dt);
    }

    private void kamera(float dt) {
        float s = MathUtils.sin(winkel), c = MathUtils.cos(winkel);
        if (phase == ROLLEN || phase == DENKEN || phase == WARTEN) v.set(-2.05f, 2.35f, -.35f); else v.set(x[0] - s * 1.15f, HOCH + .62f, z[0] - c * 1.15f);
        if (phase == ROLLEN || phase == DENKEN || phase == WARTEN) v2.set(.1f, HOCH - .1f, 0); else v2.set(x[0] + s * .75f, HOCH, z[0] + c * .75f);
        float k = camNeu ? 1 : Math.min(1, dt * (phase == ZIEL ? 9 : 4));
        cam.lerp(v, k); blick.lerp(v2, k); camNeu = false;
        kamera(cam.x, cam.y, cam.z, blick.x, blick.y, blick.z, 50);
    }
    private final Vector3 v = new Vector3(), v2 = new Vector3();

    void stossen(float w0, float tempo) {
        vx[0] = MathUtils.sin(w0) * tempo; vz[0] = MathUtils.cos(w0) * tempo;
        phase = ROLLEN; ab = 0; stoss = .25f; weissWeg = schwarzWeg = getroffen = false; versenktIch = versenktEr = 0;
        ton("click", 1);
    }

    /** Ein kleiner Zeitschritt. Gibt true zurück, wenn alles still liegt. */
    boolean schritt(float dt) {
        boolean ruhe = true;
        for (int i = 0; i < N; i++) {
            if (weg[i]) continue;
            float t = (float) Math.sqrt(vx[i] * vx[i] + vz[i] * vz[i]);
            if (t == 0) continue;
            float neu = Math.max(0, t - (.42f + t * .22f) * dt);
            vx[i] *= neu / t; vz[i] *= neu / t; dreh[i] += neu * dt / R;
            if (neu > 0) ruhe = false;
            x[i] += vx[i] * dt; z[i] += vz[i] * dt;
            for (int k = 0; k < 6; k++) {
                float dx = x[i] - LOECHER[k][0], dz = z[i] - LOECHER[k][1];
                if (dx * dx + dz * dz < LOCH * LOCH) { weg[i] = true; vx[i] = vz[i] = 0; versenkt(i); break; }
            }
            if (weg[i]) continue;
            boolean mitte = Math.abs(z[i]) < .062f, ecke = Math.abs(z[i]) > BZ - .07f && Math.abs(x[i]) > BX - .07f;
            if (!mitte && !ecke) {
                if (Math.abs(x[i]) > BX - R && x[i] * vx[i] > 0) { x[i] = Math.signum(x[i]) * (BX - R); bande(t); vx[i] *= -.78f; vz[i] *= .94f; }
                if (Math.abs(z[i]) > BZ - R && z[i] * vz[i] > 0) { z[i] = Math.signum(z[i]) * (BZ - R); bande(t); vz[i] *= -.78f; vx[i] *= .94f; }
            } else { // im Rachen des Lochs halte ich die Kugel nur vom Holz weg
                if (Math.abs(x[i]) > BX + .05f && x[i] * vx[i] > 0) vx[i] *= -.4f;
                if (Math.abs(z[i]) > BZ + .05f && z[i] * vz[i] > 0) vz[i] *= -.4f;
            }
        }
        for (int i = 0; i < N; i++) if (!weg[i]) for (int j = i + 1; j < N; j++) {
            if (weg[j]) continue;
            float dx = x[j] - x[i], dz = z[j] - z[i], d2 = dx * dx + dz * dz;
            if (d2 >= 4 * R * R || d2 < 1e-9f) continue;
            float d = (float) Math.sqrt(d2), nx = dx / d, nz = dz / d, u = (2 * R - d) / 2;
            x[i] -= nx * u; z[i] -= nz * u; x[j] += nx * u; z[j] += nz * u;
            float rel = (vx[i] - vx[j]) * nx + (vz[i] - vz[j]) * nz;
            if (rel <= 0) continue;
            float p = rel * .97f;
            vx[i] -= nx * p; vz[i] -= nz * p; vx[j] += nx * p; vz[j] += nz * p;
            if (i == 0) getroffen = true;
            if (rel > .12f && !stumm) ton("klack", Math.min(1, .15f + rel * .3f));
        }
        return ruhe;
    }
    boolean stumm;
    private void bande(float t) { if (t > .5f && !stumm) ton("step", Math.min(.5f, t * .12f)); }

    private void versenkt(int i) {
        if (!stumm) ton("versenkt", .9f);
        if (i == 0) weissWeg = true; else if (i == SCHWARZ) schwarzWeg = true; else if (i < 6) versenktIch++; else versenktEr++;
    }

    int rest(boolean meine) { int n = 0; for (int i = meine ? 1 : 6, e = i + 5; i < e; i++) if (!weg[i]) n++; return n; }

    private void auswerten() {
        if (netz && !ich) { phase = WARTEN; return; }
        if (schwarzWeg) {
            boolean alle = rest(ich) == 0 && !weissWeg && (ich ? versenktIch : versenktEr) == 0;
            sieger = alle == ich ? 1 : 2;
            phase = ENDE; fertig = true;
            if (sieger == 1) { w.addMoney(150, "Billard"); Freizeit.billardSiege++; ton("cash", .7f); }
            mg.save();
            if (netz) tischSenden();
            return;
        }
        boolean weiter = (ich ? versenktIch : versenktEr) > 0 && !weissWeg;
        if (weissWeg) {
            weg[0] = false; vx[0] = vz[0] = 0; x[0] = 0; z[0] = -BZ / 2;
            for (int v = 0; v < 40 && !platz(); v++) { x[0] = MathUtils.random(-.4f, .4f); z[0] = MathUtils.random(-1f, -.3f); }
            sag("WEISSE VERSENKT", 1.8f);
        } else if (!getroffen) sag("NICHTS GETROFFEN", 1.6f);
        else if (weiter) sag(ich ? "GUT! DU BIST NOCHMALS DRAN" : "DER GEGNER DARF NOCHMALS", 1.6f);
        else sag(ich ? "DER GEGNER IST DRAN" : "DU BIST DRAN", 1.5f);
        if (!weiter) ich = !ich;
        if (netz) tischSenden();
        if (ich) { phase = ZIEL; aufNaechste(); } else if (netz) phase = WARTEN; else { phase = DENKEN; warte = 1.5f; planen(); }
    }
    private boolean platz() { for (int i = 1; i < N; i++) if (!weg[i] && Vector3.dst2(x[0], 0, z[0], x[i], 0, z[i]) < 4.4f * R * R) return false; return true; }

    /** Zielt grob auf die nächste eigene Kugel, damit ich nicht erst den ganzen Tisch drehen muss. */
    private void aufNaechste() {
        float best = 99; boolean sch = rest(true) == 0;
        for (int i = 1; i < N; i++) {
            if (weg[i] || (sch ? i != SCHWARZ : i > 5)) continue;
            float d = Vector3.dst(x[0], 0, z[0], x[i], 0, z[i]) + (frei(x[0], z[0], x[i], z[i], i) ? 0 : 5);
            if (d < best) { best = d; winkel = MathUtils.atan2(x[i] - x[0], z[i] - z[0]); }
        }
    }

    /** Liegt auf dem Weg von a nach b eine andere Kugel als die erlaubte? */
    private boolean frei(float ax, float az, float bx, float bz, int erlaubt) {
        float dx = bx - ax, dz = bz - az, l2 = dx * dx + dz * dz;
        for (int i = 1; i < N; i++) {
            if (weg[i] || i == erlaubt) continue;
            float t = MathUtils.clamp(((x[i] - ax) * dx + (z[i] - az) * dz) / l2, 0, 1), ex = ax + dx * t - x[i], ez = az + dz * t - z[i];
            if (ex * ex + ez * ez < 4 * R * R) return false;
        }
        return true;
    }

    /** Der Gegner sucht den einfachsten Stoss ins Loch und zielt nicht ganz genau. */
    private void planen() {
        float best = -1; boolean sch = rest(false) == 0;
        for (int i = 6; i < N; i++) {
            if (weg[i] || (sch ? i != SCHWARZ : i == SCHWARZ)) continue;
            for (float[] o : LOECHER) {
                float dx = o[0] - x[i], dz = o[1] - z[i], d = (float) Math.sqrt(dx * dx + dz * dz), gx = x[i] - dx / d * 2 * R, gz = z[i] - dz / d * 2 * R;
                float ax = gx - x[0], az = gz - z[0], a = (float) Math.sqrt(ax * ax + az * az), schnitt = (ax * dx + az * dz) / (a * d);
                if (schnitt < .25f || Math.abs(gx) > BX || Math.abs(gz) > BZ) continue;
                if (!frei(x[0], z[0], gx, gz, i) || !frei(x[i], z[i], o[0], o[1], i)) continue;
                if (o[1] == 0 && Math.abs(dx) < Math.abs(dz) * .8f) continue;
                float wert = schnitt / (1 + a * .4f + d * .7f);
                if (wert > best) { best = wert; zielWinkel = MathUtils.atan2(ax, az); zielKraft = MathUtils.clamp(1.25f + a * .5f + d * 1.1f / schnitt, 1.3f, 4); }
            }
        }
        if (best < 0) {
            float nah = 99;
            for (int i = 6; i < N; i++) {
                if (weg[i] || (sch ? i != SCHWARZ : i == SCHWARZ)) continue;
                float d = Vector3.dst(x[0], 0, z[0], x[i], 0, z[i]) + (frei(x[0], z[0], x[i], z[i], i) ? 0 : 5);
                if (d < nah) { nah = d; zielWinkel = MathUtils.atan2(x[i] - x[0], z[i] - z[0]); }
            }
            zielKraft = 2.2f;
        }
        zielWinkel += (float) w.rnd.nextGaussian() * .014f;
    }

    @Override void bild(RenderContext ctx) {
        zeichne(ctx, raum, 0, 0, 0);
        for (int i = 0; i < N; i++) {
            if (weg[i]) continue;
            ModelInstance m = kugeln[i];
            m.transform.setToTranslation(ox + x[i], oy + HOCH + R, oz + z[i]);
            float t = (float) Math.sqrt(vx[i] * vx[i] + vz[i] * vz[i]);
            if (dreh[i] != 0) m.transform.rotateRad(t > .01f ? vz[i] / t : 1, 0, t > .01f ? -vx[i] / t : 0, dreh[i] % MathUtils.PI2);
            ctx.batch.render(m, licht);
        }
        if (phase == ENDE) return;
        float s = MathUtils.sin(winkel), c = MathUtils.cos(winkel);
        if (phase == ZIEL || phase == KRAFT) ziellinie(ctx, s, c);
        if (phase != ROLLEN || stoss > 0) {
            float zug = phase == KRAFT ? kraft * .3f : phase == DENKEN ? .08f + .08f * MathUtils.sin(warte * 5) : phase == ROLLEN ? -.12f : 0;
            queue.transform.setToTranslation(ox + x[0] - s * zug, oy + HOCH + R + .012f, oz + z[0] - c * zug).rotateRad(Vector3.Y, winkel).rotate(Vector3.X, 5);
            if (phase != ROLLEN) ctx.batch.render(queue, licht);
        }
    }

    /** Hilfslinie bis zur ersten Kugel, mit der Richtung, in die sie wegrollt. */
    private void ziellinie(RenderContext ctx, float s, float c) {
        float weit = 9; int k = -1;
        for (int i = 1; i < N; i++) {
            if (weg[i]) continue;
            float dx = x[i] - x[0], dz = z[i] - z[0], l = dx * s + dz * c, q2 = dx * dx + dz * dz - l * l;
            if (l <= 0 || q2 > 4 * R * R) continue;
            float t = l - (float) Math.sqrt(4 * R * R - q2);
            if (t < weit) { weit = t; k = i; }
        }
        float rand = Math.min(s == 0 ? 9 : ((s > 0 ? BX - R : R - BX) - x[0]) / s, c == 0 ? 9 : ((c > 0 ? BZ - R : R - BZ) - z[0]) / c);
        if (rand < weit) { weit = rand; k = -1; }
        float gx = x[0] + s * weit, gz = z[0] + c * weit, y = HOCH + .012f;
        strich(ctx, linie, x[0] + s * R, z[0] + c * R, gx, gz, y, .006f);
        for (int i = 0; i < 10; i++) { float a = i * MathUtils.PI2 / 10, b = a + .5f; strich(ctx, ring, gx + MathUtils.sin(a) * R, gz + MathUtils.cos(a) * R, gx + MathUtils.sin(b) * R, gz + MathUtils.cos(b) * R, y, .005f); }
        if (k > 0) { float dx = (x[k] - gx) / (2 * R), dz = (z[k] - gz) / (2 * R); strich(ctx, ring, x[k] + dx * R, z[k] + dz * R, x[k] + dx * .34f, z[k] + dz * .34f, y, .006f); }
    }

    @Override public void draw(Hud hud) {
        float W = hud.W(), H = hud.H();
        if (phase == ENDE) {
            boolean g = sieger == 1;
            tafel(hud, g ? "GEWONNEN!" : "VERLOREN", g ? Ui.GOLD : Ui.RED, g ? "DIE SCHWARZE IST DRIN" : !ich ? "DER GEGNER WAR SCHNELLER" : "DIE SCHWARZE FIEL ZU FRÜH", g ? "GEWINN: 150 CHF" : "DAS SPIEL WAR GRATIS", "SIEGE BISHER: " + Freizeit.billardSiege, "NOCHMAL");
            return;
        }
        kopf(hud, "ROT (DU): " + rest(true) + "     BLAU: " + rest(false), rest(true) == 0 && ich ? "JETZT DIE SCHWARZE" : ich ? "VERSENKE DIE ROTEN KUGELN" : netz ? Netz.inst.truppe.gegnerName() + " SPIELT" : "DER GEGNER SPIELT");
        Ui.button(hud, mg.rExit, "ENDE", false, false, .8f);
        if (phase == ZIEL) {
            Ui.button(hud, mg.rLeft, "<", mg.leftDown, false, 1.4f); Ui.button(hud, mg.rRight, ">", mg.rightDown, false, 1.4f);
            Ui.button(hud, mg.rMain, "STOSSEN (HALTEN)", false, true, .8f);
            hud.drawText("WISCHEN = ZIELEN", W * .48f, H * .13f, .7f, Ui.WHITE, 1);
        } else if (phase == KRAFT) {
            Ui.button(hud, mg.rMain, "LOSLASSEN!", true, true, .9f);
            Ui.meter(hud, W * .3f, H * .1f, W * .34f, H * .06f, kraft, -1, 0, false);
        }
        meldung(hud);
    }
}
