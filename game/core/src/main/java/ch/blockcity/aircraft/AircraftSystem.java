package ch.blockcity.aircraft;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityGenerator;
import ch.blockcity.city.CityMap;
import ch.blockcity.entity.Player;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;

/** Spawnt geparkte Flugzeuge/Helikopter, respawnt sie, und verwaltet den Fallschirm-Absprung. */
public class AircraftSystem implements GameSystem {
    private static final int K_PROP = 0, K_STUNT = 1, K_JET = 2, K_HELI = 3, K_HELI_BIG = 4;

    private static final class Slot {
        int kind; float x, y, z, yaw; Aircraft ac;
    }

    private final Array<Slot> slots = new Array<>();
    private final Array<ModelInstance> pads = new Array<>();
    private ModelInstance chuteInst;
    private boolean inited, chuting;
    private float timer;

    public static AircraftSystem get(GameWorld w) { return w.system(AircraftSystem.class); }

    public boolean isParachuting() { return chuting; }

    private void init(GameWorld w) {
        inited = true;
        AircraftModels.registerAll(w.models);
        padModel = w.models.get("ac_pad");
        chuteInst = new ModelInstance(w.models.get("ac_chute"));
        float half = (float) Math.PI / 2f;
        float rowZ = (CityGenerator.AP_Z0 + 33.5f) * CityMap.CELL;
        float x0 = CityGenerator.AP_X0;
        addSlot(K_PROP, (x0 + 16f) * CityMap.CELL, 0, rowZ, half);
        addSlot(K_STUNT, (x0 + 27f) * CityMap.CELL, 0, rowZ, half);
        addSlot(K_JET, (x0 + 40f) * CityMap.CELL, 0, rowZ, half);
        float hx = (x0 + 54f) * CityMap.CELL, hz = (CityGenerator.AP_Z0 + 39f) * CityMap.CELL;
        addSlot(K_HELI, hx, 0, hz, 0f);
        addPad(hx, 0, hz);
        addSlot(K_PROP, CityMap.cellCenter(144), 0, CityMap.cellCenter(599), MathUtils.PI);
        addSlot(K_JET, CityMap.cellCenter(162), 0, CityMap.cellCenter(599), MathUtils.PI);
        // Hubschrauber auf hohen Dächern der Innenstadt
        int found = 0;
        Array<CityMap.Building> bs = w.city.buildings;
        for (int pass = 0; pass < 2 && found < 2; pass++) {
            for (int i = 0; i < bs.size && found < 2; i++) {
                CityMap.Building b = bs.get(i);
                if (b.height <= 40f || b.x1 - b.x0 < 3 || b.z1 - b.z0 < 3) continue;
                if (pass == 0 && b.kind != CityMap.D_DOWNTOWN) continue;
                float cx = (b.x0 + b.x1) * 0.5f * CityMap.CELL, cz = (b.z0 + b.z1) * 0.5f * CityMap.CELL;
                boolean near = false;
                for (Slot s : slots) if (s.y > 0 && Math.abs(s.x - cx) + Math.abs(s.z - cz) < 300f) near = true;
                if (near) continue;
                addSlot(found == 0 ? K_HELI_BIG : K_HELI, cx, b.height, cz, MathUtils.random(0f, 6.28f));
                addPad(cx, b.height, cz);
                found++;
            }
        }
        for (Slot s : slots) if (westfeld(s) || debugAircraft()) spawn(w,s);
    }

    private boolean westfeld(Slot s) { return s.z == CityMap.cellCenter(599); }

    private static boolean debugAircraft() { return System.getenv("BLOCKCITY_SCENARIO") != null; }

    private void addSlot(int kind, float x, float y, float z, float yaw) {
        Slot s = new Slot();
        s.kind = kind; s.x = x; s.y = y; s.z = z; s.yaw = yaw;
        slots.add(s);
    }

    private void addPad(float x, float y, float z) {
        ModelInstance p = padFor();
        p.transform.setToTranslation(x, y + 0.02f, z);
        pads.add(p);
    }

    private ModelInstance padFor() { return new ModelInstance(padModel); }
    private com.badlogic.gdx.graphics.g3d.Model padModel;

    private void spawn(GameWorld w, Slot s) {
        Aircraft a;
        switch (s.kind) {
            case K_PROP: a = Airplane.create(w, Airplane.PROP, s.x, s.z, s.yaw); break;
            case K_STUNT: a = Airplane.create(w, Airplane.STUNT, s.x, s.z, s.yaw); break;
            case K_JET: a = Airplane.create(w, Airplane.JET, s.x, s.z, s.yaw); break;
            case K_HELI_BIG: a = Helicopter.create(w, true, s.x, s.y, s.z, s.yaw); break;
            default: a = Helicopter.create(w, false, s.x, s.y, s.z, s.yaw); break;
        }
        s.ac = a;
    }

    @Override
    public void update(GameWorld w, float dt) {
        if (!inited) init(w);
        Player p = w.player;

        // Absprung
        if (p.vehicle instanceof Aircraft && w.controls.actionPressed && !p.dead) {
            Aircraft a = (Aircraft) p.vehicle;
            if (a.isAircraftAirborne()) bailOut(w, a);
        }
        // Fallschirm aus dem Laden, sobald ich richtig falle
        if (!chuting && p.fallschirme > 0 && p.vehicle == null && !p.dead && !p.onGround && p.vel.y < -7f
                && p.pos.y - w.groundHeight(p.pos.x, p.pos.z, p.pos.y) > 7f) {
            p.claimAction("FALLSCHIRM");
            if (w.controls.actionPressed) { w.controls.actionPressed = false; p.fallschirme--; chuting = true; w.toast(p.fallschirme > 0 ? "Noch " + p.fallschirme + " Fallschirme" : "Das war dein letzter Fallschirm", 2f); }
        }
        // Fallschirm
        if (chuting) {
            if (p.vehicle != null || p.dead || p.onGround) chuting = false;
            else if (gleit) {
                // Der Gleitschirm fliegt immer vorwärts, ich lenke mit dem Blick
                p.vel.x = MathUtils.sin(w.camera.yaw) * 13; p.vel.z = MathUtils.cos(w.camera.yaw) * 13;
                float vor = w.city.boden(p.pos.x + p.vel.x, p.pos.z + p.vel.z);
                boolean hang = vor < w.city.boden(p.pos.x, p.pos.z) - 1.5f && p.pos.y - vor < 25; // Aufwind am Hang
                auftrieb -= dt;
                float sink = auftrieb > 0 ? 4 : hang ? -.9f : -2.3f;
                if (p.vel.y < sink) p.vel.y = sink;
            }
            else if (p.vel.y < -4f) p.vel.y = -4f;
            if (!chuting) gleit = false;
        }

        // Respawn / Despawn
        timer += dt;
        if (timer > 1.5f) {
            timer = 0;
            for (int i = 0; i < slots.size; i++) {
                Slot s = slots.get(i);
                float hx = p.pos.x - s.x, hz = p.pos.z - s.z;
                float homeD2 = hx * hx + hz * hz;
                Aircraft a = s.ac;
                if (a == null || a.removed) {
                    if (westfeld(s) || homeD2 > 120f * 120f && debugAircraft()) spawn(w, s);
                } else if (a.driver == null && !a.exploded) {
                    float dx = p.pos.x - a.pos.x, dz = p.pos.z - a.pos.z;
                    if ((!westfeld(s) || a.pos.dst2(s.x,a.pos.y,s.z)>400f) && dx*dx+dz*dz>320f*320f && homeD2>160f*160f) a.removed = true;
                }
            }
        }
    }

    private boolean gleit;
    private float auftrieb;
    /** Öffnet den Schirm sofort, zum Beispiel nach dem Wingsuit. */
    public void schirm() { chuting = true; gleit = false; }
    /** Start mit dem Gleitschirm von einem Gipfel. */
    public void gleiten(GameWorld w) {
        Player p = w.player;
        p.pos.y += 1.2f;
        p.vel.set(MathUtils.sin(w.camera.yaw) * 10, 5f, MathUtils.cos(w.camera.yaw) * 10);
        p.onGround = false;
        chuting = gleit = true;
        auftrieb = 3;
    }

    private void bailOut(GameWorld w, Aircraft a) {
        Player p = w.player;
        p.exitVehicle(w);
        float lx = MathUtils.cos(a.yaw), lz = -MathUtils.sin(a.yaw);
        p.pos.set(a.pos.x + lx * 2.5f, a.pos.y + 1f, a.pos.z + lz * 2.5f);
        p.vel.set(a.vel.x * 0.4f, 2f, a.vel.z * 0.4f);
        p.onGround = false;
        chuting = true;
        w.toast("FALLSCHIRM!", 2f, new Color(1f, 0.7f, 0.2f, 1f));
    }

    @Override
    public void render3d(GameWorld w, RenderContext ctx) {
        for (int i = 0; i < pads.size; i++) {
            ModelInstance pd = pads.get(i);
            pd.transform.getTranslation(tmpV);
            ctx.draw(pd, tmpV, 7f);
        }
        if (chuting && chuteInst != null) {
            Player p = w.player;
            chuteInst.transform.setToTranslation(p.pos).rotate(com.badlogic.gdx.math.Vector3.Y, w.camera.yaw * MathUtils.radiansToDegrees);
            ctx.draw(chuteInst, p.pos, 6f);
        }
    }
    private final com.badlogic.gdx.math.Vector3 tmpV = new com.badlogic.gdx.math.Vector3();
}
