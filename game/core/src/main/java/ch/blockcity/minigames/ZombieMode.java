package ch.blockcity.minigames;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.combat.CombatUtil;
import ch.blockcity.combat.Weapon;
import ch.blockcity.combat.WeaponSystem;
import ch.blockcity.economy.MenuPanel;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.npc.PedestrianSystem;
import ch.blockcity.render.RenderContext;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;

/** Zombie-Ueberlebensmodus: Wellen von Zombies rund um den Spieler. */
final class ZombieMode {
    final Minigames mg;
    final GameWorld w;
    boolean active;
    int wave, kills, earned, toSpawn, aliveLimit;
    float breakT, spawnT, bannerT, deadT, saved;
    boolean waveRunning, over;
    private final Array<Zombie> zs = new Array<>();
    private float savedDayTime;
    private int pendingPay, hW = -1, hL = -1, hK = -1, hE = -1, hB = -1;
    private String sW = "", sL = "", sK = "", sE = "", sBan = "", sB = "";

    // Pickups zwischen den Wellen: 0 = Leben, 1 = Munition
    static final int MAXPK = 6;
    private final float[] pkx = new float[MAXPK], pkz = new float[MAXPK];
    private final int[] pkk = new int[MAXPK];
    private final float[][] pkMark = new float[MAXPK][5];
    private int pkN;
    private float clearT, spin, dirA0;
    private int dirN;
    private final float[] dirs = new float[4];
    private String sClear = "";
    private static Model pkModel;
    private ModelInstance pkHealth, pkAmmo;
    private final com.badlogic.gdx.math.Vector3 t3 = new com.badlogic.gdx.math.Vector3();

    ZombieMode(Minigames mg) {
        this.mg = mg; this.w = mg.w;
        try {
            if (pkModel == null) {
                ModelBuilder mb = new ModelBuilder();
                mb.begin();
                com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder a = mb.part("h", GL20.GL_TRIANGLES, Usage.Position | Usage.Normal, new Material(ColorAttribute.createDiffuse(0.9f, 0.15f, 0.15f, 1f)));
                com.badlogic.gdx.graphics.g3d.utils.shapebuilders.BoxShapeBuilder.build(a, 0.7f, 0.7f, 0.7f);
                a.setVertexTransform(new com.badlogic.gdx.math.Matrix4().setToTranslation(0, 0.5f, 0));
                com.badlogic.gdx.graphics.g3d.utils.shapebuilders.BoxShapeBuilder.build(a, 0.2f, 0.9f, 0.9f);
                com.badlogic.gdx.graphics.g3d.utils.shapebuilders.BoxShapeBuilder.build(a, 0.9f, 0.2f, 0.9f);
                com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder b = mb.part("a", GL20.GL_TRIANGLES, Usage.Position | Usage.Normal, new Material(ColorAttribute.createDiffuse(0.95f, 0.8f, 0.15f, 1f)));
                b.setVertexTransform(new com.badlogic.gdx.math.Matrix4().setToTranslation(0, 0.5f, 0));
                com.badlogic.gdx.graphics.g3d.utils.shapebuilders.BoxShapeBuilder.build(b, 0.8f, 0.5f, 0.5f);
                pkModel = mb.end();
            }
            pkHealth = new ModelInstance(pkModel, "h");
            pkAmmo = new ModelInstance(pkModel, "a");
        } catch (Throwable t) { pkHealth = pkAmmo = null; }
    }

    void start() {
        if (active || mg.active != null) return;
        if (w.player.dead) return;
        active = true; over = false;
        Minigames.zombieActive = true;
        wave = 0; kills = 0; earned = 0; deadT = 0;
        savedDayTime = w.dayTime;
        // (Tageszeit bleibt unveraendert)
        clearPeds();
        WeaponSystem ws = WeaponSystem.get(w);
        if (ws != null) {
            if (!ws.hasWeapon(Weapon.PISTOL) && !ws.hasWeapon(Weapon.SMG) && !ws.hasWeapon(Weapon.RIFLE) && !ws.hasWeapon(Weapon.SHOTGUN)) ws.giveWeapon(Weapon.PISTOL, 120);
            if (ws.weapon().id == Weapon.FISTS || ws.weapon().id == Weapon.BAT) { for (int id : new int[]{Weapon.RIFLE, Weapon.SMG, Weapon.SHOTGUN, Weapon.PISTOL}) if (ws.hasWeapon(id)) { ws.select(id); break; } }
        }
        w.player.health = Math.max(w.player.health, 60f);
        nextWave();
        w.toast("ZOMBIE-MODUS! Überlebe die Wellen.", 3.5f, new Color(0.5f, 1f, 0.4f, 1f));
    }

    private void clearPeds() {
        PedestrianSystem ps = w.system(PedestrianSystem.class);
        if (ps != null) for (int i = 0; i < ps.peds.size; i++) ps.peds.get(i).removed = true;
    }

    private void nextWave() {
        wave++;
        toSpawn = Math.min(48, 6 + 4 * (wave - 1));
        aliveLimit = Math.min(26, 10 + 2 * wave);
        waveRunning = true; bannerT = 3f; spawnT = 1f;
        WeaponSystem ws = WeaponSystem.get(w);
        if (ws != null) for (int id : new int[]{Weapon.PISTOL, Weapon.SMG, Weapon.RIFLE, Weapon.SHOTGUN}) if (ws.hasWeapon(id)) ws.addAmmo(id, Weapon.ALL[id].clip * 2);
        if (wave > 1) { w.player.health = Math.min(w.player.maxHealth, w.player.health + 25f); }
    }

    void onKilled(Actor victim, Actor killer) {
        if (!(victim instanceof Zombie)) return;
        Zombie z = (Zombie) victim;
        if (z.counted) return;
        z.counted = true;
        if (!active) return;
        kills++;
        int pay = 10 + wave * 2;
        earned += pay; pendingPay += pay; // nicht hier addMoney: Listener-Iteration ist nicht verschachtelbar
    }

    void update(float dt) {
        if (!active) return;
        Minigames.zombieActive = true;
        if (w.wantedLevel > 0) w.wantedLevel = 0;
        if (pendingPay > 0) { int pp = pendingPay; pendingPay = 0; w.addMoney(pp, null); }
        if (w.player.dead) { deadT += dt; if (deadT > 2f) end(true); return; }
        if (bannerT > 0) bannerT -= dt;
        // Aufraeumen + Aktualisieren
        int alive = 0;
        for (int i = zs.size - 1; i >= 0; i--) {
            Zombie z = zs.get(i);
            if (z.removed) { zs.removeIndex(i); continue; }
            z.tick(w, dt);
            if (!z.dead) {
                alive++;
                float dx = z.pos.x - w.player.pos.x, dz = z.pos.z - w.player.pos.z;
                float d2 = dx * dx + dz * dz;
                if (d2 > 75f * 75f || z.pos.y < -3f || (z.stuckT > 5f)) respawn(z);
                else runOver(z);
            }
        }
        if (waveRunning) {
            spawnT -= dt;
            if (toSpawn > 0 && alive < aliveLimit && spawnT <= 0f) {
                spawnT = Math.max(0.25f, 1.1f - 0.05f * wave);
                if (spawn()) toSpawn--;
            }
            if (toSpawn <= 0 && alive == 0) {
                waveRunning = false; breakT = 6f;
                int bonus = 60 * wave;
                earned += bonus;
                w.addMoney(bonus, "Welle " + wave + " geschafft");
            }
        } else {
            breakT -= dt;
            if (breakT <= 0f) nextWave();
        }
    }

    private void runOver(Zombie z) {
        Vehicle v = w.player.vehicle;
        if (v == null || Math.abs(v.speed) < 4f) return;
        float dx = z.pos.x - v.pos.x, dz = z.pos.z - v.pos.z;
        float f = dx * v.forwardX() + dz * v.forwardZ(), lat = -dx * v.forwardZ() + dz * v.forwardX();
        if (Math.abs(f) < v.length * 0.5f + 0.4f && Math.abs(lat) < v.width * 0.5f + 0.4f) {
            CombatUtil.applyDamage(w, z, Math.abs(v.speed) * 9f, w.player);
            z.vel.x += v.forwardX() * v.speed * 0.6f; z.vel.z += v.forwardZ() * v.speed * 0.6f; z.vel.y = 4f; z.onGround = false;
            if (!z.dead) z.knockdownTimer = 1.5f;
        }
    }

    private boolean place(Zombie z) {
        for (int k = 0; k < 14; k++) {
            float a = w.rnd.nextFloat() * MathUtils.PI2, d = 24f + w.rnd.nextFloat() * 20f;
            float x = w.player.pos.x + MathUtils.sin(a) * d, zz = w.player.pos.z + MathUtils.cos(a) * d;
            int cx = CityMap.cellOf(x), cz = CityMap.cellOf(zz);
            byte t = w.city.tile(cx, cz);
            if (t == CityMap.WATER || t == CityMap.BUILDING || t == CityMap.TREE || !CityMap.inside(cx, cz)) continue;
            if (w.city.isSolid(cx, cz, 0f)) continue;
            z.pos.set(x, w.groundHeight(x, zz, 0f), zz);
            z.stuckT = 0f; z.avoidT = 0f; z.lastX = x; z.lastZ = zz;
            return true;
        }
        return false;
    }

    private void respawn(Zombie z) { place(z); }

    private boolean spawn() {
        Zombie z = new Zombie(w, wave);
        if (!place(z)) return false;
        w.npcs.add(z); zs.add(z);
        return true;
    }

    void end(boolean died) {
        if (!active) return;
        active = false;
        Minigames.zombieActive = false;
        for (int i = 0; i < zs.size; i++) zs.get(i).removed = true;
        zs.clear();

        int reached = waveRunning ? wave : wave; 
        boolean rec = false;
        if (reached > Minigames.bestWave || (reached == Minigames.bestWave && kills > Minigames.bestKills)) { Minigames.bestWave = reached; rec = true; }
        if (kills > Minigames.bestKills) Minigames.bestKills = kills;
        mg.save();
        MenuPanel p = new MenuPanel("Zombie-Modus beendet");
        p.text = (died ? "Die Zombies haben dich erwischt." : "Du hast den Modus beendet.") + "\nErreichte Welle: " + reached + "\nZombies erledigt: " + kills
                + "\nVerdient: " + earned + " CHF\n" + (rec ? "NEUER REKORD!" : "Rekord: Welle " + Minigames.bestWave + ", " + Minigames.bestKills + " Zombies");
        p.add("Nochmal spielen", null, pp -> { MenuUi.close(); start(); });
        p.add("Beenden", null, pp -> MenuUi.close());
        MenuUi.open(p);
        ch.blockcity.audio.AudioSystem.play(w, "click", 1f);
    }

    void render3d(RenderContext ctx) { }

    String debug() {
        if (zs.size == 0) return "";
        Zombie z = zs.get(0);
        return "z0 d=" + (int) z.pos.dst(w.player.pos) + " sp=" + z.speed + " vel=" + (int) z.vel.len() + " st=" + z.stuckT + " n=" + zs.size + " inw=" + w.npcs.contains(z, true);
    }

    void drawHud(Hud hud) {
        if (!active) return;
        float W = hud.W(), H = hud.H();
        int alive = 0;
        for (int i = 0; i < zs.size; i++) if (!zs.get(i).dead) alive++;
        int left = alive + toSpawn;
        float bx = Math.max(W * 0.02f, hud.safeX()), by = H * 0.46f, bh = H * 0.2f;
        hud.box(bx, by, H * 0.42f, bh, 0, 0, 0, 0.5f);
        float ty = by + bh - H * 0.015f, st = H * 0.045f;
        if (wave != hW || left != hL || kills != hK || earned != hE) {
            hW = wave; hL = left; hK = kills; hE = earned;
            sW = "WELLE " + wave; sL = "ZOMBIES: " + left; sK = "ERLEDIGT: " + kills; sE = "VERDIENT: " + earned + " CHF";
            sBan = "WELLE " + wave;
        }
        hud.drawText(sW, bx + H * 0.02f, ty, 0.9f, Ui.GOLD, 0);
        hud.drawText(sL, bx + H * 0.02f, ty - st, 0.8f, Ui.GREEN, 0);
        hud.drawText(sK, bx + H * 0.02f, ty - 2 * st, 0.8f, Ui.GREEN, 0);
        hud.drawText(sE, bx + H * 0.02f, ty - 3 * st, 0.8f, Ui.GREEN, 0);
        if (bannerT > 0) hud.drawText(sBan, W / 2, H * 0.62f, 3f, Ui.RED, 1);
        else if (!waveRunning && !over) {
            int bt = (int) Math.ceil(breakT);
            if (bt != hB) { hB = bt; sB = "NÄCHSTE WELLE IN " + bt; }
            hud.drawText(sB, W / 2, H * 0.62f, 1.2f, Ui.GOLD, 1);
        }
    }
}
