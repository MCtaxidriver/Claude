package ch.blockcity.firma;

import ch.blockcity.audio.AudioSystem;
import ch.blockcity.city.CityMap;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.Character;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.missions.Einsatz;
import ch.blockcity.missions.MarkerRenderer;
import ch.blockcity.missions.Mission;
import ch.blockcity.missions.Places;
import ch.blockcity.missions.VehicleSpawner;
import ch.blockcity.netz.Truppe;
import ch.blockcity.npc.Sprechblasen;
import ch.blockcity.render.RenderContext;
import ch.blockcity.weltraum.Bau;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/**
 * Lieferfahrt der eigenen Firma: Der Lastwagen in Firmenfarbe steht in der Nähe, drei Kunden warten. Jeder zahlt sofort,
 * aufhören darf ich jederzeit. Schief gehen kann nur, dass der Wagen zu Schrott wird.
 */
public final class Lieferung extends Mission {
    public static final int KUNDEN = 3;
    private static final String[] WER = {"Bäckerei Mutschli", "Frau Zbinden", "Garage Blechtrommel", "Hotel Schneehorn", "Kiosk am Eck", "Schulhaus Lindenweg", "Familie Rüegg", "Beiz zum Bären", "Coiffeur Haargenau", "Herr Oberli", "Blumen Rosmarie", "Büro Papierkram"};
    private static final String[] DANK = {"Genau das habe ich bestellt!", "Pünktlich wie die Bahn. Fast.", "Stellen Sie es einfach dorthin.", "Ist da auch eine Anleitung dabei?", "Merci vilmal!", "Meine Nachbarin wird staunen.", "Das ist ja grösser als im Katalog!", "Endlich! Ich warte seit gestern."};
    private final Firma f; private final int proKunde; private final String ware;
    private int nr, verdient, zuletzt = -1; private float halt, weg, naechster; private Car wagen; private String wer = "";
    private final Vector3 ort = new Vector3(), v = new Vector3(); private Character kunde;
    private final Array<Object[]> pakete = new Array<>(); private static final int[] NETZ = new int[2048]; private static ModelInstance kiste;

    public Lieferung(Firma f) {
        super("firma_lieferung", "Lieferung für " + f.name); this.f = f; isJob = true; giver = f.name; proKunde = f.proKunde(); ware = f.produkt();
        intro = "Drei Kunden warten auf deine Ware."; successText = "";
    }
    /** Warum ich gerade nicht losfahren kann, sonst null. */
    public static String hindernis(ch.blockcity.GameWorld w) {
        if (ch.blockcity.missions.MissionSystem.get(w).active != null) return "Beende zuerst deinen Auftrag"; if (w.wantedLevel > 0) return "Zuerst die Polizei loswerden";
        if (w.player.dead || w.player.verreist || w.city.fremd != null || ch.blockcity.verkehr.Metro.get(w).unten() || ch.blockcity.verkehr.Netzplan.get(w).unterwegs()) return "Von hier aus geht das nicht";
        Vehicle a = w.player.vehicle; if (a != null && (a.isAircraft() || !(a instanceof Car)) || ch.blockcity.minigames.Minigames.get(w).isBusy()) return "Von hier aus geht das nicht";
        if (w.city.roads == null || !w.city.roads.nearestEdgePoint(w.player.pos.x, w.player.pos.z, 90, new ch.blockcity.city.RoadNetwork.Hit())) return "Geh zuerst näher an eine Strasse"; return null;
    }

    @Override protected void onStart() {
        f.nimmGrosskunde(); nr = verdient = 0; weg = 0; payout = 0; String art = f.stufe < 5 ? "van" : "truck"; int c = Firma.FARBEN[f.farbe % 8];
        if (w.player.vehicle instanceof Car a && a.dienst && VehicleSpawner.isType(a, art)) { wagen = a; naechster(); }
        else { wagen = Einsatz.dienstwagen(this, art, new Color((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, 1)); stage = 0; objective = "Steig in den Lastwagen deiner Firma"; setTarget(wagen.pos, 4); w.toast("Dein Lastwagen steht schon beladen an der Strasse.", 4); }
        info = "3 KUNDEN, JE CHF " + Firma.chf(proKunde);
    }
    private void naechster() {
        stage = 1; halt = 0; Vector3 p = wagen.pos; boolean gut = false;
        for (int i = 0; i < 80 && !gut; i++) { // nur Orte, zu denen wirklich eine Strasse führt
            if (!Places.randomCurbAround(w.city, w.rnd, p.x, p.z, i < 50 ? 160 : 80, i < 50 ? 380 : 800, ort) || Places.dist2d(Places.nearestRoad(w.city, ort.x, ort.z, v), ort.x, ort.z) > 9) continue;
            int n = w.city.roads.routeBetween(p.x, p.z, ort.x, ort.z, NETZ); if (n < 1) continue; float m = 0; for (int k = 0; k + 1 < n; k++) m += (float) Math.hypot(w.city.roads.nx[NETZ[k]] - w.city.roads.nx[NETZ[k + 1]], w.city.roads.nz[NETZ[k]] - w.city.roads.nz[NETZ[k + 1]]); gut = m < (i < 50 ? 650 : 1200);
        }
        if (!gut) { ende(); return; } int k = w.rnd.nextInt(WER.length); if (k == zuletzt) k = (k + 1) % WER.length; zuletzt = k; wer = WER[k]; ort.y = w.groundHeight(ort.x, ort.z, 0);
        kunde = makePerson(ort.x, ort.z, new Color(.3f + w.rnd.nextFloat() * .6f, .3f + w.rnd.nextFloat() * .5f, .3f + w.rnd.nextFloat() * .6f, 1), new Color(.2f, .22f, .32f, 1)); kunde.yaw = MathUtils.atan2(v.x - ort.x, v.z - ort.z);
        setTarget(ort, 12); targetColor.set(.3f, 1f, .5f, 1); progress = nr / (float) KUNDEN; objective = "Bring " + ware + " zu " + wer; info = "KUNDE " + (nr + 1) + " VON " + KUNDEN + ", CHF " + Firma.chf(proKunde);
    }
    private void ende() { if (nr == 0) { fail("Hier wohnt gerade niemand, der etwas braucht."); return; } successText = nr + (nr == 1 ? " Kunde" : " Kunden") + " beliefert, CHF " + Firma.chf(verdient) + " verdient. Nächste Tour: Handy, GESCHÄFTE."; clearTarget(); succeed(); }

    @Override public void update(float dt) {
        for (int i = pakete.size - 1; i >= 0; i--) { float t = (Float) pakete.get(i)[2] + dt; pakete.get(i)[2] = t; if (t > 9) pakete.removeIndex(i); }
        if (wagen.dead || wagen.removed && !faehrtFreund()) { if (nr > 0) ende(); else fail("Der Lastwagen ist kaputt."); return; }
        if (stage == 0) { setTarget(wagen.pos, 4); if (w.player.vehicle == wagen) naechster(); else if (playerDist(wagen.pos) > 220) fail("Du bist weggelaufen."); return; }
        boolean drin = w.player.vehicle == wagen || faehrtFreund(); float d = w.player.vehicle == wagen ? Places.dist2d(wagen.pos, ort.x, ort.z) : teamDist(ort.x, ort.z);
        if (!drin && d > targetRadius) { weg += dt; objective = "Steig wieder in den Lastwagen"; setTarget(wagen.pos, 4); targetRadius = 12; if (playerDist(wagen.pos) > 220) ende(); return; }
        if (weg > 0) { weg = 0; setTarget(ort, 12); objective = "Bring " + ware + " zu " + wer; }
        if (d > targetRadius || playerSpeed() > 2.5f) { halt = 0; if (d <= targetRadius) objective = "Halt an, dann wird ausgeladen"; return; }
        if (halt == 0) { AudioSystem.play(w, "tippen", .7f); pakete.add(new Object[]{new Vector3(wagen.pos), new Vector3(ort), 0f}); objective = "Wird ausgeladen"; }
        halt += dt * (Truppe.helferDistanz(w, ort.x, ort.z, 99) < 25 ? 2 : 1); if (halt < 1.4f) return;
        nr++; verdient += proKunde; lohn(proKunde, "Lieferung an " + wer); f.gezaehlt(); Sprechblasen.sag(w, kunde, DANK[w.rnd.nextInt(DANK.length)], true); AudioSystem.play(w, "pickup", 1);
        progress = nr / (float) KUNDEN; if (nr >= KUNDEN) ende(); else naechster();
    }
    /** Fährt gerade ein Mitspieler unseren Wagen und ich sitze daneben? */
    private boolean faehrtFreund() { return w.player.vehicle instanceof ch.blockcity.netz.Geist; }
    @Override protected boolean keepVehicleAfter(Vehicle v) { return playerDist(v.pos) < 120; }

    @Override public void render3d(RenderContext ctx, MarkerRenderer mr) {
        for (Character c : ownPeople) drawPerson(ctx, c);
        if (pakete.size == 0) return; if (kiste == null) kiste = new ModelInstance(new Bau().q(0xb08850, 0, .4f, 0, .9f, .8f, .8f).q(0xe0c890, 0, .81f, 0, .16f, .02f, .82f).q(0xe0c890, 0, .4f, .41f, .16f, .8f, .02f).q(0xe0c890, 0, .4f, -.41f, .16f, .8f, .02f).modell(Bau.glatt()));
        for (Object[] p : pakete) { Vector3 a = (Vector3) p[0], b = (Vector3) p[1]; float t = MathUtils.clamp((Float) p[2] / 1.1f, 0, 1); v.set(b).add(1.3f, 0, 0); v.set(MathUtils.lerp(a.x, v.x, t), MathUtils.lerp(a.y + 1.4f, b.y, t) + 7 * t * (1 - t), MathUtils.lerp(a.z, v.z, t)); kiste.transform.setToTranslation(v).rotate(Vector3.Y, t * 360); ctx.draw(kiste, v, 1.5f); }
    }
}
