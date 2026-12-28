package ch.blockcity.minigames;

import ch.blockcity.render.RenderContext;
import ch.blockcity.ui.Hud;
import ch.blockcity.weltraum.Bau;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Angeln am Ufer: auswerfen, auf den Biss warten, anziehen und den Fisch einholen, ohne dass die Leine reisst. */
final class Angeln extends Buehne {
    static final int BEREIT = 0, KRAFT = 1, WURF = 2, WARTEN = 3, BISS = 4, DRILL = 5, FANG = 6, WEG = 7;
    static final String[] FISCHE = {"EGLI", "FELCHE", "FORELLE", "KARPFEN", "HECHT", "ZANDER", "WELS", "GOLDFISCH", "ALTER STIEFEL", "SCHATZKISTE"};
    private static final float[] VON = {.1f, .3f, .4f, 2, 2, 1.5f, 10, .2f, .8f, 4}, BIS = {.5f, 1.2f, 3, 12, 14, 8, 60, .4f, .8f, 4};
    private static final int[] PREIS = {40, 35, 30, 9, 11, 16, 6, 900, 0, 150}, HAEUFIG = {26, 20, 17, 11, 9, 8, 4, 1, 5, 2};
    private static final int[] FARBE = {0x8aa04a, 0xb0b8c4, 0xb08a68, 0x8a7038, 0x6a8048, 0x90a078, 0x4a4a42, 0xf0a020, 0x5a4030, 0x7a5028};

    int phase, art, faenge, verdient;
    float kraft, richtung, weit, zt, spannung, ab, ruck, ruckT, kg, t, zupf, locker;
    /** Blickrichtung aufs Wasser. */
    float dx, dz;
    private ModelInstance schwimmer, rute, schnur, ring;
    private final ModelInstance[] fisch = new ModelInstance[10];
    private final Vector3 spitze = new Vector3(), ende = new Vector3(), m = new Vector3();

    Angeln(Minigames mg) { super(mg); }

    /** Beim Wettangeln zählt der Fang nach drei Minuten. */
    private float seit;
    static final float DAUER = 180;
    @Override public String kennung() { return "angeln"; }
    @Override public int wert() { return verdient; }
    @Override public String stand() { return faenge + (faenge == 1 ? " FISCH, " : " FISCHE, ") + verdient + " CHF"; }
    @Override public boolean zuEnde() { return seit > DAUER; }

    @Override public void begin() {
        if (rute == null) {
            schwimmer = new ModelInstance(new Bau().kugel((a, b, c) -> b > 0 ? 0xe03020 : 0xf8f8f4, 0, 0, 0, .13f, 1.1f, 10, 8, -1).q(0xf8f8f4, 0, .2f, 0, .03f, .16f, .03f).modell(Bau.glatt()));
            rute = new ModelInstance(new Bau().q(0x3a2818, 0, 0, .15f, .045f, .045f, .6f).q(0x8a5a30, 0, 0, 1.2f, .028f, .028f, 1.6f).q(0xb07840, 0, 0, 2.4f, .016f, .016f, .9f).q(0x303038, 0, -.06f, .35f, .08f, .1f, .1f).modell(Bau.glatt()));
            schnur = klotz(0xf0f0f0);
            ring = klotz(0xd8ecf4);
        }
        ox = Freizeit.angelX; oz = Freizeit.angelZ; dx = Freizeit.angelDx; dz = Freizeit.angelDz;
        oy = w.groundHeight(ox, oz, 0);
        var p = w.player;
        p.pos.set(ox, oy, oz); p.vel.setZero(); p.yaw = MathUtils.atan2(dx, dz);
        seit = 0; phase = BEREIT; faenge = verdient = 0; fertig = false; weit = 9;
        sag("PETRI HEIL!", 1.6f);
    }

    @Override public void layout(float W, float H) {
        leer(); ende(W, H);
        if (phase != WURF && phase != WEG) Ui.setRect(mg.rMain, W * .7f, H * .06f, W * .97f, H * .32f);
    }

    @Override public void update(float dt) {
        t += dt; seit += dt; if (meldungT > 0) meldungT -= dt;
        if (mg.exitPressed) { onBack(); return; }
        switch (phase) {
            case BEREIT, FANG -> { ab += dt; if (mg.mainPressed && (phase == BEREIT || ab > .5f)) { phase = KRAFT; kraft = 0; richtung = 1; } }
            case KRAFT -> {
                kraft += richtung * dt * .9f;
                if (kraft > 1) { kraft = 1; richtung = -1; } else if (kraft < 0) { kraft = 0; richtung = 1; }
                if (!mg.mainDown) { phase = WURF; zt = 0; weit = 6 + kraft * 14; ton("schwung", .8f); }
            }
            case WURF -> { if ((zt += dt / .8f) >= 1) { phase = WARTEN; zt = MathUtils.random(2f, 6.5f) * (1.15f - kraft * .35f); zupf = 0; ton("splash", .35f); } }
            case WARTEN -> {
                zupf = Math.max(0, zupf - dt * 2.5f);
                if (zt > 1.2f && w.rnd.nextFloat() < dt * .45f) zupf = .45f;
                if (mg.mainPressed) { sag("ZU FRÜH", 1); zurueck(); }
                else if ((zt -= dt) <= 0) { phase = BISS; zt = 1.15f; ziehen(); ton("splash", .6f); }
            }
            case BISS -> { if (mg.mainPressed) { phase = DRILL; spannung = .45f; ab = weit; ruckT = 1; ruck = 0; locker = 0; } else if ((zt -= dt) <= 0) { sag("ER IST WEG", 1.2f); zurueck(); } }
            case DRILL -> drill(dt);
            case WEG -> { if ((zt -= dt) <= 0) phase = BEREIT; }
            default -> { }
        }
        float sx = dz, sz = -dx; // seitlich hinter der Figur
        if (phase == FANG) kamera(dx * 2.6f + sx * .5f, 1.75f, dz * 2.6f + sz * .5f, 0, 1.35f, 0, 45);
        else kamera(-dx * 2.9f + sx * 2.1f, 2.9f, -dz * 2.9f + sz * 2.1f, dx * Math.max(7, weit * .75f), -.6f, dz * Math.max(7, weit * .75f), 50);
    }

    private void zurueck() { phase = WEG; zt = .8f; }

    private void ziehen() {
        int n = 0; for (int h : HAEUFIG) n += h;
        int z = w.rnd.nextInt(n); art = 0;
        while ((z -= HAEUFIG[art]) >= 0) art++;
        float g = w.rnd.nextFloat(); kg = VON[art] + (BIS[art] - VON[art]) * g * g * (.7f + kraft * .3f);
    }

    /** Schwere Fische ziehen stärker. Halten holt ein und spannt, Loslassen entspannt. */
    private void drill(float dt) {
        float stark = MathUtils.clamp(.25f + (float) Math.sqrt(kg) * .16f, .25f, 1);
        if ((ruckT -= dt) <= 0) { boolean zieht = ruck == 0; ruck = zieht ? MathUtils.random(.5f, 1) * stark : 0; ruckT = zieht ? MathUtils.random(.5f, 1.1f) : MathUtils.random(.7f, 1.8f); }
        if (mg.mainDown) { spannung += (.28f + ruck * .75f) * dt; ab -= (2.9f - stark * 1.2f) * (1 - ruck * .7f) * dt; } else { spannung += (ruck * .3f - .55f) * dt; ab += ruck * 1.4f * dt; }
        spannung = Math.max(0, spannung); ab = Math.min(ab, weit + 4);
        locker = spannung < .08f ? locker + dt : 0;
        if (spannung >= 1) { sag("DIE LEINE IST GERISSEN", 1.6f); zurueck(); ton("peitsche", .6f); }
        else if (locker > 1.1f) { sag("ER HAT SICH GELÖST", 1.6f); zurueck(); }
        else if (ab <= 1.6f) fang();
    }

    private void fang() {
        phase = FANG; ab = 0; faenge++;
        int geld = art == 8 ? 0 : art == 9 ? 150 + w.rnd.nextInt(8) * 50 : art == 7 ? 300 : Math.max(5, Math.round(kg * PREIS[art] / 5) * 5);
        if (geld > 0) w.addMoney(geld, art == 9 ? "Schatzkiste" : "Fang");
        verdient += geld;
        if (art < 8) { Freizeit.fische++; Freizeit.arten |= 1 << art; if (kg > Freizeit.fischRekord) { Freizeit.fischRekord = kg; sag("NEUER REKORD!", 2); } }
        ton(art == 8 ? "verboten" : "pickup", .9f);
        mg.save();
    }

    private ModelInstance fischbild(int a) {
        if (fisch[a] != null) return fisch[a];
        Bau b = new Bau(); int f = FARBE[a], bauch = Boxen.heller(f, 1.35f);
        if (a == 8) b.q(f, 0, .1f, 0, .22f, .7f, .24f).q(f, .16f, -.2f, 0, .5f, .22f, .24f).q(0x2a1c14, .14f, -.33f, 0, .56f, .06f, .26f).q(0x3a2a20, 0, .42f, 0, .26f, .08f, .28f);
        else if (a == 9) b.q(f, 0, 0, 0, .8f, .4f, .5f).q(0x8a5c30, 0, .27f, 0, .8f, .16f, .5f).q(0xe0b840, 0, .2f, -.26f, .12f, .16f, .03f).q(0xe0b840, -.3f, .08f, 0, .06f, .56f, .52f).q(0xe0b840, .3f, .08f, 0, .06f, .56f, .52f);
        else {
            int[] r = a == 6 ? new int[]{16, 15, 12, 8, 5} : a == 4 ? new int[]{11, 13, 13, 11, 6} : new int[]{13, 19, 19, 13, 6};
            for (int i = 0; i < 5; i++) {
                float h = r[i] / 50f, x = -.36f + i * .19f;
                b.q(f, x, h * .12f, 0, .2f, h * .8f, h * .5f).q(bauch, x, -h * .35f, 0, .2f, h * .3f, h * .42f);
            }
            b.farbe(Boxen.heller(f, .8f));
            for (int s = -1; s <= 1; s += 2) { float q = s * .012f; schwanz(b, .48f, 0, .7f, .2f, q, s); schwanz(b, .02f, .16f, .2f, .16f, q, s); }
            for (int s = -1; s <= 1; s += 2) b.q(0xf4f4e8, -.38f, .05f, s * r[0] / 200f, .06f, .06f, .02f).q(0x101010, -.385f, .05f, s * (r[0] / 200f + .008f), .03f, .035f, .02f);
            if (a == 0) for (int i = 0; i < 4; i++) b.q(0x4a5a28, -.26f + i * .16f, .06f, 0, .035f, .26f, .2f);
            if (a == 6) for (int s = -1; s <= 1; s += 2) b.q(0x3a3a32, -.52f, -.03f, s * .1f, .2f, .015f, .015f);
        }
        return fisch[a] = new ModelInstance(b.modell(Bau.glatt()));
    }
    private static void schwanz(Bau b, float x, float y, float x1, float h, float z, int s) {
        if (s > 0) b.dreieck(x, y, z, x1, y - h, z, x1, y + h, z); else b.dreieck(x, y, z, x1, y + h, z, x1, y - h, z);
    }

    private float wasser() { return -.55f - oy; }

    @Override void bild(RenderContext ctx) {
        // Rute aus der rechten Hand, die Spitze biegt sich je nach Zug
        float sx = -dz, sz = dx, neig = phase == KRAFT ? 35 + kraft * 50 : phase == WURF ? 85 - Math.min(1, zt * 4) * 70 : phase == DRILL ? 42 - spannung * 16 : phase == BISS ? 20 : 30;
        m.set(ox + sx * .32f + dx * .3f, oy + 1.05f, oz + sz * .32f + dz * .3f);
        rute.transform.setToTranslation(m).rotateRad(Vector3.Y, MathUtils.atan2(dx, dz)).rotate(Vector3.X, -neig);
        ctx.batch.render(rute, ctx.env);
        spitze.set(0, 0, 2.85f).mul(rute.transform);
        if (phase == FANG) {
            float k = art >= 8 ? .8f : MathUtils.clamp(.55f + (float) Math.sqrt(kg) * .2f, .6f, 1.7f);
            ModelInstance f = fischbild(art);
            f.transform.setToTranslation(ox + dx * .85f, oy + 1.35f, oz + dz * .85f).rotateRad(Vector3.Y, MathUtils.atan2(dx, dz)).rotate(Vector3.Z, art < 8 ? MathUtils.sin(t * 14) * 7 * Math.max(0, 1 - ab) : 0).scale(k, k, k);
            ctx.batch.render(f, ctx.env);
            return;
        }
        if (phase == BEREIT || phase == KRAFT || phase == WEG) { ende.set(spitze.x, spitze.y - .9f, spitze.z); }
        else if (phase == WURF) { ende.set(spitze).lerp(m.set(ox + dx * weit, oy + wasser(), oz + dz * weit), zt); ende.y += 3.4f * zt * (1 - zt); }
        else {
            float d = phase == DRILL ? ab : weit, seit = phase == DRILL ? MathUtils.sin(t * 1.7f) * Math.min(1.6f, d * .2f) : 0;
            float tief = phase == BISS ? .3f + .06f * MathUtils.sin(t * 30) : phase == DRILL ? .1f + .08f * MathUtils.sin(t * 17) : zupf * .22f * Math.abs(MathUtils.sin(t * 12));
            ende.set(ox + dx * d + sx * seit, oy + wasser() + .06f + .03f * MathUtils.sin(t * 2.4f) - tief, oz + dz * d + sz * seit);
            float r = t * (phase == WARTEN ? .5f : 1.6f) % 1; // Ringe auf dem Wasser
            for (int i = 0; i < 14; i++) {
                float a = i * MathUtils.PI2 / 14, rr = .2f + r * (phase == WARTEN ? .5f : 1.3f);
                ring.transform.setToTranslation(ende.x + MathUtils.sin(a) * rr, oy + wasser() + .05f, ende.z + MathUtils.cos(a) * rr).rotateRad(Vector3.Y, a + MathUtils.PI / 2).scale(.03f, .01f, rr * .36f);
                ctx.batch.render(ring, ctx.env);
            }
        }
        schwimmer.transform.setToTranslation(ende); ctx.batch.render(schwimmer, ctx.env);
        // Leine in acht Stücken, bei wenig Spannung hängt sie durch
        float hang = phase == DRILL ? (1 - spannung) * .5f : phase == WURF ? .3f : phase == BEREIT || phase == KRAFT || phase == WEG ? 0 : .8f;
        for (int i = 0; i < 8; i++) {
            punkt(i / 8f, hang, m); a1.set(m); punkt((i + 1) / 8f, hang, m);
            float l = a1.dst(m); d1.set(m).sub(a1).nor(); m.add(a1).scl(.5f);
            schnur.transform.setToTranslation(m).rotateTowardDirection(d1, Math.abs(d1.y) > .95f ? Vector3.X : Vector3.Y).scale(.02f, .02f, l);
            ctx.batch.render(schnur, ctx.env);
        }
    }
    private final Vector3 a1 = new Vector3(), d1 = new Vector3();
    private void punkt(float f, float hang, Vector3 aus) { aus.set(spitze).lerp(ende, f); aus.y -= hang * 4 * f * (1 - f); }

    @Override public void draw(Hud hud) {
        float W = hud.W(), H = hud.H();
        int n = Integer.bitCount(Freizeit.arten);
        kopf(hud, "GEFANGEN: " + faenge + "     CHF " + verdient, "ARTEN " + n + "/8" + (Freizeit.fischRekord > 0 ? "     REKORD " + gewicht(Freizeit.fischRekord) : ""));
        Ui.button(hud, mg.rExit, "ENDE", false, false, .8f);
        switch (phase) {
            case BEREIT -> Ui.button(hud, mg.rMain, "AUSWERFEN", mg.mainDown, true, .85f);
            case KRAFT -> { Ui.button(hud, mg.rMain, "LOSLASSEN!", true, true, .85f); Ui.meter(hud, W * .3f, H * .1f, W * .34f, H * .06f, kraft, -1, 0, false); }
            case WARTEN -> { Ui.button(hud, mg.rMain, "ANZIEHEN", mg.mainDown, false, .85f); hud.drawText("WARTE, BIS DER SCHWIMMER ABTAUCHT", W * .4f, H * .12f, .75f, Ui.WHITE, 1); }
            case BISS -> { Ui.button(hud, mg.rMain, "ANZIEHEN!", true, true, 1); hud.drawText("BISS!", W / 2, H * .6f, 2.6f, Ui.GOLD, 1); }
            case DRILL -> {
                Ui.button(hud, mg.rMain, "EINHOLEN", mg.mainDown, true, .85f);
                float x = W * .28f, y = H * .1f, b = W * .36f, h = H * .06f;
                hud.box(x - 3, y - 3, b + 6, h + 6, .05f, .07f, .1f, .8f); hud.box(x, y, b, h, .15f, .17f, .22f, .95f);
                hud.box(x, y, b * spannung, h, spannung > .75f ? .95f : .3f, spannung > .75f ? .25f : .8f, .25f, .95f); hud.box(x + b * .75f, y, 3, h, 1, .3f, .3f, 1);
                hud.drawText("SPANNUNG     NOCH " + Math.max(0, Math.round(ab - 1.6f)) + " M", x + b / 2, y + h + H * .05f, .75f, Ui.WHITE, 1);
                if (ruck > .3f) hud.drawText("ER ZIEHT! LOSLASSEN", W / 2, H * .3f, 1, Ui.RED, 1);
            }
            case FANG -> {
                Ui.button(hud, mg.rMain, "AUSWERFEN", mg.mainDown, true, .85f);
                hud.drawText(FISCHE[art] + (art < 8 ? "  " + gewicht(kg) : ""), W / 2, H * .3f, 1.7f, Ui.WHITE, 1);
                hud.drawText(art == 8 ? "IMMERHIN PASST ER" : art == 9 ? "VOLLER ALTER MÜNZEN" : "", W / 2, H * .22f, .8f, Ui.GOLD, 1);
            }
            default -> { }
        }
        meldung(hud);
    }
    static String gewicht(float kg) { return kg < 1 ? Math.round(kg * 100) * 10 + " G" : (int) kg + "." + (int) (kg * 10 % 10) + " KG"; }
}
