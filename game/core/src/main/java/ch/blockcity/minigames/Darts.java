package ch.blockcity.minigames;

import ch.blockcity.netz.Netz;
import ch.blockcity.netz.Truppe;
import ch.blockcity.render.RenderContext;
import ch.blockcity.ui.Hud;
import ch.blockcity.weltraum.Bau;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Darts 301 gegen einen Gast. Ich ziele mit dem Finger, die Hand zittert, je länger ich ruhig halte, desto weniger. */
final class Darts extends Buehne {
    static final int[] ZAHLEN = {20, 1, 18, 4, 13, 6, 10, 15, 2, 17, 3, 19, 7, 16, 8, 11, 14, 9, 12, 5};
    /** Ringe in Metern: Bull, Single Bull, Triple innen und aussen, Double innen und aussen. Die Scheibe ist etwas grösser als in echt. */
    static final float BULL = .013f, HALB = .03f, T0 = .135f, T1 = .155f, D0 = .222f, D1 = .242f, TAFEL_Z = 2.4f, TAFEL_Y = 1.7f;
    static final int ZIEL = 0, FLUG = 1, SCHAUEN = 2, GEGNER = 3, ENDE = 4;

    int phase, wurf, stecken, punkteIch, punkteEr, vorher, runde, wert, sieger;
    boolean ich;
    float zx, zy, ruhe, t, flug, warte, zielX, zielY;
    final float[] px = new float[3], py = new float[3];
    private String was = "", letzte = "";
    private ModelInstance raum, scheibe, pfeilIch, pfeilEr, faden;

    Darts(Minigames mg) { super(mg); }

    /** Punkte an der Stelle (x, y) ab der Mitte der Scheibe. */
    static int punkte(float x, float y) {
        float r = (float) Math.sqrt(x * x + y * y);
        if (r < BULL) return 50;
        if (r < HALB) return 25;
        if (r > D1) return 0;
        int z = zahl(x, y);
        return r >= D0 ? 2 * z : r >= T0 && r < T1 ? 3 * z : z;
    }
    static int zahl(float x, float y) { return ZAHLEN[Math.floorMod(Math.round(MathUtils.atan2(x, y) * 20 / MathUtils.PI2), 20)]; }

    private void bauen() {
        if (raum != null) return;
        Bau b = new Bau();
        Billard.stube(b, 3, 2.6f);
        b.q(0x24201e, 0, TAFEL_Y, 2.52f, 1.05f, 1.05f, .05f).q(0xd8c060, 0, .012f, .03f, .9f, .01f, .04f).q(0x2a3a2e, 0, .008f, 1.2f, .8f, .01f, 2.4f);
        for (int s = -1; s <= 1; s += 2) b.q(0x7a4a28, s * .56f, TAFEL_Y, 2.5f, .07f, 1.2f, .08f).q(0x7a4a28, 0, TAFEL_Y + s * .56f, 2.5f, 1.19f, .07f, .08f);
        b.q(0x182a20, -1.15f, TAFEL_Y, 2.52f, .7f, .9f, .04f).q(0x8a5a30, -1.15f, TAFEL_Y + .47f, 2.51f, .76f, .05f, .06f).q(0x8a5a30, -1.15f, TAFEL_Y - .47f, 2.51f, .76f, .05f, .06f);
        raum = new ModelInstance(b.modell(Bau.glatt()));
        // Scheibe: zwanzig Felder mit Ringen, von vorne (aus -Z) gesehen
        b.rohr(0x121212, 0, 0, 0, .3f, .03f, .3f, 40);
        ring(b, 0, BULL, 0xc02a22, 0xc02a22); ring(b, BULL, HALB, 0x1f8a48, 0x1f8a48);
        ring(b, HALB, T0, 0x18181a, 0xe8dcb8); ring(b, T0, T1, 0xc02a22, 0x1f8a48); ring(b, T1, D0, 0x18181a, 0xe8dcb8); ring(b, D0, D1, 0xc02a22, 0x1f8a48);
        scheibe = new ModelInstance(b.modell(Bau.glatt()));
        pfeilIch = pfeil(0xd83028); pfeilEr = pfeil(0x3060d8);
        faden = leuchtklotz(0xffe060);
    }
    /** Liegend gebaut (y zeigt zum Werfer), beim Zeichnen stelle ich die Scheibe auf. */
    private static void ring(Bau b, float r0, float r1, int f0, int f1) {
        for (int i = 0; i < 20; i++) for (int k = 0; k < 3; k++) {
            float a = (i - .5f + k / 3f) * MathUtils.PI2 / 20, c = a + MathUtils.PI2 / 60, y = .034f;
            float sa = -MathUtils.sin(a), ca = MathUtils.cos(a), sc = -MathUtils.sin(c), cc = MathUtils.cos(c);
            b.farbe(i % 2 == 0 ? f0 : f1).viereck(sa * r0, y, ca * r0, sc * r0, y, cc * r0, sc * r1, y, cc * r1, sa * r1, y, ca * r1);
        }
    }
    private static ModelInstance pfeil(int f) {
        Bau b = new Bau().q(0xc8c8d0, 0, 0, -.02f, .004f, .004f, .04f).q(0xb09040, 0, 0, -.07f, .013f, .013f, .06f).q(0x303030, 0, 0, -.125f, .006f, .006f, .05f);
        return new ModelInstance(b.q(f, 0, 0, -.165f, .045f, .003f, .045f).q(f, 0, 0, -.165f, .003f, .045f, .045f).modell(Bau.glatt()));
    }

    @Override public void begin() {
        bauen();
        punkteIch = punkteEr = 301; runde = 1; fertig = false; letzte = "";
        netz = Truppe.gegen("darts");
        neu(!netz || Netz.inst.truppe.ichBeginne);
        sag("VON 301 GENAU AUF NULL", 2.5f);
    }
    /** Spiele ich gegen einen Mitspieler? Dann kommen seine Würfe über das Netz. */
    private boolean netz;
    private void neu(boolean dran) {
        ich = dran; wurf = stecken = 0; phase = dran ? ZIEL : GEGNER; warte = 1.1f; vorher = dran ? punkteIch : punkteEr; ruhe = 0; zx = 0; zy = 0; was = "";
    }

    @Override public void layout(float W, float H) {
        leer();
        if (phase == ENDE) { knoepfeSchluss(W, H); return; }
        ende(W, H);
        if (phase == ZIEL) Ui.setRect(mg.rMain, W * .72f, H * .06f, W * .97f, H * .32f);
    }

    private float zitter(boolean waag) {
        float a = MathUtils.lerp(.05f, .011f, Math.min(1, ruhe / 1.3f)) + Math.max(0, ruhe - 5) * .008f;
        return a * (waag ? MathUtils.sin(t * 2.3f) + .45f * MathUtils.sin(t * 5.1f) : MathUtils.cos(t * 1.9f) + .45f * MathUtils.sin(t * 4.3f)) * .7f;
    }

    @Override public void update(float dt) {
        t += dt;
        if (meldungT > 0) meldungT -= dt;
        if (netz && !Truppe.gegen("darts")) netz = false;
        if (phase == ENDE) {
            if (netz && mg.mainPressed) { Netz.inst.truppe.ichBeginne = !Netz.inst.truppe.ichBeginne; Netz.inst.truppe.zug("N"); }
            if (netz) { String[] q = Netz.inst.truppe.zug(); if (q != null && q[0].equals("N")) { Netz.inst.truppe.ichBeginne = !Netz.inst.truppe.ichBeginne; begin(); return; } }
            schluss(); return;
        }
        if (mg.exitPressed) { onBack(); return; }
        kamera(0, TAFEL_Y + .02f, .35f, 0, TAFEL_Y, TAFEL_Z, phase == GEGNER ? 24 : 20);
        switch (phase) {
            case ZIEL -> {
                float k = .62f / Math.max(300, com.badlogic.gdx.Gdx.graphics.getHeight());
                float bx = mg.dragDx * k, by = mg.dragDy * k;
                if (mg.leftDown) bx -= .15f * dt;
                if (mg.rightDown) bx += .15f * dt;
                zx = MathUtils.clamp(zx + bx, -.3f, .3f); zy = MathUtils.clamp(zy + by, -.3f, .3f);
                ruhe = Math.max(0, ruhe + dt - (Math.abs(bx) + Math.abs(by)) * 6);
                if (mg.mainPressed) {
                    float a = Math.round((zx + zitter(true) + (float) w.rnd.nextGaussian() * .004f) * 10000) / 10000f, b = Math.round((zy + zitter(false) + (float) w.rnd.nextGaussian() * .004f) * 10000) / 10000f;
                    if (netz) Netz.inst.truppe.zug("W|" + a + "|" + b);
                    werfen(a, b);
                }
            }
            case GEGNER -> { if (netz) { String[] q = Netz.inst.truppe.zug(); if (q != null && q[0].equals("W")) werfen(MathUtils.clamp(Float.parseFloat(q[1]), -1, 1), MathUtils.clamp(Float.parseFloat(q[2]), -1, 1)); } else if ((warte -= dt) <= 0) { zielGegner(); werfen(zielX + (float) w.rnd.nextGaussian() * .034f, zielY + (float) w.rnd.nextGaussian() * .034f); } }
            case FLUG -> { flug += dt / .22f; if (flug >= 1) steckt(); }
            case SCHAUEN -> {
                if ((warte -= dt) > 0) return;
                if (sieger != 0) {
                    phase = ENDE; fertig = true;
                    if (sieger == 1) { w.addMoney(120, "Darts"); Freizeit.dartSiege++; if (Freizeit.dartRunden == 0 || runde < Freizeit.dartRunden) Freizeit.dartRunden = runde; ton("cash", .7f); }
                    mg.save();
                } else if (wurf >= 3) { if (!ich) runde++; neu(!ich); }
                else { phase = ich ? ZIEL : GEGNER; warte = .55f; ruhe = 0; }
            }
            default -> { }
        }
    }

    /** Der Gegner spielt auf die dreifache 20 und am Schluss auf das passende Feld. */
    private void zielGegner() {
        int p = punkteEr;
        float r = (T0 + T1) / 2; int z = 20;
        if (p <= 20) { z = p; r = (T1 + D0) / 2; } else if (p <= 40 && p % 2 == 0) { z = p / 2; r = (D0 + D1) / 2; } else if (p < 60) { z = Math.min(20, p - 20); r = (T1 + D0) / 2; }
        int i = 0; while (ZAHLEN[i] != z) i++;
        float a = i * MathUtils.PI2 / 20;
        zielX = MathUtils.sin(a) * r; zielY = MathUtils.cos(a) * r;
    }

    void werfen(float x, float y) { px[wurf] = x; py[wurf] = y; flug = 0; phase = FLUG; ton("schwung", .5f); }

    private void steckt() {
        wert = punkte(px[wurf], py[wurf]);
        float r = (float) Math.sqrt(px[wurf] * px[wurf] + py[wurf] * py[wurf]);
        int z = zahl(px[wurf], py[wurf]);
        was = wert == 50 ? "BULL! 50" : wert == 0 ? "DANEBEN" : r >= D0 ? "DOPPEL " + z : r >= T0 && r < T1 ? "DREIFACH " + z : "" + wert;
        stecken = ++wurf; sieger = 0;
        ton("dart", .9f);
        int p = (ich ? punkteIch : punkteEr) - wert;
        warte = ich ? .7f : .5f;
        if (p < 0) { p = vorher; wurf = 3; sag("ÜBERWORFEN, ZURÜCK AUF " + vorher, 2); warte = 1.6f; }
        else if (p == 0) { sieger = ich ? 1 : 2; warte = 1.2f; }
        else if (wurf == 3) { letzte = (ich ? "DU: " : "GEGNER: ") + (vorher - p); warte = 1.2f; }
        if (ich) punkteIch = p; else punkteEr = p;
        phase = SCHAUEN;
    }

    @Override void bild(RenderContext ctx) {
        zeichne(ctx, raum, 0, 0, 0);
        scheibe.transform.setToTranslation(ox, oy + TAFEL_Y, oz + TAFEL_Z + .06f).rotate(Vector3.X, -90);
        ctx.batch.render(scheibe, licht);
        ModelInstance m = ich ? pfeilIch : pfeilEr;
        for (int i = 0; i < stecken; i++) pfeilBei(ctx, m, px[i], py[i], TAFEL_Z + .04f, 4 + i * 3);
        if (phase == FLUG) { float f = flug; pfeilBei(ctx, m, px[wurf] * f + .12f * (1 - f), py[wurf] * f - .12f * (1 - f) + .12f * f * (1 - f), .7f + (TAFEL_Z - .66f) * f, 10 - 14 * f); }
    }
    /** Die Kamera schaut nach +Z, darum liegt rechts auf dem Bildschirm bei -X. */
    private void pfeilBei(RenderContext ctx, ModelInstance m, float x, float y, float z, float neig) {
        m.transform.setToTranslation(ox - x, oy + TAFEL_Y + y, oz + z).rotate(Vector3.X, neig);
        ctx.batch.render(m, licht);
    }

    @Override public void draw(Hud hud) {
        float W = hud.W(), H = hud.H();
        if (phase == ENDE) {
            boolean g = sieger == 1;
            tafel(hud, g ? "GEWONNEN!" : "VERLOREN", g ? Ui.GOLD : Ui.RED, g ? "IN " + runde + " RUNDEN AUF NULL" : "DIR FEHLTEN " + punkteIch + " PUNKTE", g ? "GEWINN: 120 CHF" : "DAS SPIEL WAR GRATIS",
                    "SIEGE BISHER: " + Freizeit.dartSiege + (Freizeit.dartRunden > 0 ? "   REKORD: " + Freizeit.dartRunden + " RUNDEN" : ""), "NOCHMAL");
            return;
        }
        for (int i = 0; i < 20; i++) {
            float a = i * MathUtils.PI2 / 20;
            Vector3 p = schirm(-MathUtils.sin(a) * .272f, TAFEL_Y + MathUtils.cos(a) * .272f, TAFEL_Z);
            hud.drawText(String.valueOf(ZAHLEN[i]), p.x, p.y + hud.textHeight(.8f) / 2, .8f, Ui.WHITE, 1);
        }
        kopf(hud, "DU: " + punkteIch + "     GEGNER: " + punkteEr, (ich ? "DEIN WURF " : "GEGNER, WURF ") + Math.min(3, wurf + 1) + "/3" + (letzte.isEmpty() ? "" : "     ZULETZT " + letzte));
        Ui.button(hud, mg.rExit, "ENDE", false, false, .8f);
        if (phase == ZIEL) {
            Vector3 p = schirm(-(zx + zitter(true)), TAFEL_Y + zy + zitter(false), TAFEL_Z);
            float l = H * .035f, d = Math.max(2, H * .005f), a = Math.min(1, .4f + ruhe * .5f);
            hud.box(p.x - l, p.y - d / 2, l * .7f, d, 1, .85f, .2f, a); hud.box(p.x + l * .3f, p.y - d / 2, l * .7f, d, 1, .85f, .2f, a);
            hud.box(p.x - d / 2, p.y - l, d, l * .7f, 1, .85f, .2f, a); hud.box(p.x - d / 2, p.y + l * .3f, d, l * .7f, 1, .85f, .2f, a);
            hud.box(p.x - d / 2, p.y - d / 2, d, d, 1, .2f, .2f, 1);
            Ui.button(hud, mg.rMain, "WERFEN", false, true, 1);
            hud.drawText("WISCHEN = ZIELEN. KURZ RUHIG HALTEN, DANN WERFEN.", W * .4f, H * .08f, .65f, Ui.WHITE, 1);
        } else if (phase == SCHAUEN) hud.drawText(was, W / 2, H * .2f, 1.5f, Ui.GOLD, 1);
        meldung(hud);
    }
}
