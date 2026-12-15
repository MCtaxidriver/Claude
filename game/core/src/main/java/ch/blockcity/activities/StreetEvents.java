package ch.blockcity.activities;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.combat.Weapon;
import ch.blockcity.combat.WeaponSystem;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.Player;
import ch.blockcity.missions.Places;
import ch.blockcity.missions.RoadDriver;
import ch.blockcity.npc.PickupSystem;
import ch.blockcity.render.RenderContext;
import ch.blockcity.ui.Hud;
import ch.blockcity.vehicles.VehicleFactory;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.Vector3;

/** Zufällige kurze Strassen-Ereignisse: Geldtransporter, Strassenrennen, Sonderangebot. */
public class StreetEvents {
    private static final int NONE = 0, VAN = 1, RACE = 2, SALE = 3;
    private static final int CYAN = Boxes.rgba(0.2f, 0.9f, 1f), PINK = Boxes.rgba(1f, 0.3f, 0.8f);
    private static final Color PINKC = new Color(1f, 0.5f, 0.85f, 1), GOLD = new Color(1f, 0.85f, 0.2f, 1), CYANC = new Color(0.4f, 0.95f, 1f, 1);
    private static final String[] SHOP_TYPES = {"weapon_shop", "car_shop", "clothes_shop", "gas_station"};

    private final Activities act;
    private int state = NONE;
    private float timer = 100f, eventTime;
    private Car van, rival;
    private RoadDriver vanDrv, rivalDrv;
    private final Vector3 tmp = new Vector3();
    private float tx, tz, limit;
    private CityMap.PointOfInterest shop;
    private final StringBuilder sb = new StringBuilder(40);

    StreetEvents(Activities a) { act = a; }

    boolean active() { return state != NONE; }

    void update(GameWorld w, float dt) {
        Player p = w.player;
        if (state == NONE) {
            timer -= dt;
            if (timer <= 0) {
                timer = 30f;
                if (!p.dead && w.wantedLevel == 0 && !(p.vehicle != null && p.vehicle.isAircraft())) start(w);
            }
            return;
        }
        eventTime += dt;
        switch (state) {
            case VAN: updateVan(w, dt); break;
            case RACE: updateRace(w, dt); break;
            default: updateSale(w); break;
        }
    }

    private void end(float nextIn) { state = NONE; timer = nextIn; eventTime = 0; van = null; rival = null; shop = null; }

    private void start(GameWorld w) {
        int pick = w.rnd.nextInt(3);
        Player p = w.player;
        eventTime = 0;
        timer = 150f + w.rnd.nextFloat() * 90f;
        if (pick == 0) {
            if (!Places.randomRoadAround(w.city, w.rnd, p.pos.x, p.pos.z, 90, 140, tmp)) { timer = 20f; return; }
            van = VehicleFactory.create(w, "van", tmp.x, tmp.z, Places.roadYaw(w.city, tmp.x, tmp.z), new Color(0.25f, 0.28f, 0.33f, 1));
            van.displayName = "Geldtransporter";
            RoadDriver.makeDriver(w, van);
            vanDrv = new RoadDriver(van);
            vanDrv.cruise = 13f;
            state = VAN;
            w.toast("Geldtransporter in der Nähe! Knack ihn oder schiess ihn ab.", 5f, GOLD);
        } else if (pick == 1) {
            if (!Places.randomRoadAround(w.city, w.rnd, p.pos.x, p.pos.z, 380, 460, tmp)) { timer = 20f; return; }
            tx = tmp.x; tz = tmp.z;
            float d = Places.dist2d(p.pos, tx, tz);
            limit = d * 1.5f / 12f + 12f;
            if (Places.randomRoadAround(w.city, w.rnd, p.pos.x, p.pos.z, 25, 45, tmp)) {
                rival = VehicleFactory.create(w, "supercar", tmp.x, tmp.z, Places.roadYaw(w.city, tmp.x, tmp.z), new Color(0.1f, 0.1f, 0.12f, 1));
                rival.displayName = "Raser";
                RoadDriver.makeDriver(w, rival);
                rivalDrv = new RoadDriver(rival);
                rivalDrv.cruise = 30f;
            }
            state = RACE;
            w.toast("STRASSENRENNEN! Erreiche das Ziel in " + (int) limit + " s: +1500 CHF", 5f, CYANC);
        } else {
            float best = 1e9f; shop = null;
            for (int k = 0; k < w.city.pois.size; k++) {
                CityMap.PointOfInterest poi = w.city.pois.get(k);
                boolean ok = false;
                for (String t : SHOP_TYPES) if (t.equals(poi.type)) ok = true;
                if (!ok) continue;
                float d = poi.pos.dst2(p.pos);
                if (d < 120f * 120f || d > 700f * 700f) continue;
                d += w.rnd.nextFloat() * 90000f;
                if (d < best) { best = d; shop = poi; }
            }
            if (shop == null) { timer = 20f; return; }
            state = SALE;
            w.toast("SONDERANGEBOT bei " + shop.name + "! Gratis-Gutschein für die Ersten.", 5f, new Color(1f, 0.5f, 0.85f, 1));
        }
    }

    private void updateVan(GameWorld w, float dt) {
        Player p = w.player;
        if (van == null || van.removed) { end(timer); return; }
        if (p.vehicle == van) {
            w.addMoney(3000, null);
            w.toast("Geldtransporter geknackt! +3000 CHF", 4f, GOLD);
            end(timer);
            return;
        }
        if (van.dead || van.exploded) {
            for (int i = 0; i < 6; i++) {
                float a = i * 1.047f;
                PickupSystem.spawn(w, "cash", van.pos.x + (float) Math.cos(a) * 3f, van.pos.z + (float) Math.sin(a) * 3f, 350 + w.rnd.nextInt(200));
            }
            w.reportCrime("robbery", van.pos, 2);
            w.toast("Beute verstreut! Sammle das Geld ein.", 4f, GOLD);
            end(timer);
            return;
        }
        vanDrv.update(w, dt, null, 1f);
        float d = Places.dist2d(van.pos, p.pos.x, p.pos.z);
        if (d > 320f || eventTime > 200f) {
            van.driver = null; van.removed = true;
            w.toast("Der Geldtransporter ist entkommen.", 3f);
            end(timer);
            return;
        }
        act.marker(van.pos.x, van.pos.z, 0.3f, 1f, 0.3f);
    }

    private void updateRace(GameWorld w, float dt) {
        Player p = w.player;
        if (rival != null && !rival.removed && !rival.dead) rivalDrv.update(w, dt, null, 1f);
        float d = Places.dist2d(p.pos, tx, tz);
        act.marker(tx, tz, 0.3f, 0.95f, 1f);
        if (d < 14f) {
            w.addMoney(1500, null);
            act.addRespect(5);
            w.toast("RENNEN GEWONNEN! +1500 CHF", 4f, CYANC);
            finishRace(w);
        } else if (eventTime > limit || p.dead) {
            w.toast("Zu langsam, das Rennen ist verloren.", 3f, new Color(1f, 0.5f, 0.4f, 1));
            finishRace(w);
        }
    }

    private void finishRace(GameWorld w) {
        if (rival != null) { rival.driver = null; if (w.player.vehicle != rival) rival.removed = true; }
        end(timer);
    }

    private void updateSale(GameWorld w) {
        Player p = w.player;
        if (shop == null) { end(timer); return; }
        act.marker(shop.pos.x, shop.pos.z, 1f, 0.4f, 0.85f);
        if (Places.dist2d(p.pos, shop.pos.x, shop.pos.z) < 6f && !p.dead) {
            String t = shop.type;
            if (t.equals("weapon_shop")) {
                WeaponSystem ws = WeaponSystem.get(w);
                if (ws != null) for (int i = Weapon.PISTOL; i < WeaponSystem.N; i++) if (ws.hasWeapon(i)) ws.addAmmo(i, 60);
                w.toast("Sonderangebot: Gratis-Munition für alle deine Waffen!", 4f, GOLD);
            } else if (t.equals("gas_station")) {
                p.health = p.maxHealth;
                w.addMoney(300, null);
                w.toast("Sonderangebot: Gratis-Kaffee, volle Gesundheit + 300 CHF!", 4f, GOLD);
            } else {
                int v = t.equals("car_shop") ? 800 : 500;
                w.addMoney(v, null);
                w.toast("Sonderangebot: Gutschein " + v + " CHF eingelöst!", 4f, GOLD);
            }
            end(timer);
        } else if (eventTime > 120f) {
            w.toast("Das Sonderangebot ist abgelaufen.", 3f);
            end(timer);
        }
    }

    void render(GameWorld w, RenderContext ctx) {
        Boxes b = act.boxes;
        if (state == RACE) b.draw(ctx, w, CYAN, true, tx, 0f, tz, 1.2f, 40f, 1.2f, w.time * 60f);
        else if (state == SALE && shop != null) b.draw(ctx, w, PINK, true, shop.pos.x, 0f, shop.pos.z, 0.9f, 30f, 0.9f, w.time * 60f);
    }

    void drawHud(GameWorld w, Hud hud) {
        if (state == RACE) {
            sb.setLength(0);
            sb.append("RENNEN  ").append(Math.max(0, (int) (limit - eventTime))).append(" S  ")
                    .append((int) Places.dist2d(w.player.pos, tx, tz)).append(" M");
            hud.drawText(sb.toString(), hud.W() / 2, hud.H() - 70 * hud.scale, 1f, CYANC, 1);
        } else if (state == SALE && shop != null) {
            sb.setLength(0);
            sb.append("SONDERANGEBOT  ").append(Math.max(0, (int) (120f - eventTime))).append(" S");
            hud.drawText(sb.toString(), hud.W() / 2, hud.H() - 70 * hud.scale, 0.9f, PINKC, 1);
        }
    }

}
