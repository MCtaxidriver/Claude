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
import com.badlogic.gdx.math.Vector3;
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
    final float[] pkx = new float[MAXPK], pkz = new float[MAXPK];
    private final int[] pkk = new int[MAXPK];
    private final float[][] pkMark = new float[MAXPK][5];
    int pkN;
    float clearT; private float spin, dirA0;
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

    // ---------------- Zusammen ----------------
    /** Nummer des Mitspielers, dessen Wellen ich mitkämpfe. Die Zombies rechnet sein Gerät. */
    int hilft;
    private int hRest; private boolean hPause; private float hPauseT, sendeT;

    void helfen(int chef) {
        if (active || w.player.dead) return;
        hilft = chef; kills = earned = 0; wave = 0; pkN = 0; hPause = false; bannerT = 0; clearT = 0;
        clearPeds(); ausruesten();
        w.toast("Ihr kämpft zusammen gegen die Zombies!", 3.5f, new Color(0.5f, 1f, 0.4f, 1f));
    }
    void hilfeEnde(String grund) {
        if (hilft == 0) return;
        hilft = 0; pkN = 0; Minigames.zombieActive = false;
        if (kills > Minigames.bestKills) Minigames.bestKills = kills;
        if (wave > Minigames.bestWave) Minigames.bestWave = wave;
        mg.save();
        ch.blockcity.netz.Netz.inst.truppe.verlassen();
        w.toast((grund == null ? "" : grund + ". ") + kills + " Zombies erledigt, " + earned + " CHF verdient", 5f, new Color(1f, 0.85f, 0.3f, 1f));
    }
    void post(ch.blockcity.netz.Mitspieler m, String[] p) {
        if (hilft != m.nr) return;
        switch (p[1]) {
            case "ZW" -> {
                int neu = Integer.parseInt(p[2]);
                if (neu != wave) { boolean erste = wave == 0; wave = neu; bannerT = 3; pkN = 0; staerken(!erste); if (!erste) ch.blockcity.activities.Challenges.bump(ch.blockcity.activities.Challenges.WAVE); }
                hRest = Integer.parseInt(p[3]);
                boolean pause = p[4].equals("1");
                if (pause && !hPause) { int bonus = 20 * wave; earned += bonus; w.addMoney(bonus, "Welle " + wave + " geschafft"); clearT = 3; sClear = "WELLE GESCHAFFT! +" + bonus + " CHF"; }
                hPause = pause; hPauseT = Float.parseFloat(p[5]);
            }
            case "ZP" -> { pkN = 0; if (p.length > 2 && !p[2].isEmpty()) for (String s : p[2].split(";")) { String[] q = s.split(","); if (pkN < MAXPK) { pkx[pkN] = Float.parseFloat(q[0]); pkz[pkN] = Float.parseFloat(q[1]); pkk[pkN++] = Integer.parseInt(q[2]); } } }
            case "ZE" -> hilfeEnde("Die Zombies sind weg");
            default -> { }
        }
    }
    private void sende(String s) { if (ch.blockcity.netz.Truppe.helferZahl() > 0) ch.blockcity.netz.Netz.inst.truppe.melde(s); }
    private void hilfeUpdate(float dt) {
        Minigames.zombieActive = true;
        if (w.wantedLevel > 0) w.wantedLevel = 0;
        if (pendingPay > 0) { int pp = pendingPay; pendingPay = 0; w.addMoney(pp, null); }
        if (bannerT > 0) bannerT -= dt;
        if (clearT > 0) clearT -= dt;
        hPauseT = Math.max(0, hPauseT - dt);
        spin += dt * 120f;
        if (w.player.dead) { hilfeEnde("Die Zombies haben dich erwischt"); return; }
        collectPickups();
    }
    private void ausruesten() {
        WeaponSystem ws = WeaponSystem.get(w);
        if (ws != null) {
            if (!ws.hasWeapon(Weapon.PISTOL) && !ws.hasWeapon(Weapon.SMG) && !ws.hasWeapon(Weapon.RIFLE) && !ws.hasWeapon(Weapon.SHOTGUN)) ws.giveWeapon(Weapon.PISTOL, 120);
            if (ws.weapon().id == Weapon.FISTS || ws.weapon().id == Weapon.BAT) { for (int id : new int[]{Weapon.RIFLE, Weapon.SMG, Weapon.SHOTGUN, Weapon.PISTOL}) if (ws.hasWeapon(id)) { ws.select(id); break; } }
        }
        w.player.health = Math.max(w.player.health, 60f);
    }
    private void staerken(boolean heilen) {
        WeaponSystem ws = WeaponSystem.get(w);
        if (ws != null) for (int id : new int[]{Weapon.PISTOL, Weapon.SMG, Weapon.RIFLE, Weapon.SHOTGUN}) if (ws.hasWeapon(id)) ws.addAmmo(id, Weapon.ALL[id].clip * 2);
        if (heilen) w.player.health = Math.min(w.player.maxHealth, w.player.health + 25f);
    }
    /** Irgendjemand von uns, damit die Zombies nicht nur zu mir kommen. */
    private ch.blockcity.entity.Character einer() {
        if (!ch.blockcity.netz.Netz.zusammen()) return w.player;
        var leute = ch.blockcity.netz.Netz.inst.leute;
        int i = w.rnd.nextInt(leute.size + 1);
        if (i == leute.size || !ch.blockcity.netz.Netz.inst.truppe.beiMir(leute.get(i)) || leute.get(i).dead || !leute.get(i).hier(w)) return w.player;
        return leute.get(i);
    }

    void start() {
        if (hilft != 0) hilfeEnde(null);
        if (active || mg.active != null) return;
        if (w.player.dead) return;
        active = true; over = false;
        Minigames.zombieActive = true;
        wave = 0; kills = 0; earned = 0; deadT = 0;
        savedDayTime = w.dayTime;
        // (Tageszeit bleibt unveraendert)
        clearPeds();
        ausruesten();
        nextWave();
        w.toast("ZOMBIE-MODUS! Überlebe die Wellen.", 3.5f, new Color(0.5f, 1f, 0.4f, 1f));
    }

    private void clearPeds() {
        PedestrianSystem ps = w.system(PedestrianSystem.class);
        if (ps != null) for (int i = 0; i < ps.peds.size; i++) ps.peds.get(i).removed = true;
    }

    private void spawnPickups() {
        pkN = 0;
        for (int i = 0; i < MAXPK && pkN < 4; i++) {
            for (int k = 0; k < 12; k++) {
                float a = w.rnd.nextFloat() * MathUtils.PI2, d = 5f + w.rnd.nextFloat() * 9f;
                float x = w.player.pos.x + MathUtils.sin(a) * d, z = w.player.pos.z + MathUtils.cos(a) * d;
                int cx = CityMap.cellOf(x), cz = CityMap.cellOf(z);
                byte t = w.city.tile(cx, cz);
                if (!CityMap.inside(cx, cz) || t == CityMap.WATER || t == CityMap.BUILDING || t == CityMap.TREE || w.city.isSolid(cx, cz, 0f)) continue;
                pkx[pkN] = x; pkz[pkN] = z; pkk[pkN] = pkN % 2; pkN++;
                break;
            }
        }
        StringBuilder b = new StringBuilder("ZP|");
        for (int i = 0; i < pkN; i++) b.append(i > 0 ? ";" : "").append(Math.round(pkx[i])).append(',').append(Math.round(pkz[i])).append(',').append(pkk[i]);
        sende(b.toString());
        if (pkN > 0) w.toast("Leben und Munition liegen bereit!", 2.5f, new Color(0.5f, 1f, 0.5f, 1f));
    }

    private void collectPickups() {
        if (pkN == 0) return;
        float px = w.player.pos.x, pz = w.player.pos.z;
        float r = w.player.vehicle != null ? 3.5f : 1.8f;
        for (int i = pkN - 1; i >= 0; i--) {
            float dx = pkx[i] - px, dz = pkz[i] - pz;
            if (dx * dx + dz * dz > r * r) continue;
            if (pkk[i] == 0) { w.player.health = Math.min(w.player.maxHealth, w.player.health + 35f); w.toast("+35 Leben", 1.5f, new Color(1f, 0.5f, 0.5f, 1f)); }
            else {
                WeaponSystem ws = WeaponSystem.get(w);
                if (ws != null) for (int id : new int[]{Weapon.PISTOL, Weapon.SMG, Weapon.RIFLE, Weapon.SHOTGUN}) if (ws.hasWeapon(id)) ws.addAmmo(id, Weapon.ALL[id].clip * 2);
                w.toast("+ Munition", 1.5f, new Color(1f, 0.9f, 0.4f, 1f));
            }
            pkx[i] = pkx[pkN - 1]; pkz[i] = pkz[pkN - 1]; pkk[i] = pkk[pkN - 1]; pkN--;
        }
    }

    private void nextWave() {
        pkN = 0;
        wave++; if (wave > 1) ch.blockcity.activities.Challenges.bump(ch.blockcity.activities.Challenges.WAVE);
        // Richtungen: jede Welle kommen Zombies aus 1-4 Himmelsrichtungen
        dirN = Math.min(4, 1 + (wave + 1) / 2);
        dirA0 = w.rnd.nextFloat() * MathUtils.PI2;
        for (int i = 0; i < dirN; i++) dirs[i] = dirA0 + i * MathUtils.PI2 / dirN;
        int helfer = ch.blockcity.netz.Truppe.helferZahl(); // zu zweit kommen auch mehr
        toSpawn = Math.min(48 + 12 * helfer, Math.round((6 + 4 * (wave - 1)) * (1 + .7f * helfer)));
        aliveLimit = Math.min(26 + 4 * helfer, 10 + 2 * wave + 4 * helfer);
        waveRunning = true; bannerT = 3f; spawnT = 1f;
        staerken(wave > 1);
    }

    void onKilled(Actor victim, Actor killer) {
        if (hilft != 0 && victim instanceof ch.blockcity.netz.FremdMensch m && m.art == 'Z' && killer == w.player) { kills++; int lohn = 2 + wave; earned += lohn; pendingPay += lohn; return; }
        if (!(victim instanceof Zombie)) return;
        Zombie z = (Zombie) victim;
        if (z.counted) return;
        z.counted = true;
        if (!active) return;
        kills++;
        if (killer instanceof ch.blockcity.netz.Mitspieler) return; // das Geld bekommt, wer getroffen hat
        int pay = 2 + wave;
        earned += pay; pendingPay += pay; // nicht hier addMoney: Listener-Iteration ist nicht verschachtelbar
    }

    void update(float dt) {
        if (hilft != 0) { hilfeUpdate(dt); return; }
        if (!active) return;
        Minigames.zombieActive = true;
        if (w.wantedLevel > 0) w.wantedLevel = 0;
        if (pendingPay > 0) { int pp = pendingPay; pendingPay = 0; w.addMoney(pp, null); }
        if ((sendeT -= dt) <= 0) { sendeT = .5f; int n = toSpawn; for (Zombie z : zs) if (!z.dead) n++; sende("ZW|" + wave + "|" + n + "|" + (waveRunning ? 0 : 1) + "|" + Math.max(0, Math.round(breakT * 10) / 10f)); }
        if (w.player.dead) { deadT += dt; if (deadT > 2f) end(true); return; }
        if (bannerT > 0) bannerT -= dt;
        if (clearT > 0) clearT -= dt;
        spin += dt * 120f;
        collectPickups();
        // Aufraeumen + Aktualisieren
        int alive = 0;
        for (int i = zs.size - 1; i >= 0; i--) {
            Zombie z = zs.get(i);
            if (z.removed) { zs.removeIndex(i); continue; }
            z.tick(w, dt);
            if (!z.dead) {
                alive++;
                Vector3 nah = ch.blockcity.netz.Netz.naechster(w, z.pos, true).pos;
                float dx = z.pos.x - nah.x, dz = z.pos.z - nah.z;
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
                int bonus = 20 * wave;
                earned += bonus;
                w.addMoney(bonus, "Welle " + wave + " geschafft");
                clearT = 3f; sClear = "WELLE GESCHAFFT! +" + bonus + " CHF";
                spawnPickups();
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
        Vector3 um = einer().pos;
        for (int k = 0; k < 14; k++) {
            float a = dirN > 0 && k < 10 ? dirs[w.rnd.nextInt(dirN)] + (w.rnd.nextFloat() - 0.5f) * 0.9f : w.rnd.nextFloat() * MathUtils.PI2, d = 24f + w.rnd.nextFloat() * 20f;
            float x = um.x + MathUtils.sin(a) * d, zz = um.z + MathUtils.cos(a) * d;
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
        if (wave >= 4 && w.rnd.nextFloat() < 0.25f) { z.speed = Math.min(6.5f, z.speed * 1.5f); z.maxHealth = z.health = z.health * 0.6f; }
        w.npcs.add(z); zs.add(z);
        return true;
    }

    void end(boolean died) {
        if (!active) return;
        sende("ZE");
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

    void render3d(RenderContext ctx) {
        if (!active && hilft == 0 || pkN == 0 || pkHealth == null) return;
        ch.blockcity.ui.Hud hud = mg.screen != null ? mg.screen.hud : null;
        for (int i = 0; i < pkN; i++) {
            ModelInstance m = pkk[i] == 0 ? pkHealth : pkAmmo;
            float y = w.groundHeight(pkx[i], pkz[i], 0f);
            m.transform.setToTranslation(pkx[i], y + 0.4f + 0.15f * MathUtils.sinDeg(spin * 2f), pkz[i]).rotate(0, 1, 0, spin);
            ctx.batch.render(m, ctx.env);
            if (hud != null) {
                float[] mk = pkMark[i]; mk[0] = pkx[i]; mk[1] = pkz[i];
                if (pkk[i] == 0) { mk[2] = 1f; mk[3] = 0.2f; mk[4] = 0.2f; } else { mk[2] = 1f; mk[3] = 0.9f; mk[4] = 0.2f; }
                hud.markers.add(mk);
            }
        }
    }

    String debug() {
        if (zs.size == 0) return "";
        Zombie z = zs.get(0);
        return "z0 d=" + (int) z.pos.dst(w.player.pos) + " sp=" + z.speed + " vel=" + (int) z.vel.len() + " st=" + z.stuckT + " n=" + zs.size + " inw=" + w.npcs.contains(z, true);
    }

    void drawHud(Hud hud) {
        if (!active && hilft == 0) return;
        float W = hud.W(), H = hud.H();
        int alive = 0;
        for (int i = 0; i < zs.size; i++) if (!zs.get(i).dead) alive++;
        int left = hilft != 0 ? hRest : alive + toSpawn;
        boolean waveRunning = hilft != 0 ? !hPause : this.waveRunning;
        float breakT = hilft != 0 ? hPauseT : this.breakT;
        float bx = Math.max(W * 0.02f, hud.safeX()), by = H * 0.46f, bh = H * 0.2f;
        hud.box(bx, by, H * 0.42f, bh, .05f, .07f, .1f, .8f);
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
        if (bannerT <= 0 && waveRunning) hud.drawText("ZIELEN UND FEUER! NACH JEDER WELLE: LEBEN + MUNITION EINSAMMELN", W * 0.42f, H * 0.28f, 0.8f, Ui.GREY, 1);
        if (clearT > 0 && bannerT <= 0) hud.drawText(sClear, W / 2, H * 0.7f, 1.4f, Ui.GREEN, 1);
        if (bannerT > 0) hud.drawText(sBan, W / 2, H * 0.62f, 3f, Ui.RED, 1);
        else if (!waveRunning && !over) {
            int bt = (int) Math.ceil(breakT);
            if (bt != hB) { hB = bt; sB = "NÄCHSTE WELLE IN " + bt; }
            hud.drawText(sB, W / 2, H * 0.62f, 1.2f, Ui.GOLD, 1);
        }
    }
}
