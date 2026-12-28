package ch.blockcity.minigames;

import ch.blockcity.GameWorld;
import ch.blockcity.city.RoadNetwork;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.missions.MarkerRenderer;
import ch.blockcity.nav.Navigator;
import ch.blockcity.render.RenderContext;
import ch.blockcity.ui.Hud;
import ch.blockcity.vehicles.VehicleFactory;
import com.badlogic.gdx.graphics.Color;

/** Pizza-Kurier: 5 Lieferungen hintereinander gegen die Zeit. Langsam (unter 8 m/s) in den Marker fahren = geliefert. */
final class Pizza {
    static final int N = 5, PAY = 60, MAX_TIP = 40;
    static final float RADIUS = 9f, MAX_SPEED = 8f;

    final Minigames mg;
    final GameWorld w;
    boolean active, done;
    int idx, earned, delivered;
    float tx, tz, limit, left, popT, doneT;
    boolean record;
    final RoadNetwork.Hit hit = new RoadNetwork.Hit();
    final Color col = new Color(1f, 0.55f, 0.1f, 0.9f);
    final float[] mk = new float[5];
    String sTime = "", sInfo = "", sPop = "", sRes1 = "", sRes2 = "", sRes3 = "";
    int hT = -1;
    float ox, oz;

    Pizza(Minigames mg) { this.mg = mg; this.w = mg.w; }

    void start() {
        if (active) return;
        RoadNetwork rn = w.city.roads;
        if (rn == null) { w.toast("Keine Strassen gefunden", 2.5f); return; }
        ch.blockcity.economy.MenuUi.close();
        if (w.player.vehicle == null) {
            Car c = VehicleFactory.create(w, "scooter", w.player.pos.x + 3f, w.player.pos.z + 3f, w.player.yaw);
            w.player.enterVehicle(w, c);
            w.camera.snapTo(w);
        }
        active = true; done = false; idx = 0; earned = 0; delivered = 0; popT = 0;
        ox = w.player.vehicle.pos.x; oz = w.player.vehicle.pos.z;
        { Navigator n0 = Navigator.get(w); if (n0 != null) n0.pushWaypoint("Pizza"); }
        if (!next()) { active = false; w.toast("Hier ist keine Lieferung möglich", 3f); return; }
        ch.blockcity.netz.Truppe.spielBeginnt();
        w.toast("Pizza-Kurier: Liefere 5 Pizzen rechtzeitig aus!", 3f);
    }

    private boolean next() {
        RoadNetwork rn = w.city.roads;
        boolean ok = false;
        for (int tries = 0; tries < 40 && !ok; tries++) ok = rn.randomPointNear(ox, oz, tries < 25 ? 90f : 50f, 220f, w.rnd, hit);
        if (!ok) return false;
        tx = hit.x; tz = hit.z;
        float d = (float) Math.sqrt((tx - ox) * (tx - ox) + (tz - oz) * (tz - oz));
        limit = left = 15f + d / 12f;
        Navigator nv = Navigator.get(w);
        if (nv != null) { nv.setWaypoint(tx, tz, "Pizza " + (idx + 1)); nv.refresh(w); }
        return true;
    }


    /** FERTIG-Knopf im Ergebnisfenster (Rennen/Pizza laufen ohne Minispiel-Eingabe, darum eigener Tipp-Test). */
    final float[] rDone = new float[]{-1000f, -1000f, -1000f, -1000f};
    float resultT;
    boolean doneTapped() {
        if (!com.badlogic.gdx.Gdx.input.justTouched()) return false;
        float x = com.badlogic.gdx.Gdx.input.getX(), y = com.badlogic.gdx.Gdx.graphics.getHeight() - com.badlogic.gdx.Gdx.input.getY();
        return x >= rDone[0] && x <= rDone[2] && y >= rDone[1] && y <= rDone[3];
    }

    void update(float dt) {
        if (!active) return;
        if (popT > 0) popT -= dt;
        if (done) { doneT -= dt; if (doneT <= 0f || doneTapped()) { Ui.clearRect(rDone); end(); } return; }
        if (w.player.dead) { end(); return; }
        Vehicle v = w.player.vehicle;
        float px = v != null ? v.pos.x : w.player.pos.x, pz = v != null ? v.pos.z : w.player.pos.z;
        left -= dt;
        float dx = px - tx, dz = pz - tz;
        if (dx * dx + dz * dz < RADIUS * RADIUS && (v == null || Math.abs(v.speed) < MAX_SPEED)) {
            int tip = Math.round(MAX_TIP * Math.max(0f, left) / limit);
            int pay = PAY + tip;
            pay = ch.blockcity.missions.Berufe.lohn(ch.blockcity.missions.Berufe.PIZZA, pay); ch.blockcity.missions.Berufe.punkt(w, ch.blockcity.missions.Berufe.PIZZA);
            earned += pay; delivered++; idx++; ch.blockcity.activities.Challenges.bump(ch.blockcity.activities.Challenges.PIZZA);
            w.addMoney(pay, null);
            sPop = "+CHF " + PAY + ", Trinkgeld " + tip;
            popT = 2.5f;
            ch.blockcity.audio.AudioSystem.play(w, "click", 1f);
            ox = tx; oz = tz;
            if (idx >= N || !next()) { finish(true); }
            return;
        }
        if (left <= 0) { finish(false); w.toast("Zu spät! Die Pizza ist kalt.", 2.5f); }
    }

    private void finish(boolean all) {
        done = true; doneT = 8f;
        Navigator nv = Navigator.get(w);
        if (nv != null) nv.clearWaypoint();
        if (earned > Minigames.bestPizza) { Minigames.bestPizza = earned; record = true; } else record = false;
        mg.save();
        sRes1 = all ? "ALLE 5 GELIEFERT!" : "ZEIT ABGELAUFEN";
        sRes2 = delivered + " Pizzen  +" + earned + " CHF";
        sRes3 = record ? "NEUER REKORD!" : "REKORD " + Minigames.bestPizza + " CHF";
    }

    void end() {
        if (!active) return;
        active = false; done = false;
        Navigator nv = Navigator.get(w);
        if (nv != null) nv.popWaypoint(w, "Pizza");
    }

    void render3d(RenderContext ctx) {
        if (!active || done) return;
        MarkerRenderer mr = MarkerRenderer.get();
        float gy = w.groundHeight(tx, tz, 0f);
        mr.pillar(ctx, tx, gy, tz, RADIUS * 0.6f, 100f, col);
        mr.arrow(ctx, tx, gy + 9f, tz, 2.5f, col);
        Hud hud = mg.screen != null ? mg.screen.hud : null;
        if (hud != null) { mk[0] = tx; mk[1] = tz; mk[2] = col.r; mk[3] = col.g; mk[4] = col.b; hud.markers.add(mk); }
    }

    void drawHud(Hud hud) {
        if (!active) return;
        float W = hud.W(), H = hud.H();
        if (popT > 0) hud.drawText(sPop, W / 2, H * 0.6f, 1.3f, Ui.GREEN, 1);
        if (!done) {
            hud.box(W * 0.5f - H * 0.36f, H * 0.86f, H * 0.72f, H * 0.12f, .05f, .07f, .1f, .8f);
            int tt = (int) (left * 10);
            if (tt != hT) { hT = tt; sTime = "ZEIT " + Math.max(0, tt / 10) + "." + Math.max(0, tt % 10) + " s"; sInfo = "PIZZA " + (idx + 1) + "/" + N + "   CHF " + earned; }
            hud.drawText(sTime, W / 2, H * 0.965f, 1.2f, left < 8f ? Ui.RED : Ui.WHITE, 1);
            hud.drawText(sInfo, W / 2, H * 0.905f, 0.8f, Ui.GOLD, 1);
            hud.drawText("FAHR SCHNELL ZUM ORANGEN KREIS, ABER LANGSAM HINEIN", W / 2, H * 0.3f, 0.6f, Ui.WHITE, 1);
        } else {
            float pw = W * 0.5f, ph = H * 0.4f, px = (W - pw) / 2, py = H * 0.22f;
            Ui.panel(hud, px, py, pw, ph);
            hud.drawText(sRes1, W / 2, py + ph - H * 0.05f, 1.4f, Ui.WHITE, 1);
            hud.drawText(sRes2, W / 2, py + ph - H * 0.16f, 1.3f, Ui.GREEN, 1);
            hud.drawText(sRes3, W / 2, py + ph - H * 0.26f, 0.9f, record ? Ui.GOLD : Ui.GREY, 1);
            Ui.setRect(rDone, W / 2 - H * 0.22f, py + H * 0.025f, W / 2 + H * 0.22f, py + H * 0.105f);
            Ui.button(hud, rDone, "FERTIG", false, true, 0.9f);
        }
    }
}
