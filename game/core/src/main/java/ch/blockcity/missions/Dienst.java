package ch.blockcity.missions;

import ch.blockcity.entity.Car;
import ch.blockcity.entity.Character;
import ch.blockcity.innen.Tuer;
import ch.blockcity.render.RenderContext;
import ch.blockcity.weltraum.Bau;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Berufe mit Dienstwagen: Feuerwehr, Stadtbus und Müllabfuhr. Der Wagen steht beim Start gleich am Strassenrand. */
public final class Dienst extends Mission {
    public static final int FEUER = 0, BUS = 1, MUELL = 2;
    private static final String[] ID = {"j_feuerwehr", "j_bus", "j_muell"}, NAME = {"Feuerwehr", "Buslinie", "Müllabfuhr"}, WAGEN = {"firetruck", "bus", "truck"};
    private static final int[] HALTE = {4, 7, 8};

    private final int art;
    private int nr, verdient, leute;
    private float glut, halt, uhr;
    private boolean spritzt;
    private Car wagen;
    private final Vector3 ort = new Vector3(), v = new Vector3();
    private float nx, nz;
    private static ModelInstance flamme, glutBild, tropfen, saecke, sack, tafel;

    public Dienst(int art) {
        super(ID[art], NAME[art]);
        this.art = art; isJob = true;
        giver = new String[]{"Feuerwehrkommando", "Verkehrsbetriebe", "Werkhof"}[art];
        intro = new String[]{"Vier Brände in der Stadt. Fahr nah ans Feuer und bleib stehen, dann löscht der Wagen.", "Sieben Haltestellen. Halte an, bis alle eingestiegen sind.", "Acht Haufen Abfallsäcke. Halte daneben an."}[art];
    }

    @Override protected void onStart() {
        nr = 0; verdient = 0; wagen = null;
        if (VehicleSpawner.isType(w.player.vehicle, WAGEN[art])) wagen = (Car) w.player.vehicle;
        else {
            Vector3 p = Places.nearestRoad(w.city, w.player.pos.x, w.player.pos.z, new Vector3());
            wagen = VehicleSpawner.spawnCar(w, WAGEN[art], p.x, p.z, Places.roadYaw(w.city, p.x, p.z), art == MUELL ? new Color(.95f, .5f, .1f, 1) : null);
            wagen.dienst = true;
            ownVehicles.add(wagen);
        }
        timer = -1;
        if (w.player.vehicle == wagen) naechstes(); else { stage = 0; setTarget(wagen.pos, 5); objective = "Steig in den Dienstwagen ein"; }
    }

    private void naechstes() {
        stage = 1; halt = 0; glut = 1; spritzt = false;
        Vector3 p = w.player.pos;
        boolean da = false;
        if (art == FEUER && w.city.tueren != null && w.city.tueren.alle.size > 0) for (int i = 0; i < 400 && !da; i++) {
            Tuer t = w.city.tueren.alle.get(w.rnd.nextInt(w.city.tueren.alle.size));
            float d = Places.dist2d(p, t.x, t.z);
            if (d < 110 || d > (i < 250 ? 420 : 900)) continue;
            Places.nearestRoad(w.city, t.x - t.nx * 6, t.z - t.nz * 6, v);
            if (Places.dist2d(v, t.x, t.z) > 24) continue;
            ort.set(t.x, w.groundHeight(t.x - t.nx * 2, t.z - t.nz * 2, 0), t.z); nx = -t.nx; nz = -t.nz; da = true;
        }
        if (!da) { for (int i = 0; i < 60 && !da; i++) if (Places.randomCurbAround(w.city, w.rnd, p.x, p.z, 90, art == MUELL ? 220 : 340, ort)) { Places.nearestRoad(w.city, ort.x, ort.z, v); da = Places.dist2d(v, ort.x, ort.z) < 9; }
            if (!da && !Places.randomCurbAround(w.city, w.rnd, p.x, p.z, 90, art == MUELL ? 220 : 340, ort)) ort.set(p.x + 80, 0, p.z); ort.y = w.groundHeight(ort.x, ort.z, 0); nx = 0; nz = 0; if (art == FEUER) v.set(ort); }
        if (art == FEUER) setTarget(v, 10); else setTarget(ort, art == BUS ? 16 : 13);
        ownPeople.clear(); leute = 0;
        if (art == BUS && nr < HALTE[BUS] - 1) {
            leute = 1 + w.rnd.nextInt(4);
            for (int i = 0; i < leute; i++) makePerson(ort.x + (i % 2) * 1.1f, ort.z + i * .8f, new Color(.3f + w.rnd.nextFloat() * .6f, .3f + w.rnd.nextFloat() * .6f, .3f + w.rnd.nextFloat() * .6f, 1), new Color(.2f, .22f, .32f, 1));
        }
        targetColor.set(art == FEUER ? 1 : .3f, art == FEUER ? .4f : 1, art == FEUER ? .1f : .5f, 1);
        objective = art == FEUER ? "Brand " + (nr + 1) + " von " + HALTE[art] + ": Fahr hin und lösch" : art == BUS ? nr == HALTE[BUS] - 1 ? "Endstation: Lass alle aussteigen" : "Haltestelle " + (nr + 1) + " von " + HALTE[art] : "Abfall " + (nr + 1) + " von " + HALTE[art] + " einsammeln";
    }

    @Override public void update(float dt) {
        uhr += dt;
        if (wagen == null || wagen.dead || wagen.removed) { fail("Der Dienstwagen ist kaputt."); return; }
        if (stage == 0) {
            if (w.player.vehicle == wagen) naechstes();
            else if (playerDist(wagen.pos) > 160) fail("Du bist weggelaufen.");
            return;
        }
        if (w.player.vehicle != wagen) {
            successText = nr + " geschafft, " + verdient + " CHF verdient.";
            if (nr > 0) succeed(); else fail("Du bist ausgestiegen.");
            return;
        }
        if (art == FEUER) wagen.sirenOn = true;
        boolean steht = playerAtTarget() && playerSpeed() < 2.5f;
        spritzt = art == FEUER && steht;
        if (!steht) return;
        // Hilft jemand mit, geht es doppelt so schnell
        if (ch.blockcity.netz.Truppe.helferDistanz(w, target.x, target.z, 99) < 25) dt *= 2;
        halt += dt;
        info = art == FEUER ? "WASSER MARSCH!" : null;
        if (art == FEUER) { glut -= dt / 5; if (glut > 0) return; }
        else if (art == BUS) {
            for (int i = 0; i < ownPeople.size; i++) { Character c = ownPeople.get(i); if (walkTo(c, wagen.pos.x, wagen.pos.z, 3.5f, dt) || Places.dist2d(c.pos, wagen.pos.x, wagen.pos.z) < 2.6f) ownPeople.removeIndex(i--); }
            if (halt < 1.5f || ownPeople.size > 0 && halt < 7) return;
        } else if (halt < 1.4f) return;
        int lohn = Berufe.lohn(art, art == FEUER ? 180 : art == BUS ? 60 + leute * 15 : 55); // die Nummern sind dieselben wie bei Berufe
        info = null; verdient += lohn; nr++;
        lohn(lohn, art == FEUER ? "Brand gelöscht" : art == BUS ? "Billette" : "Abfuhr");
        Berufe.punkt(w, art);
        if (nr >= HALTE[art]) {
            int bonus = Berufe.lohn(art, art == FEUER ? 300 : 200);
            lohn(bonus, "Feierabend"); verdient += bonus;
            successText = "Schicht fertig, " + verdient + " CHF verdient.";
            succeed();
        } else naechstes();
    }

    /** Der Dienstwagen darf nach der Schicht stehen bleiben, sonst löst er sich vor meinen Augen auf. */
    @Override protected boolean keepVehicleAfter(ch.blockcity.entity.Vehicle v) { return playerDist(v.pos) < 120; }

    @Override public void render3d(RenderContext ctx, MarkerRenderer mr) {
        if (flamme == null) {
            Bau b = new Bau();
            flamme = new ModelInstance(b.q(0xff7a18, 0, .5f, 0, 1, 1, 1).modell(Bau.leuchten(1, .42f, .08f)));
            glutBild = new ModelInstance(b.q(0xffe060, 0, .5f, 0, .6f, .7f, .6f).modell(Bau.leuchten(1, .85f, .3f)));
            tropfen = new ModelInstance(b.q(0xa8e0ff, 0, 0, 0, .26f, .26f, .26f).modell(Bau.matt()));
            saecke = new ModelInstance(b.q(0x2a5ab0, 0, .4f, 0, .8f, .8f, .7f).q(0x2a5ab0, .7f, .35f, .3f, .7f, .7f, .7f).q(0x3568c4, .3f, .95f, .1f, .7f, .55f, .6f).q(0xf0f0f0, 0, .85f, 0, .16f, .16f, .16f).q(0xf0f0f0, .7f, .75f, .3f, .16f, .14f, .16f).modell(Bau.matt()));
            sack = new ModelInstance(b.q(0x2a5ab0, 0, 0, 0, .7f, .7f, .6f).q(0xf0f0f0, 0, .4f, 0, .15f, .15f, .15f).modell(Bau.matt()));
            tafel = new ModelInstance(b.q(0x505860, 0, 1.4f, 0, .1f, 2.8f, .1f).q(0xffd020, 0, 2.5f, 0, .9f, .7f, .08f).q(0x202020, 0, 2.5f, 0, .55f, .3f, .1f).modell(Bau.matt()));
        }
        if (stage != 1) return;
        for (int i = 0; i < ownPeople.size; i++) drawPerson(ctx, ownPeople.get(i));
        if (art == FEUER) {
            float tx = -nz, tz = nx;
            for (int i = 0; i < 9; i++) {
                float k = (.7f + .3f * MathUtils.sin(uhr * (7 + i) + i * 2)) * (.25f + .75f * Math.max(0, glut)), u = (i % 3 - 1) * 1.8f, h = .3f + i / 3 * 2.4f, g = (1.5f - i / 3 * .25f) * k;
                float x = ort.x + tx * u + nx * .55f, z = ort.z + tz * u + nz * .55f;
                flamme.transform.setToTranslation(x, ort.y + h, z).rotate(Vector3.Y, uhr * 60 + i * 40).scale(g, g * 1.7f, g); ctx.draw(flamme, v.set(x, ort.y + h, z), 3);
                glutBild.transform.setToTranslation(x + nx * .3f, ort.y + h, z + nz * .3f).rotate(Vector3.Y, -uhr * 80 + i * 30).scale(g, g * 1.4f, g); ctx.draw(glutBild, v, 3);
            }
            if (spritzt) for (int i = 0; i < 26; i++) {
                float k = (uhr * 1.7f + i / 26f) % 1, zx = ort.x + nx * .5f + MathUtils.sin(i * 5.1f) * 1.6f * k, zz = ort.z + nz * .5f + MathUtils.cos(i * 3.7f) * 1.6f * k;
                v.set(MathUtils.lerp(wagen.pos.x, zx, k), MathUtils.lerp(wagen.pos.y + 3, ort.y + 2.5f, k) + 5 * k * (1 - k) * 2, MathUtils.lerp(wagen.pos.z, zz, k));
                tropfen.transform.setToTranslation(v).rotate(Vector3.Y, i * 50 + uhr * 200).scl(1 + k); ctx.draw(tropfen, v, 1);
            }
        } else if (art == MUELL) {
            if (halt < .3f) { saecke.transform.setToTranslation(ort); ctx.draw(saecke, ort, 2); }
            else for (int i = 0; i < 3; i++) {
                float k = MathUtils.clamp((halt - .3f - i * .25f) / .5f, 0, 1); if (k >= 1) continue;
                v.set(MathUtils.lerp(ort.x + i * .3f, wagen.pos.x, k), MathUtils.lerp(ort.y + .4f, wagen.pos.y + 2, k) + 6 * k * (1 - k), MathUtils.lerp(ort.z, wagen.pos.z, k));
                sack.transform.setToTranslation(v).rotate(Vector3.X, k * 360); ctx.draw(sack, v, 1);
            }
        } else { tafel.transform.setToTranslation(ort.x - .8f, ort.y, ort.z); ctx.draw(tafel, ort, 3); }
    }
}
