package ch.blockcity.minigames;

import ch.blockcity.render.RenderContext;
import ch.blockcity.ui.Hud;
import ch.blockcity.weltraum.Bau;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/**
 * Boxkampf aus der Ich-Sicht. Der Gegner holt sichtbar aus, ich weiche auf die andere Seite aus und schlage dann zurück.
 * Vier Gegner warten der Reihe nach, der letzte ist der Meister.
 */
final class Boxen extends Buehne {
    static final int LAUERN = 0, AUSHOLEN = 1, HIEB = 2, OFFEN = 3, BODEN = 4;
    static final String[] NAMEN = {"RÖBI DER BÄCKER", "EISEN-EDI", "DIE LAWINE", "MEISTER MURMEL"};
    private static final int[] HAUT = {0xe8b890, 0xc88a60, 0xf0c8a0, 0x8a5a3a}, HOSE = {0xe8e0d0, 0x4a5a70, 0x3aa0d8, 0xd8b030}, SCHUH = {0x6a4a30, 0x202428, 0xf0f0f4, 0xa02020}, HAAR = {0x6a4a2a, 0x202020, 0xf0e0a0, 0x101010};
    private static final float[] LEBEN = {70, 95, 120, 150}, ZEIT = {.85f, .68f, .54f, .44f}, PAUSE = {1.3f, 1f, .8f, .6f}, WUCHT = {9, 12, 15, 17}, KETTE = {0, .25f, .4f, .55f}, FINTE = {0, 0, .18f, .3f};
    private static final int[] LOHN = {200, 400, 700, 1200};

    int gegner, zustand, seite, treffer, sieger, lohn;
    float er, ich, erMax, zt, dauer, weich, weichT, sperre, luft, schlagT, schlagWart, wackel, rot, ab, kampfzeit, kopfRuck;
    boolean deckung, finte, schlagRechts, gezaehlt, aufgestanden;
    private boolean linksVor, rechtsVor;
    private ModelInstance raum, rumpf, kopf, handschuh, meiner, arm, meinArm, bein;
    private int gebaut = -1;
    private final Vector3 l = new Vector3(), r = new Vector3();

    Boxen(Minigames mg) { super(mg); }

    private void bauen() {
        if (raum == null) {
            Bau b = new Bau();
            java.util.Random zf = new java.util.Random(3);
            b.q(0xd8d4c4, 0, -.05f, 1.2f, 6, .1f, 6).q(0x2a50a0, 0, -.6f, 1.2f, 6.3f, 1, 6.3f).q(0x24222a, 0, -1.15f, 3, 30, .1f, 26);
            b.farbe(0xc03028); b.rohr(0xc03028, 0, .002f, 1.2f, 1.1f, .004f, 1.1f, 28).rohr(0xd8d4c4, 0, .004f, 1.2f, .95f, .006f, .95f, 28);
            for (int s = -1; s <= 1; s += 2) for (int e = -1; e <= 1; e += 2) b.q(e > 0 ? s > 0 ? 0xd03030 : 0xf0f0f0 : 0x3060d0, s * 2.9f, .75f, 1.2f + e * 2.9f, .16f, 1.5f, .16f);
            int[] seil = {0xe8e8e8, 0xd03030, 0xe8e8e8};
            for (int k = 0; k < 3; k++) for (int s = -1; s <= 1; s += 2) { b.q(seil[k], 0, .5f + k * .42f, 1.2f + s * 2.9f, 5.7f, .045f, .045f); b.q(seil[k], s * 2.9f, .5f + k * .42f, 1.2f, .045f, .045f, 5.7f); }
            // Publikum auf drei Stufen hinter dem Ring und auf beiden Seiten
            int[] pull = {0xa03030, 0x305a90, 0x3a7a4a, 0xc0a040, 0x7a4a90, 0x505058, 0xd0d0d0};
            for (int reihe = 0; reihe < 4; reihe++) {
                float y = -1.1f + reihe * .55f, zz = 6 + reihe * 1.1f;
                b.q(0x34303a, 0, y - .25f, zz, 22, .5f, 1.1f);
                for (int i = 0; i < 24; i++) if (zf.nextFloat() < .88f) mensch(b, -10 + i * .87f + zf.nextFloat() * .2f, y, zz, pull[zf.nextInt(7)], zf);
                for (int s = -1; s <= 1; s += 2) {
                    float xx = s * (5.4f + reihe * 1.1f);
                    b.q(0x34303a, xx, y - .25f, 1, 1.1f, .5f, 9.6f);
                    for (int i = 0; i < 10; i++) if (zf.nextFloat() < .85f) mensch(b, xx, y, -3.4f + i * .93f, pull[zf.nextInt(7)], zf);
                }
            }
            b.q(0x17151c, 0, 3, 11.5f, 30, 9, .2f).q(0x17151c, 11, 3, 3, .2f, 9, 24).q(0x17151c, -11, 3, 3, .2f, 9, 24).q(0x100f14, 0, 7, 3, 30, .1f, 26);
            b.q(0x30303a, 0, 4.6f, 1.2f, 4, .1f, .1f).q(0x30303a, 0, 4.6f, 3.2f, 4, .1f, .1f);
            com.badlogic.gdx.graphics.g3d.utils.ModelBuilder mb = new com.badlogic.gdx.graphics.g3d.utils.ModelBuilder(); mb.begin();
            b.teil(mb, "halle", Bau.glatt());
            for (int i = -1; i <= 1; i++) for (int e = 0; e < 2; e++) b.q(0xfff4d0, i * 1.5f, 4.45f, 1.2f + e * 2, .6f, .2f, .4f);
            b.q(0xf0c030, 0, 4.3f, 11.3f, 7, 1.1f, .1f); b.teil(mb, "licht", Bau.leuchten(.7f, .66f, .5f));
            String[] text = {"##.  ### #.#", "#.#  #.# #.#", "##.  #.# .#.", "#.#  #.# #.#", "##.  ### #.#"}; // BOX aus Klötzen, links liegt bei +X
            for (int z = 0; z < 5; z++) for (int k = 0; k < text[z].length(); k++) if (text[z].charAt(k) == '#') b.q(0x17151c, 1.1f - k * .2f, 4.64f - z * .17f, 11.22f, .2f, .17f, .08f);
            b.teil(mb, "schrift", Bau.glatt());
            raum = new ModelInstance(mb.end());
            meiner = new ModelInstance(new Bau().kugel((x, y, z) -> z < -.75f ? 0xf0f0f0 : 0xd02820, 0, 0, 0, .115f, .95f, 12, 9, -1).kugel((x, y, z) -> 0xb82018, 0, .02f, -.02f, .1f, 1.1f, 10, 8, -1).q(0xf0f0f0, 0, 0, -.13f, .15f, .15f, .08f).modell(Bau.glatt()));
            meinArm = new ModelInstance(new Bau().q(0xd8a880, 0, 0, -.5f, .1f, .1f, 1).modell(Bau.glatt()));
        }
        if (gebaut == gegner) return;
        gebaut = gegner;
        int h = HAUT[gegner], ho = HOSE[gegner];
        float breit = 1 + gegner * .07f;
        Bau b = new Bau();
        b.q(h, 0, .3f, 0, .5f * breit, .34f, .26f).q(h, 0, .06f, 0, .4f * breit, .24f, .23f).q(heller(h, .9f), 0, .16f, -.131f, .02f, .3f, .01f).q(heller(h, .92f), 0, .2f, -.132f, .34f * breit, .015f, .01f);
        for (int s = -1; s <= 1; s += 2) b.q(heller(h, 1.04f), s * .12f * breit, .3f, -.13f, .2f * breit, .16f, .03f).kugel((x, y, z) -> h, s * .3f * breit, .4f, 0, .12f, 1, 10, 8, -1);
        b.q(ho, 0, -.16f, 0, .44f * breit, .3f, .27f).q(0xf4f4f0, 0, -.03f, 0, .45f * breit, .08f, .28f).q(h, 0, .52f, 0, .16f, .12f, .16f);
        if (gegner == 3) b.q(0xf0c030, 0, -.04f, -.15f, .22f, .15f, .02f);
        rumpf = new ModelInstance(b.modell(Bau.glatt()));
        b.q(h, 0, .14f, 0, .25f, .29f, .26f).q(heller(h, .88f), 0, .12f, -.145f, .055f, .08f, .05f).q(0x7a3a30, 0, .045f, -.132f, .1f, .022f, .01f);
        for (int s = -1; s <= 1; s += 2) b.q(0xffffff, s * .06f, .175f, -.132f, .055f, .035f, .01f).q(0x20140c, s * .055f, .172f, -.138f, .024f, .03f, .01f).q(HAAR[gegner], s * .06f, .215f, -.134f, .07f, .018f, .02f).q(heller(h, .92f), s * .135f, .14f, 0, .03f, .08f, .07f);
        if (gegner == 0) b.q(0xf8f8f4, 0, .34f, 0, .29f, .13f, .3f).q(0xf8f8f4, 0, .43f, .01f, .34f, .12f, .34f).q(HAAR[0], 0, .075f, -.137f, .13f, .025f, .02f);
        else if (gegner == 1) b.q(HAAR[1], 0, .06f, -.02f, .262f, .12f, .235f).q(0x7a3a30, 0, .06f, -.139f, .1f, .022f, .01f);
        else if (gegner == 2) b.q(HAAR[2], 0, .3f, .01f, .27f, .06f, .28f).q(HAAR[2], 0, .16f, .14f, .27f, .3f, .04f).q(HAAR[2], 0, .02f, .17f, .1f, .25f, .06f);
        else b.q(HAAR[3], 0, .3f, .02f, .07f, .12f, .26f).q(0xf0c030, 0, .25f, 0, .262f, .035f, .272f);
        kopf = new ModelInstance(b.modell(Bau.glatt()));
        int hs = SCHUH[gegner];
        handschuh = new ModelInstance(b.kugel((x, y, z) -> hs, 0, 0, 0, .13f, .95f, 12, 9, -1).q(0xf4f4f0, 0, 0, .13f, .16f, .16f, .07f).modell(Bau.glatt()));
        arm = new ModelInstance(b.q(h, 0, 0, 0, .11f, .11f, 1).modell(Bau.glatt()));
        bein = new ModelInstance(b.q(h, 0, -.28f, 0, .15f, .5f, .16f).q(ho, 0, -.06f, 0, .19f, .2f, .22f).q(hs, 0, -.62f, -.02f, .15f, .26f, .2f).q(hs, 0, -.72f, -.06f, .15f, .08f, .3f).modell(Bau.glatt()));
    }
    private static void mensch(Bau b, float x, float y, float z, int f, java.util.Random zf) {
        int haut = zf.nextInt(3) == 0 ? 0x9a6a48 : 0xe0b490, haar = new int[]{0x2a1a10, 0x6a4a2a, 0xd0b060, 0x707070}[zf.nextInt(4)];
        float h = zf.nextFloat() * .15f;
        b.q(f, x, y + .5f + h, z, .42f, .6f, .26f).q(haut, x, y + .93f + h, z, .22f, .24f, .22f).q(haar, x, y + 1.06f + h, z, .24f, .08f, .24f);
        if (zf.nextInt(4) == 0) for (int s = -1; s <= 1; s += 2) b.q(f, x + s * .24f, y + 1.05f + h, z, .1f, .5f, .12f).q(haut, x + s * .24f, y + 1.34f + h, z, .1f, .1f, .1f);
    }
    static int heller(int f, float k) { return Math.min(255, (int) ((f >> 16 & 255) * k)) << 16 | Math.min(255, (int) ((f >> 8 & 255) * k)) << 8 | Math.min(255, (int) ((f & 255) * k)); }

    @Override public void begin() {
        gegner = Math.min(3, Freizeit.boxStufe);
        bauen();
        er = erMax = LEBEN[gegner]; ich = 100; luft = 1; sieger = 0; treffer = 0; fertig = false; kampfzeit = 0;
        zustand = LAUERN; zt = 1.8f; weich = weichT = sperre = schlagT = schlagWart = wackel = rot = ab = 0; aufgestanden = false; deckung = false;
        linksVor = rechtsVor = true;
        sag(NAMEN[gegner], 2); ton("gong", 1);
    }

    @Override public void layout(float W, float H) {
        leer();
        if (fertig) { knoepfeSchluss(W, H); return; }
        ende(W, H);
        Ui.setRect(mg.rLeft, W * .03f, H * .06f, W * .17f, H * .34f); Ui.setRect(mg.rRight, W * .19f, H * .06f, W * .33f, H * .34f);
        Ui.setRect(mg.rAlt, W * .6f, H * .06f, W * .76f, H * .3f); Ui.setRect(mg.rMain, W * .78f, H * .06f, W * .97f, H * .36f);
    }

    @Override public void update(float dt) {
        if (meldungT > 0) meldungT -= dt;
        if (fertig) { kamera(0, 1.68f, 0, 0, 1.4f, 2, 62); schluss(); return; }
        if (mg.exitPressed) { onBack(); return; }
        kampfzeit += dt; zt -= dt;
        wackel = Math.max(0, wackel - dt * 3); rot = Math.max(0, rot - dt * 2); kopfRuck = Math.max(0, kopfRuck - dt * 4);
        eigenes(dt);
        gegnerZug(dt);
        float a = weich * .42f, s = wackel * .05f;
        kamera(a + MathUtils.sin(kampfzeit * 50) * s, 1.66f - Math.abs(weich) * .14f + MathUtils.sin(kampfzeit * 2.2f) * .012f + MathUtils.cos(kampfzeit * 43) * s, 0, a * .3f, zustand == BODEN ? .95f : 1.45f, 1.7f, 62);
    }

    private void eigenes(float dt) {
        boolean lk = mg.leftDown && !linksVor, rk = mg.rightDown && !rechtsVor;
        linksVor = mg.leftDown; rechtsVor = mg.rightDown;
        deckung = mg.altDown && weichT <= 0 && schlagT <= 0;
        if (sperre > 0) sperre -= dt;
        if ((lk || rk) && sperre <= 0 && weichT <= 0) { weichT = .46f; sperre = .58f; richtung = lk ? 1 : -1; ton("schwung", .4f); }
        if (weichT > 0) weichT -= dt;
        float ziel = weichT > 0 ? richtung : 0;
        weich += (ziel - weich) * Math.min(1, dt * 16);
        luft = Math.min(1, luft + dt * (deckung ? .15f : .3f));
        if (schlagT > 0) schlagT -= dt;
        if (mg.mainPressed && schlagT <= 0 && !deckung && luft > .08f && zustand != BODEN) { schlagT = .3f; schlagWart = .09f; schlagRechts = !schlagRechts; luft -= .1f; ton("schwung", .7f); }
        if (schlagWart > 0 && (schlagWart -= dt) <= 0) treffen();
    }
    private int richtung;

    private void treffen() {
        if (zustand == BODEN) return;
        if (zustand == OFFEN) {
            float s = 8 + Math.min(4, treffer * .6f); treffer++;
            er -= s; kopfRuck = 1; zt -= .06f; ton("punch", 1);
            if (treffer % 5 == 0) sag(treffer + " TREFFER!", .8f);
        } else if (zustand == AUSHOLEN && zt > dauer * .45f) { er -= 4; kopfRuck = .6f; ton("punch", .8f); } // Konter in den Ansatz
        else { er -= .8f; luft = Math.max(0, luft - .05f); ton("treffer_mensch", .35f); }
        if (er <= 0) { er = 0; zustand = BODEN; zt = 5.5f; gezaehlt = false; sag("NIEDERSCHLAG!", 1.6f); ton("aufprall1", .8f); }
    }

    private void gegnerZug(float dt) {
        if (zustand == BODEN) {
            ab = Math.min(1, ab + dt * 2.6f);
            if (!aufgestanden && gegner >= 2 && zt < 1.8f) { aufgestanden = true; er = erMax * .35f; zustand = LAUERN; zt = 1.2f; sag("ER STEHT WIEDER AUF!", 1.4f); }
            else if (zt <= 0) schluss(1);
            return;
        }
        ab = Math.max(0, ab - dt * 2);
        if (zt > 0) return;
        switch (zustand) {
            case LAUERN -> { treffer = 0; ausholen(); }
            case AUSHOLEN -> {
                if (finte) { finte = false; seite = -seite; zt = dauer = ZEIT[gegner] * .8f; }
                else { zustand = HIEB; zt = .1f; ton("schwung", .8f); }
            }
            case HIEB -> {
                boolean weg = weichT > 0 && richtung == -seite && Math.abs(weich) > .3f;
                if (weg) { zustand = OFFEN; zt = 1.25f - gegner * .1f; }
                else {
                    float s = WUCHT[gegner] * (deckung ? .22f : 1);
                    ich -= s; wackel = deckung ? .4f : 1; rot = deckung ? .2f : 1; ton(deckung ? "treffer_mensch" : "punch", 1);
                    if (ich <= 0) { ich = 0; schluss(2); return; }
                    if (w.rnd.nextFloat() < KETTE[gegner]) ausholen(); else { zustand = deckung ? OFFEN : LAUERN; zt = deckung ? .45f : PAUSE[gegner]; }
                }
            }
            case OFFEN -> { zustand = LAUERN; zt = PAUSE[gegner] * MathUtils.random(.5f, 1.2f); }
            default -> { }
        }
    }
    private void ausholen() { zustand = AUSHOLEN; seite = w.rnd.nextBoolean() ? 1 : -1; dauer = zt = ZEIT[gegner] * MathUtils.random(.9f, 1.2f); finte = w.rnd.nextFloat() < FINTE[gegner]; }

    private void schluss(int wer) {
        sieger = wer; fertig = true; lohn = 0; ton("gong", 1);
        if (wer == 1) {
            boolean neu = Freizeit.boxStufe <= gegner;
            lohn = neu ? LOHN[gegner] : 250;
            w.addMoney(lohn, "Boxkampf");
            if (neu) Freizeit.boxStufe = gegner + 1;
        }
        mg.save();
    }

    @Override void bild(RenderContext ctx) {
        zeichne(ctx, raum, 0, 0, 0);
        float t = kampfzeit, z = 1.62f, wieg = MathUtils.sin(t * 3.1f) * .05f, hoch = Math.abs(MathUtils.sin(t * 3.1f)) * .03f, breit = 1 + gegner * .07f;
        float f = zustand == AUSHOLEN ? 1 - Math.max(0, zt) / dauer : 0, hieb = zustand == HIEB ? 1 - Math.max(0, zt) / .1f : 0;
        float torkel = zustand == OFFEN ? MathUtils.sin(t * 9) * .06f : 0, kipp = ab * ab * -84, dreh = zustand == AUSHOLEN ? -seite * f * 28 : zustand == HIEB ? seite * (hieb * 46 - 28) : 0;
        float by = .84f * (1 - ab) + .16f * ab + hoch, x = wieg + torkel, zz = z + kopfRuck * .1f + ab * .3f - hieb * .15f;
        rumpf.transform.setToTranslation(ox + x, oy + by, oz + zz).rotate(Vector3.X, -kipp + kopfRuck * 7).rotate(Vector3.Y, dreh);
        ctx.batch.render(rumpf, licht);
        for (int s = -1; s <= 1; s += 2) {
            bein.transform.setToTranslation(ox + x + s * .13f * breit, oy + by - .1f * (1 - ab), oz + zz + (s == 1 ? -.08f : .12f) * (1 - ab)).rotate(Vector3.X, -kipp);
            ctx.batch.render(bein, licht);
        }
        kopf.transform.set(rumpf.transform).translate(0, .55f, 0).rotate(Vector3.X, kopfRuck * 24 + (zustand == OFFEN ? 6 : 0)).rotate(Vector3.Z, zustand == OFFEN ? MathUtils.sin(t * 7) * 12 : 0);
        ctx.batch.render(kopf, licht);
        for (int s = -1; s <= 1; s += 2) {
            // Grundstellung vor dem Gesicht, beim Ausholen weit hinaus, beim Hieb direkt auf mich zu
            l.set(ox + x + s * .17f, oy + by + .58f + MathUtils.sin(t * 6.2f + s) * .012f, oz + zz - .34f);
            if (zustand == OFFEN) l.set(ox + x + s * .36f, oy + by + .05f, oz + zz - .2f);
            if (ab > 0) l.set(ox + x + s * (.17f + ab * .5f), oy + by + .58f * (1 - ab), oz + zz + ab * .3f - .3f * (1 - ab));
            if (s == seite && zustand == AUSHOLEN) l.lerp(r.set(ox + x + s * .62f, oy + by + .7f, oz + zz + .12f), Math.min(1, f * 2.2f));
            if (s == seite && zustand == HIEB) l.set(ox + x + s * .62f, oy + by + .7f, oz + zz + .12f).lerp(r.set(ox + s * .08f, oy + 1.55f, oz + .42f), hieb);
            handschuh.transform.setToTranslation(l); if (s == seite && zustand == AUSHOLEN) handschuh.transform.scl(1 + .25f * f);
            ctx.batch.render(handschuh, licht);
            r.set(ox + x + s * .3f * breit, oy + by + .38f * (1 - ab), oz + zz);
            glied(ctx, arm, r, l);
        }
        if (fertig) return;
        for (int s = -1; s <= 1; s += 2) { // meine Fäuste, links auf dem Bildschirm ist +X
            boolean dran = schlagT > 0 && (s == -1) == schlagRechts;
            float p = dran ? MathUtils.sin(Math.min(1, (.3f - schlagT) / .2f) * MathUtils.PI) : 0, cx = weich * .42f, cy = 1.66f - Math.abs(weich) * .14f;
            float gx = deckung ? .1f : .24f, gy = deckung ? -.1f : -.25f + MathUtils.sin(t * 5 + s) * .01f, gz = deckung ? .4f : .58f;
            l.set(ox + cx + s * gx * (1 - p * .8f), oy + cy + gy * (1 - p * .85f), oz + gz + p * .78f);
            meiner.transform.setToTranslation(l); if (deckung) meiner.transform.rotate(Vector3.X, -50);
            ctx.batch.render(meiner, licht);
            r.set(ox + cx + s * .34f, oy + cy - .6f, oz + .1f);
            Vector3 az = new Vector3(l).sub(r).nor(), ax = new Vector3(Vector3.Y).crs(az).nor();
            meinArm.transform.set(ax, new Vector3(az).crs(ax).nor(), az, l);
            float len = l.dst(r); meinArm.transform.setToTranslation(l).rotateTowardDirection(r.sub(l).scl(-1).nor(), Vector3.Y).rotate(Vector3.Y, 180).scale(1, 1, len);
            ctx.batch.render(meinArm, licht);
        }
    }
    private final Vector3 m = new Vector3(), d = new Vector3();
    private void glied(RenderContext ctx, ModelInstance teil, Vector3 a, Vector3 b) {
        float len = a.dst(b);
        m.set(a).add(b).scl(.5f); d.set(b).sub(a).nor();
        teil.transform.setToTranslation(m).rotateTowardDirection(d, Vector3.Y).scale(1, 1, len);
        ctx.batch.render(teil, licht);
    }

    @Override public void draw(Hud hud) {
        float W = hud.W(), H = hud.H();
        if (fertig) {
            boolean g = sieger == 1, alle = Freizeit.boxStufe >= 4;
            tafel(hud, g ? "K.O.! DU GEWINNST" : "DU LIEGST AM BODEN", g ? Ui.GOLD : Ui.RED, g ? NAMEN[gegner] + " IST BESIEGT" : NAMEN[gegner] + " WAR STÄRKER", g ? "GEWINN: " + lohn + " CHF" : "WEICH IMMER AUF DIE ANDERE SEITE AUS",
                    alle ? "DU BIST DER MEISTER VON BLOCK CITY" : "NÄCHSTER GEGNER: " + NAMEN[Math.min(3, Freizeit.boxStufe)], g && !alle ? "WEITER" : "NOCHMAL");
            return;
        }
        if (rot > 0) hud.box(0, 0, W, H, .9f, .05f, .05f, rot * .3f);
        balken(hud, W * .24f, H * .92f, W * .24f, ich / 100, .3f, .85f, .4f); balken(hud, W * .52f, H * .92f, W * .24f, er / erMax, .9f, .25f, .2f);
        hud.drawText("DU", W * .24f, H * .905f, .7f, Ui.WHITE, 0); hud.drawText(NAMEN[gegner], W * .76f, H * .905f, .7f, Ui.WHITE, 2);
        balken(hud, W * .24f, H * .85f, W * .12f, luft, .95f, .8f, .2f);
        Ui.button(hud, mg.rExit, "ENDE", false, false, .8f);
        Ui.button(hud, mg.rLeft, "<", mg.leftDown, false, 1.8f); Ui.button(hud, mg.rRight, ">", mg.rightDown, false, 1.8f);
        Ui.button(hud, mg.rAlt, "DECKUNG", mg.altDown, false, .75f); Ui.button(hud, mg.rMain, "SCHLAG", mg.mainDown, true, 1.1f);
        if (zustand == BODEN) { int n = Math.min(10, 1 + (int) ((5.5f - zt) * 1.9f)); hud.drawText(String.valueOf(n), W / 2, H * .72f, 3, Ui.GOLD, 1); }
        else if (gegner == 0 && zustand == AUSHOLEN) hud.drawText(seite > 0 ? "NACH RECHTS >" : "< NACH LINKS", W / 2, H * .46f, 1.2f, Ui.GOLD, 1);
        else if (zustand == OFFEN) hud.drawText("SCHLAG ZU!", W / 2, H * .46f, 1.2f, Ui.GREEN, 1);
        meldung(hud);
    }
    private static void balken(Hud hud, float x, float y, float b, float v, float r, float g, float bl) {
        float h = hud.H() * .035f;
        hud.box(x - 3, y - 3, b + 6, h + 6, .05f, .07f, .1f, .8f); hud.box(x, y, b * MathUtils.clamp(v, 0, 1), h, r, g, bl, .95f);
    }
}
