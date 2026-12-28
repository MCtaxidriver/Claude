package ch.blockcity.debug;

import ch.blockcity.GameWorld;
import ch.blockcity.entity.Character;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/** Nur zum Testen: stellt Modelle oder Bewegungen nebeneinander auf den leeren Platz, damit ich sie fotografieren kann. */
final class Modellschau implements GameSystem {
    private static Modellschau eine;
    private final Array<ModelInstance> bild = new Array<>(); private final Array<Character> leute = new Array<>(); private final Array<Vector3> ort = new Array<>();

    static final class Puppe extends Character { boolean zielt; @Override protected boolean aimingPose() { return zielt; } }

    /** name;name,abstand,yaw,weit,hoch  oder  figur,art,yaw,weit */
    static void zeige(GameWorld w, String[] b) {
        if (eine == null || !w.systems.contains(eine, true)) w.systems.add(eine = new Modellschau());
        eine.bild.clear(); eine.leute.clear(); eine.ort.clear(); for (var v : w.vehicles) v.removed = true; for (var c : w.npcs) c.removed = true;
        float x = 3130, z = 640, y = w.city.boden(x, z), a = Float.parseFloat(b[2]), yaw = Float.parseFloat(b[3]), weit = Float.parseFloat(b[4]), hoch = Float.parseFloat(b[5]), gross = b.length > 6 ? Float.parseFloat(b[6]) : 1, heb = b.length > 7 ? Float.parseFloat(b[7]) : 0; w.player.pos.set(x, y, z + 60);
        if (b[0].equals("vieh")) { ch.blockcity.npc.Tiere t = ch.blockcity.npc.Tiere.get(w); for (int i = 0; i < 4; i++) { ModelInstance m = new ModelInstance(t.modell(w, i)); m.transform.setToTranslation(x + (i - 1.5f) * a, y, z).rotateRad(Vector3.Y, yaw); eine.bild.add(m); } }
        else if (b[0].equals("hunde")) for (int i = 0; i < 5; i++) { ModelInstance m = new ModelInstance(ch.blockcity.npc.Aussehen.testHund(w, i)); m.transform.setToTranslation(x + (i - 2) * a, y, z).rotateRad(Vector3.Y, yaw); eine.bild.add(m); }
        else if (b[0].equals("figur")) {
            int n = 8; for (int i = 0; i < n; i++) { Puppe p = new Puppe(); p.initModel(w, new Color(.9f, .9f, .95f, 1), new Color(.15f, .25f, .55f, 1), null); p.pos.set(x + (i - (n - 1) / 2f) * a, y, z); p.yaw = yaw; float t = b[1].equals("gehen") ? 1.6f : b[1].equals("rennen") ? 6 : 0; p.vel.set(MathUtils.sin(yaw) * t, 0, MathUtils.cos(yaw) * t); p.walkPhase = i * MathUtils.PI2 / n;
                if (b[1].equals("pose")) switch (i) { case 1 -> p.zielt = true; case 2 -> { p.zielt = true; p.twoHanded = true; } case 3 -> { p.zielt = true; p.nahkampf = 1; } case 4 -> p.sitPose = true; case 5 -> p.swimPose = true; case 6 -> { p.onGround = false; p.vel.set(0, 3, 0); } case 7 -> p.dead = true; default -> { } }
                eine.leute.add(p); }
        } else { String[] s = b[1].split("/"); for (int i = 0; i < s.length; i++) { if (s[i].isEmpty()) continue; if (s[i].startsWith("veh_")) ch.blockcity.vehicles.VehicleFactory.ensureModel(w, ch.blockcity.vehicles.VehicleType.get(s[i].substring(4))); ModelInstance m = new ModelInstance(w.models.get(s[i])); m.transform.setToTranslation(x + (i - (s.length - 1) / 2f) * a, y + heb, z).rotateRad(Vector3.Y, yaw).scale(gross, gross, gross); for (String weg : new String[]{"cone", "wheelsFar", "tuer", "tuerloch", "smoke0", "smoke1", "smoke2", "flame0", "flame1", "brenner"}) if (m.getNode(weg) != null) for (var t : m.getNode(weg).parts) t.enabled = false; eine.bild.add(m); eine.ort.add(new Vector3(x, y, z)); } }
        w.camera.override = true; w.camera.overrideFov = 40; ch.blockcity.GameScreen.current.hud.hideHud = true; w.toasts.clear(); w.camera.overridePos.set(x, y + hoch, z + weit); w.camera.overrideLook.set(x, y + hoch * .3f, z);
    }
    /** Ein beliebiges Bild aus einem Paket zeigen: Nummer, Blickwinkel, Abstand, Höhe. */
    static void zug(GameWorld w, int nr, float yaw, float weit, float hoch) { zeige(w, new String[]{"modell", "", "1", "0", "" + weit, "" + hoch}); eine.bild.clear(); for (ModelInstance m : ch.blockcity.verkehr.Bahn.testBild(nr)) { m.transform.setToTranslation(3130, w.city.boden(3130, 640), 640).rotateRad(Vector3.Y, yaw).translate(0, 0, (eine.bild.size) * -21.4f); eine.bild.add(m); } }
    @Override public void update(GameWorld w, float dt) { }
    @Override public void render3d(GameWorld w, RenderContext ctx) {
        for (int i = 0; i < bild.size; i++) ctx.batch.render(bild.get(i), ctx.env);
        for (Character c : leute) { c.syncInstance(); ctx.batch.render(c.instance, ctx.env); }
    }
}
