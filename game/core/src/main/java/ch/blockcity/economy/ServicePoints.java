package ch.blockcity.economy;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.missions.MarkerRenderer;
import ch.blockcity.police.WantedSystem;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Array;

/**
 * Bodenkreise an festen Orten, damit klar ist, wo man hinstehen muss:
 * Spital (rot): hier heilen, nur ohne Fahndung, günstiger als im Laden.
 * Polizeiposten (blau): mit Waffe in der Hand einen Häftling befreien (Robbery).
 * Spritzwerk (violett): mit dem Auto langsam hineinfahren, löscht die Fahndung (WantedSystem).
 */
public class ServicePoints implements GameSystem {
    public static final int HEAL_PRICE = 80;
    static final float RING = 3.5f;
    private static final Color RED = new Color(1f, 0.2f, 0.25f, 1f), BLUE = new Color(0.25f, 0.45f, 1f, 1f), VIOLET = new Color(0.65f, 0.35f, 1f, 1f);
    private final Array<CityMap.PointOfInterest> hospitals = new Array<>(), police = new Array<>();
    private boolean scanned;
    private float cd;

    private void scan(GameWorld w) {
        scanned = true;
        for (CityMap.PointOfInterest p : w.city.pois) {
            if (p.type.equals("hospital")) hospitals.add(p);
            else if (p.type.equals("police")) police.add(p);
        }
    }

    @Override
    public void update(GameWorld w, float dt) {
        if (!scanned) scan(w);
        cd -= dt;
        ch.blockcity.entity.Player p = w.player;
        if (p.dead || MenuUi.isOpen()) return;
        if (p.vehicle != null) { // Spritzwerk erklären
            WantedSystem ws = WantedSystem.get(w);
            if (ws == null) return;
            for (int i = 0; i < ws.garages().size; i++) {
                CityMap.PointOfInterest g = ws.garages().get(i);
                float dx = g.pos.x - p.pos.x, dz = g.pos.z - p.pos.z;
                if (dx * dx + dz * dz > 18f * 18f) continue;
                EconomySystem es = EconomySystem.get(w);
                if (es != null) es.hint = w.wantedLevel <= 0 ? "Für " + MenuUi.chf(WantedSystem.FARBE) + " lackieren. Langsam in den Kreis fahren."
                        : w.wantedLevel > WantedSystem.GARAGE_MAX_LEVEL ? "Spritzwerk: ab " + (WantedSystem.GARAGE_MAX_LEVEL + 1) + " Sternen zu heiss"
                        : "Spritzwerk: langsam in den Kreis fahren, Neulackierung " + MenuUi.chf(WantedSystem.GARAGE_PRICE) + " löscht die Fahndung";
                return;
            }
            return;
        }
        for (int i = 0; i < hospitals.size; i++) {
            CityMap.PointOfInterest h = hospitals.get(i);
            float dx = h.pos.x - p.pos.x, dz = h.pos.z - p.pos.z;
            if (dx * dx + dz * dz > RING * RING) continue;
            EconomySystem es = EconomySystem.get(w);
            if (w.wantedLevel > 0) { if (es != null) es.hint = "Spital: Mit Fahndung wirst du hier nicht behandelt"; return; }
            if (p.health >= p.maxHealth - 0.5f) { if (es != null) es.hint = "Spital: Du bist gesund"; return; }
            if (es != null) es.hint = "Spital: volle Gesundheit für " + MenuUi.chf(HEAL_PRICE);
            p.claimAction("HEILEN");
            if (w.controls.actionPressed && cd <= 0f) {
                w.controls.actionPressed = false;
                cd = 0.5f;
                if (w.spendMoney(HEAL_PRICE, "Spital")) { p.health = p.maxHealth; w.toast("Du bist wieder gesund.", 2f, new Color(0.5f, 1f, 0.6f, 1)); }
            }
            return;
        }
    }

    @Override
    public void render3d(GameWorld w, RenderContext ctx) {
        MarkerRenderer mr = MarkerRenderer.get();
        if (mr == null) return;
        if (!scanned) scan(w);
        ring(w, ctx, mr, hospitals, RED);
        ring(w, ctx, mr, police, BLUE);
        WantedSystem ws = WantedSystem.get(w);
        if (ws != null) ring(w, ctx, mr, ws.garages(), VIOLET);
    }

    private void ring(GameWorld w, RenderContext ctx, MarkerRenderer mr, Array<CityMap.PointOfInterest> list, Color c) {
        for (int i = 0; i < list.size; i++) {
            CityMap.PointOfInterest p = list.get(i);
            float dx = p.pos.x - w.player.pos.x, dz = p.pos.z - w.player.pos.z;
            if (dx * dx + dz * dz > 150f * 150f) continue;
            mr.groundRing(ctx, p.pos.x, w.groundHeight(p.pos.x, p.pos.z, 0f), p.pos.z, RING, c);
        }
    }
}
