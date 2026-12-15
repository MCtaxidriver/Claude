package ch.blockcity.combat;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Character;
import ch.blockcity.entity.Player;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.input.Controls;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameListener;
import ch.blockcity.systems.GameSystem;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/**
 * Waffen des Spielers: Inventar, Zielen (Soft-Lock), Schiessen, Nachladen, Drive-by, Raketen/Granaten, Explosionen,
 * Effekte und Waffenladen-Zonen.
 * <p>Öffentliche API für andere Module:
 * <ul>
 *   <li>{@code WeaponSystem.get(world)} – Instanz holen (oder null).</li>
 *   <li>{@code giveWeapon(id, ammo)}, {@code addAmmo(id, n)}, {@code hasWeapon(id)}, {@code removeAllWeapons()} – IDs in {@link Weapon}.</li>
 *   <li>{@code WeaponSystem.spawnExplosion(world, pos, radius, damage, source)} – Explosion mit Feuerball, Schaden, Stoss.</li>
 *   <li>{@link CombatUtil#shootAt} – NPC schiesst auf ein Ziel.</li>
 * </ul>
 */
public class WeaponSystem implements GameSystem, GameListener {
    public static final int N = Weapon.ALL.length;

    // ---------- Inventar ----------
    public final boolean[] owned = new boolean[N];
    /** Schuss im Magazin. */
    public final int[] clip = new int[N];
    /** Reservemunition (ausserhalb des Magazins). */
    public final int[] reserve = new int[N];
    public int current = Weapon.FISTS;
    public float cooldown, reloadTimer;
    public boolean reloading;

    // ---------- Zielen ----------
    /** Aktuelles Soft-Lock-Ziel (oder null). */
    public Actor target;
    /** true, wenn der Spieler gerade schiesst/zielt (für HUD-Farbe). */
    public boolean firing;
    /** Weltpunkt, auf den das Fadenkreuz zeigt (gültig wenn crosshair). */
    public final Vector3 aimPoint = new Vector3();
    public boolean crosshair;

    // ---------- HUD-Rückmeldung ----------
    public float hitMarker, hitMarkerKill, damageFlash;
    private float lastHealth, sinceDamage, aimTimer, sinceCrime = 99f, noAmmoToast;

    // ---------- Shop ----------
    /** Waffenladen in Reichweite (zu Fuss) oder null. */
    public CityMap.PointOfInterest shopNearby;
    /** Offener Laden (Menü) oder null. */
    public CityMap.PointOfInterest shopOpen;
    /** Wird vom Shop-Menü genutzt, um im Öffnungsframe nicht gleich wieder zu schliessen. */
    public boolean shopJustOpened;
    public static final float SHOP_RADIUS = 4f;
    public static final int ARMOR_PRICE = 250;
    private final Array<CityMap.PointOfInterest> shops = new Array<>();
    private final ModelInstance[] shopMarkers;
    private float markerSpin;

    // ---------- Projektile & Explosionen ----------
    private static final int MAX_PROJ = 12;
    private static final class Projectile {
        boolean active, rocket;
        final Vector3 pos = new Vector3(), vel = new Vector3();
        float life, damage, radius, smoke, spin;
        Actor owner, ownerVehicle;
        ModelInstance inst;
    }
    private final Projectile[] projectiles = new Projectile[MAX_PROJ];
    private static final int MAX_EXPL = 16;
    private final float[][] explQueue = new float[MAX_EXPL][5];
    private final Actor[] explSource = new Actor[MAX_EXPL];
    private int explCount;

    final CombatEffects effects;
    private final GameWorld world;
    private final ModelInstance[] weaponInstances = new ModelInstance[N];
    private final Matrix4 mtmp = new Matrix4();
    private final Vector3 v1 = new Vector3(), v2 = new Vector3(), v3 = new Vector3(), dir = new Vector3(), muzzle = new Vector3();
    private Actor excl0, excl1;
    private Actor lastTarget;

    public WeaponSystem(GameWorld world) {
        this.world = world;
        WeaponModels.registerAll(world.models);
        effects = new CombatEffects(world);
        for (Weapon w : Weapon.ALL) {
            if (w.id == Weapon.FISTS) continue;
            weaponInstances[w.id] = new ModelInstance(world.models.get("combat_w_" + w.key));
        }
        for (int i = 0; i < MAX_PROJ; i++) {
            Projectile p = new Projectile();
            projectiles[i] = p;
        }
        for (CityMap.PointOfInterest p : world.city.pois) if ("weapon_shop".equals(p.type)) shops.add(p);
        shopMarkers = new ModelInstance[shops.size * 2];
        for (int i = 0; i < shops.size; i++) {
            ModelInstance gun = new ModelInstance(world.models.get("combat_w_pistol"));
            ModelInstance ring = new ModelInstance(world.models.get(WeaponModels.FX));
            ((ColorAttribute) ring.materials.get(0).get(ColorAttribute.Diffuse)).color.set(0.9f, 0.15f, 0.1f, 1);
            ((ColorAttribute) ring.materials.get(0).get(ColorAttribute.Emissive)).color.set(0.6f, 0.08f, 0.05f, 1);
            shopMarkers[i * 2] = gun;
            shopMarkers[i * 2 + 1] = ring;
        }
        // Startausrüstung: Fäuste + Pistole mit etwas Munition
        owned[Weapon.FISTS] = true;
        giveWeapon(Weapon.PISTOL, 36);
        current = Weapon.FISTS;
        lastHealth = world.player.health;
    }

    /** Instanz im gegebenen Spiel (oder null, falls nicht registriert). */
    public static WeaponSystem get(GameWorld w) {
        if (cached != null && cached.world == w) return cached;
        cached = w.system(WeaponSystem.class);
        return cached;
    }
    private static WeaponSystem cached;

    public Weapon weapon() { return Weapon.ALL[current]; }

    // ---------- Inventar-API ----------

    /** Gibt dem Spieler eine Waffe (falls noch nicht vorhanden) und Munition. */
    public void giveWeapon(int id, int ammo) {
        if (id < 0 || id >= N) return;
        Weapon w = Weapon.ALL[id];
        boolean fresh = !owned[id];
        owned[id] = true;
        if (w.usesAmmo()) {
            reserve[id] += Math.max(0, ammo);
            if (clip[id] < w.clip) {
                int take = Math.min(w.clip - clip[id], reserve[id]);
                clip[id] += take; reserve[id] -= take;
            }
        }
        if (fresh && current == Weapon.FISTS) current = id;
    }

    public void giveWeapon(String key, int ammo) {
        Weapon w = Weapon.byKey(key);
        if (w != null) giveWeapon(w.id, ammo);
    }

    public void addAmmo(int id, int amount) {
        if (id < 0 || id >= N || !owned[id]) return;
        reserve[id] += amount;
        if (current == id && clip[id] == 0 && !reloading) startReload();
    }

    public boolean hasWeapon(int id) { return id >= 0 && id < N && owned[id]; }

    public int totalAmmo(int id) { return clip[id] + reserve[id]; }

    /** Alle Waffen weg (z.B. bei Verhaftung). Fäuste bleiben. */
    public void removeAllWeapons() {
        for (int i = 0; i < N; i++) { owned[i] = i == Weapon.FISTS; clip[i] = 0; reserve[i] = 0; }
        current = Weapon.FISTS;
        reloading = false;
    }

    public void select(int id) {
        if (!hasWeapon(id)) return;
        current = id;
        reloading = false;
        cooldown = Math.max(cooldown, 0.15f);
        Weapon w = weapon();
        if (w.usesAmmo() && clip[id] == 0 && reserve[id] > 0) startReload();
    }

    /** Nächste besessene Waffe mit Munition (Nahkampfwaffen zählen immer). */
    public void nextWeapon() {
        for (int k = 1; k <= N; k++) {
            int id = (current + k) % N;
            if (!owned[id]) continue;
            if (Weapon.ALL[id].usesAmmo() && totalAmmo(id) <= 0) continue;
            select(id);
            return;
        }
    }

    private void startReload() {
        Weapon w = weapon();
        if (!w.usesAmmo() || reserve[current] <= 0 || clip[current] >= w.clip) return;
        reloading = true;
        reloadTimer = w.reload;
    }

    private void finishReload() {
        Weapon w = weapon();
        int take = Math.min(w.clip - clip[current], reserve[current]);
        clip[current] += take;
        reserve[current] -= take;
        reloading = false;
    }

    /** Anteil 0..1 des Nachladevorgangs (für HUD). */
    public float reloadProgress() {
        Weapon w = weapon();
        return reloading && w.reload > 0 ? 1f - reloadTimer / w.reload : 1f;
    }

    // ---------- Hauptschleife ----------

    @Override
    public void update(GameWorld w, float dt) {
        if (!handlersInstalled) installPickupHandlers(w);
        Player p = w.player;
        Controls c = w.controls;
        cooldown -= dt;
        sinceCrime += dt;
        noAmmoToast -= dt;
        hitMarker = Math.max(0, hitMarker - dt);
        hitMarkerKill = Math.max(0, hitMarkerKill - dt);
        damageFlash = Math.max(0, damageFlash - dt * 1.6f);
        markerSpin += dt;
        if (reloading) {
            reloadTimer -= dt;
            if (reloadTimer <= 0) finishReload();
        }
        updateHealth(p, dt);

        firing = false;
        crosshair = false;
        if (p.dead) {
            p.aiming = false;
            target = null;
        } else if (p.vehicle != null) {
            p.aiming = false;
            updateDriveBy(w, p, c);
        } else {
            if (c.weaponNextPressed) nextWeapon();
            updateOnFoot(w, p, c, dt);
        }
        updateShopZone(w, p, c);
        updateProjectiles(w, dt);
        processExplosions(w);
        effects.update(w, dt);
    }

    private boolean handlersInstalled;

    private void installPickupHandlers(GameWorld w) {
        handlersInstalled = true;
        ch.blockcity.npc.PickupSystem ps = w.system(ch.blockcity.npc.PickupSystem.class);
        if (ps == null) return;
        ps.setHandler("weapon", (gw, pk) -> {
            Weapon wp = Weapon.byKey(pk.data);
            if (wp == null) return true;
            giveWeapon(wp.id, pk.amount > 0 ? pk.amount : wp.ammoPack);
            gw.toast(wp.name, 2f);
            return true;
        });
        ps.setHandler("ammo", (gw, pk) -> {
            Weapon wp = pk.data != null ? Weapon.byKey(pk.data) : null;
            int id = wp != null ? wp.id : current;
            if (!owned[id] || !Weapon.ALL[id].usesAmmo()) return false;
            addAmmo(id, pk.amount > 0 ? pk.amount : Weapon.ALL[id].ammoPack);
            gw.toast("Munition " + Weapon.ALL[id].name, 2f);
            return true;
        });
    }

    private void updateHealth(Player p, float dt) {
        if (p.dead) { lastHealth = p.health; sinceDamage = 0; return; }
        sinceDamage += dt;
        if (p.health < lastHealth - 0.05f) {
            float lost = lastHealth - p.health;
            damageFlash = Math.min(1f, damageFlash + 0.25f + lost / 30f);
            sinceDamage = 0;
        }
        // langsame Erholung bis 50 %
        if (sinceDamage > 10f && p.health < p.maxHealth * 0.5f) {
            p.health = Math.min(p.maxHealth * 0.5f, p.health + 2.5f * dt);
        }
        lastHealth = p.health;
    }

    /** Wird von CombatUtil gemeldet, wenn eine Kugel den Spieler trifft (für Effekte). */
    void onPlayerShot() {
        damageFlash = Math.min(1f, damageFlash + 0.15f);
    }

    /** Wird gemeldet, wenn der Spieler etwas trifft. */
    void onPlayerHit(Actor a, boolean killed) {
        hitMarker = 0.18f;
        if (killed) hitMarkerKill = 0.45f;
    }

    private void updateOnFoot(GameWorld w, Player p, Controls c, float dt) {
        Weapon wpn = weapon();
        boolean wantFire = c.fire;
        // Ziel suchen
        float cy = w.camera.yaw;
        float fx = MathUtils.sin(cy), fz = MathUtils.cos(cy);
        v1.set(p.pos).add(0, 1.4f, 0);
        if (wpn.isMelee()) {
            target = findTarget(w, v1, fx, fz, wpn.range + 0.8f, 0.5f, null, false);
        } else {
            float range = Math.min(wpn.range, wpn.id == Weapon.SNIPER ? 160f : 55f);
            target = findTarget(w, v1, fx, fz, range, wpn.id == Weapon.SNIPER ? 0.95f : 0.87f, null, true);
        }
        lastTarget = target;
        if (wantFire) aimTimer = wpn.isMelee() ? 0.25f : 0.9f;
        else aimTimer -= dt;
        p.aiming = aimTimer > 0;
        p.twoHanded = wpn.id == Weapon.SMG || wpn.id == Weapon.SHOTGUN || wpn.id == Weapon.RIFLE || wpn.id == Weapon.SNIPER || wpn.id == Weapon.ROCKET_LAUNCHER;
        firing = wantFire;
        if (target != null && p.aiming) p.yaw = MathUtils.atan2(target.pos.x - p.pos.x, target.pos.z - p.pos.z);

        // Zielrichtung bestimmen
        computeAim(w, p, wpn);
        crosshair = !wpn.isMelee();

        if (wantFire && cooldown <= 0) {
            if (wpn.isMelee()) melee(w, p, wpn);
            else if (!reloading) fireRanged(w, p, wpn);
        }
        if (!reloading && wpn.usesAmmo() && clip[current] == 0 && reserve[current] > 0) startReload();
    }

    /** Berechnet Ursprung (v2 = Brust), Mündung (muzzle) und Richtung (dir) für den Spieler zu Fuss. */
    private void computeAim(GameWorld w, Player p, Weapon wpn) {
        float yaw = p.aiming ? p.yaw : w.camera.yaw;
        float s = MathUtils.sin(yaw), co = MathUtils.cos(yaw);
        // Handseite des Modells (armR, lokal +X)
        float hx = 0.36f, hz = 0.62f + wpn.length + 0.08f;
        v2.set(p.pos.x + hx * co, p.pos.y + 1.45f, p.pos.z - hx * s);
        muzzle.set(p.pos.x + hx * co + hz * s, p.pos.y + 1.5f, p.pos.z - hx * s + hz * co);
        if (target != null) {
            aimCenter(target, v3);
            dir.set(v3).sub(v2).nor();
            aimPoint.set(v3);
        } else {
            float pitch = MathUtils.clamp((0.32f - w.camera.pitch) * 1.3f, -0.5f, 0.9f);
            float cy = w.camera.yaw;
            float cp = MathUtils.cos(pitch);
            dir.set(MathUtils.sin(cy) * cp, MathUtils.sin(pitch), MathUtils.cos(cy) * cp);
            float range = Math.min(wpn.range, 80f);
            float d = w.city.raycast(v2, dir, range);
            aimPoint.set(v2).mulAdd(dir, Math.max(4f, d));
        }
    }

    /** Mittelpunkt, auf den man bei einem Actor zielt. */
    static Vector3 aimCenter(Actor a, Vector3 out) {
        if (a instanceof Vehicle) return out.set(a.pos).add(0, CombatUtil.vehicleHeight((Vehicle) a) * 0.5f, 0);
        if (a instanceof Character && ((Character) a).knockdownTimer > 0) return out.set(a.pos).add(0, 0.25f, 0);
        return out.set(a.pos).add(0, 1.15f, 0);
    }

    /**
     * Soft-Lock: bestes Ziel im Kegel vor der Kamera. Figuren vor Fahrzeugen, mit Sichtlinie.
     * @param cosCone Kosinus des halben Öffnungswinkels
     */
    private Actor findTarget(GameWorld w, Vector3 eye, float fx, float fz, float range, float cosCone, Actor ignoreVehicle, boolean los) {
        excl0 = excl1 = null;
        for (int attempt = 0; attempt < 3; attempt++) {
            Actor best = null;
            float bestScore = Float.MAX_VALUE;
            float r2 = range * range;
            for (int i = 0, n = w.npcs.size; i < n; i++) {
                Character c = w.npcs.get(i);
                if (c.dead || c.removed || c.vehicle != null || c == excl0 || c == excl1) continue;
                float score = score(eye, c.pos, fx, fz, r2, cosCone);
                if (score == Float.MAX_VALUE) continue;
                if (c == lastTarget) score -= 3f;
                if (score < bestScore) { bestScore = score; best = c; }
            }
            for (int i = 0, n = w.vehicles.size; i < n; i++) {
                Vehicle v = w.vehicles.get(i);
                if (v.dead || v.exploded || v.removed || v == ignoreVehicle || v == excl0 || v == excl1) continue;
                float score = score(eye, v.pos, fx, fz, r2, cosCone);
                if (score == Float.MAX_VALUE) continue;
                score += v.driver != null ? 4f : 9f;
                if (v == lastTarget) score -= 3f;
                if (score < bestScore) { bestScore = score; best = v; }
            }
            if (best == null) return null;
            if (!los) return best;
            aimCenter(best, v3);
            dir.set(v3).sub(eye);
            float dist = dir.len();
            dir.scl(1f / Math.max(0.001f, dist));
            if (w.city.raycast(eye, dir, dist) >= dist - 0.3f) return best;
            if (attempt == 0) excl0 = best; else excl1 = best;
        }
        return null;
    }

    private static float score(Vector3 eye, Vector3 pos, float fx, float fz, float r2, float cosCone) {
        float dx = pos.x - eye.x, dz = pos.z - eye.z;
        float d2 = dx * dx + dz * dz;
        if (d2 > r2 || d2 < 0.04f) return Float.MAX_VALUE;
        float d = (float) Math.sqrt(d2);
        float cos = (dx * fx + dz * fz) / d;
        if (cos < cosCone) return Float.MAX_VALUE;
        return (1f - cos) * 80f + d * 0.12f;
    }

    private void melee(GameWorld w, Player p, Weapon wpn) {
        cooldown = wpn.interval;
        aimTimer = 0.25f;
        p.punchTimer = 0.28f;
        ch.blockcity.audio.AudioSystem.play(w, "punch", 0.8f);
        Actor t = target;
        if (t == null) return;
        if (t.pos.dst2(p.pos) > (wpn.range + 0.8f) * (wpn.range + 0.8f)) return;
        aimCenter(t, v3);
        dir.set(v3).sub(p.pos.x, p.pos.y + 1.3f, p.pos.z).nor();
        if (t instanceof Character) {
            Character ch = (Character) t;
            boolean killed = CombatUtil.applyDamage(w, ch, wpn.damage * MathUtils.random(0.85f, 1.15f), p);
            float push = wpn.id == Weapon.BAT ? 6f : 3.5f;
            ch.vel.x += dir.x * push; ch.vel.z += dir.z * push;
            if (!ch.dead && (wpn.id == Weapon.BAT || MathUtils.randomBoolean(0.25f))) ch.knockdownTimer = Math.max(ch.knockdownTimer, wpn.id == Weapon.BAT ? 1.4f : 0.8f);
            v3.set(ch.pos).add(0, 1.3f, 0);
            effects.blood(v3, dir, killed ? 8 : 3);
            onPlayerHit(ch, killed);
            if (sinceCrime > 1f) { w.reportCrime("assault", p.pos, 1); sinceCrime = 0; }
        } else if (t instanceof Vehicle) {
            CombatUtil.applyDamage(w, t, wpn.id == Weapon.BAT ? 6f : 1f, p);
            effects.sparks(v3, dir);
            onPlayerHit(t, false);
        }
    }

    private void fireRanged(GameWorld w, Player p, Weapon wpn) {
        p.recoilTimer = 0.14f;
        if (clip[current] <= 0) {
            if (reserve[current] > 0) startReload();
            else {
                if (noAmmoToast <= 0) { w.toast("Keine Munition für " + wpn.name, 2f, new Color(1f, 0.5f, 0.4f, 1)); noAmmoToast = 3f; }
                cooldown = 0.4f;
            }
            return;
        }
        clip[current]--;
        cooldown = wpn.interval;
        if (wpn.kind == Weapon.ROCKET) {
            launchRocket(w, p, muzzle, dir, wpn);
            effects.muzzleFlash(muzzle, dir);
            reportShot(w, p.pos, 4);
        } else if (wpn.kind == Weapon.THROWN) {
            throwGrenade(w, p, wpn);
        } else {
            for (int i = 0; i < wpn.pellets; i++) {
                v1.set(dir);
                CombatUtil.scatter(v1, wpn.spread);
                CombatUtil.fireBullet(w, p, v2, muzzle, v1, wpn.range, wpn.damage * MathUtils.random(0.9f, 1.1f), null);
            }
            effects.muzzleFlash(muzzle, dir);
            reportShot(w, p.pos, wpn.crimeSeverity);
        }
        if (clip[current] == 0 && reserve[current] > 0) startReload();
    }

    private void reportShot(GameWorld w, Vector3 where, int severity) {
        if (sinceCrime < 1.0f) return;
        sinceCrime = 0;
        w.reportCrime("shooting", where, severity);
    }

    // ---------- Drive-by ----------

    private void updateDriveBy(GameWorld w, Player p, Controls c) {
        Vehicle veh = p.vehicle;
        target = null;
        if (veh.isAircraft() || !c.fire) return;
        int wid = -1;
        if (owned[Weapon.SMG] && totalAmmo(Weapon.SMG) > 0) wid = Weapon.SMG;
        else if (owned[Weapon.PISTOL] && totalAmmo(Weapon.PISTOL) > 0) wid = Weapon.PISTOL;
        if (wid < 0) {
            if (noAmmoToast <= 0) { w.toast("Keine Pistole/MP mit Munition für Drive-by", 2f, new Color(1f, 0.5f, 0.4f, 1)); noAmmoToast = 4f; }
            return;
        }
        firing = true;
        Weapon wpn = Weapon.ALL[wid];
        float cy = w.camera.yaw;
        float fx = MathUtils.sin(cy), fz = MathUtils.cos(cy);
        v1.set(veh.pos).add(0, 1.3f, 0);
        target = findTarget(w, v1, fx, fz, 45f, 0.82f, veh, true);
        lastTarget = target;
        if (cooldown > 0) return;
        if (clip[wid] <= 0) {
            // im Auto: schnelles Nachladen aus der Reserve
            int take = Math.min(wpn.clip, reserve[wid]);
            clip[wid] += take; reserve[wid] -= take;
            cooldown = wpn.reload * 0.8f;
            return;
        }
        clip[wid]--;
        cooldown = wpn.interval * 1.25f;
        if (target != null) {
            aimCenter(target, v3);
            dir.set(v3).sub(v1).nor();
        } else {
            dir.set(fx, 0.02f, fz).nor();
        }
        float side = veh.width * 0.5f + 0.25f;
        float hx = dir.x, hz = dir.z, hl = (float) Math.sqrt(hx * hx + hz * hz);
        if (hl > 1e-4f) { hx /= hl; hz /= hl; }
        v2.set(veh.pos.x + hx * side, veh.pos.y + 1.3f, veh.pos.z + hz * side);
        muzzle.set(v2).mulAdd(dir, 0.3f);
        v3.set(dir);
        CombatUtil.scatter(v3, wpn.spread * 1.5f);
        CombatUtil.fireBullet(w, p, v2, muzzle, v3, wpn.range, wpn.damage, veh);
        effects.muzzleFlash(muzzle, dir);
        reportShot(w, veh.pos, 2);
    }

    // ---------- Projektile ----------

    private Projectile obtainProjectile() {
        for (Projectile pr : projectiles) if (!pr.active) return pr;
        return projectiles[0];
    }

    private void launchRocket(GameWorld w, Actor owner, Vector3 from, Vector3 direction, Weapon wpn) {
        Projectile pr = obtainProjectile();
        pr.active = true; pr.rocket = true;
        pr.pos.set(from);
        pr.vel.set(direction).nor().scl(48f);
        pr.life = 5f; pr.damage = wpn.damage; pr.radius = wpn.blastRadius;
        pr.owner = owner; pr.ownerVehicle = null; pr.smoke = 0;
        if (pr.inst == null || pr.inst.model != w.models.get(WeaponModels.FX)) {
            pr.inst = new ModelInstance(w.models.get(WeaponModels.FX));
        }
        ((ColorAttribute) pr.inst.materials.get(0).get(ColorAttribute.Diffuse)).color.set(0.3f, 0.35f, 0.2f, 1);
        ((ColorAttribute) pr.inst.materials.get(0).get(ColorAttribute.Emissive)).color.set(0, 0, 0, 1);
    }

    /** Öffentlich für NPCs/Missionen: Rakete von from in Richtung direction. */
    public void fireRocket(Actor owner, Vector3 from, Vector3 direction) {
        launchRocket(world, owner, from, direction, Weapon.ALL[Weapon.ROCKET_LAUNCHER]);
        effects.muzzleFlash(from, direction);
    }

    private void throwGrenade(GameWorld w, Player p, Weapon wpn) {
        Projectile pr = obtainProjectile();
        pr.active = true; pr.rocket = false;
        pr.pos.set(muzzle);
        float g = 20f;
        if (target != null) {
            aimCenter(target, v3);
            float dx = v3.x - muzzle.x, dz = v3.z - muzzle.z, dy = (target.pos.y + 0.2f) - muzzle.y;
            float dist = (float) Math.sqrt(dx * dx + dz * dz);
            float T = MathUtils.clamp(dist / 15f, 0.35f, 1.6f);
            pr.vel.set(dx / T, (dy + 0.5f * g * T * T) / T, dz / T);
            pr.life = T + 0.5f;
        } else {
            float pitch = MathUtils.clamp((0.32f - w.camera.pitch) * 1.3f + 0.35f, -0.2f, 1.1f);
            float cy = w.camera.yaw;
            pr.vel.set(MathUtils.sin(cy) * MathUtils.cos(pitch), MathUtils.sin(pitch), MathUtils.cos(cy) * MathUtils.cos(pitch)).scl(16f);
            pr.life = 2.2f;
        }
        pr.vel.add(p.vel.x * 0.5f, 0, p.vel.z * 0.5f);
        pr.damage = wpn.damage; pr.radius = wpn.blastRadius;
        pr.owner = p; pr.ownerVehicle = null;
        pr.inst = weaponInstances[Weapon.GRENADE];
        pr.spin = 0;
        aimTimer = 0.4f;
    }

    private void updateProjectiles(GameWorld w, float dt) {
        for (Projectile pr : projectiles) {
            if (!pr.active) continue;
            pr.life -= dt;
            if (pr.rocket) {
                float step = pr.vel.len() * dt;
                dir.set(pr.vel).nor();
                CombatUtil.Hit h = CombatUtil.raycast(w, pr.pos, dir, step, pr.owner, pr.ownerVehicle);
                if (h.actor != null || h.solid || pr.life <= 0) {
                    pr.active = false;
                    v1.set(h.point).mulAdd(dir, -0.3f);
                    if (h.actor != null) CombatUtil.applyDamage(w, h.actor, pr.damage * 0.5f, pr.owner);
                    spawnExplosion(w, v1, pr.radius, pr.damage, pr.owner);
                    continue;
                }
                pr.pos.mulAdd(pr.vel, dt);
                pr.smoke -= dt;
                if (pr.smoke <= 0) { effects.smokePuff(pr.pos); pr.smoke = 0.03f; }
            } else {
                pr.vel.y -= 20f * dt;
                float nx = pr.pos.x + pr.vel.x * dt, ny = pr.pos.y + pr.vel.y * dt, nz = pr.pos.z + pr.vel.z * dt;
                // Wände: Achsenweise abprallen
                if (w.city.isSolid(CityMap.cellOf(nx), CityMap.cellOf(pr.pos.z), pr.pos.y)) { pr.vel.x *= -0.4f; nx = pr.pos.x; }
                if (w.city.isSolid(CityMap.cellOf(nx), CityMap.cellOf(nz), pr.pos.y)) { pr.vel.z *= -0.4f; nz = pr.pos.z; }
                float ground = w.groundHeight(nx, nz, pr.pos.y) + 0.06f;
                if (ny < ground) {
                    ny = ground;
                    if (pr.vel.y < -2f) pr.vel.y = -pr.vel.y * 0.35f; else pr.vel.y = 0;
                    pr.vel.x *= 0.6f; pr.vel.z *= 0.6f;
                }
                pr.pos.set(nx, ny, nz);
                pr.spin += dt * 720f;
                if (pr.life <= 0) {
                    pr.active = false;
                    v1.set(pr.pos).add(0, 0.3f, 0);
                    spawnExplosion(w, v1, pr.radius, pr.damage, pr.owner);
                }
            }
        }
    }

    // ---------- Explosionen ----------

    /**
     * Explosion auslösen (öffentlich, auch für Fahrzeug-Modul). Wird im nächsten Update verarbeitet
     * (keine Rekursion bei Kettenreaktionen): Feuerball, Schaden mit Abfall zum Rand, Stoss, Umwerfen.
     * @param source Verursacher (Spieler -> Verbrechen wird gemeldet), darf null sein.
     */
    public static void spawnExplosion(GameWorld w, Vector3 pos, float radius, float damage, Actor source) {
        WeaponSystem ws = get(w);
        if (ws == null) return;
        if (ws.explCount >= MAX_EXPL) return;
        float[] e = ws.explQueue[ws.explCount];
        e[0] = pos.x; e[1] = pos.y; e[2] = pos.z; e[3] = radius; e[4] = damage;
        ws.explSource[ws.explCount] = source;
        ws.explCount++;
        ws.effects.explosion(pos, radius);
    }

    private void processExplosions(GameWorld w) {
        int n = explCount;
        if (n == 0) return;
        // Kopie der Anzahl: neue Explosionen (Kettenreaktion) landen im nächsten Frame
        for (int i = 0; i < n; i++) {
            float[] e = explQueue[i];
            Actor src = explSource[i];
            explSource[i] = null;
            applyExplosion(w, e[0], e[1], e[2], e[3], e[4], src);
        }
        // nachgerückte Einträge nach vorne schieben
        int rest = explCount - n;
        for (int i = 0; i < rest; i++) {
            float[] a = explQueue[i]; float[] b = explQueue[n + i];
            System.arraycopy(b, 0, a, 0, 5);
            explSource[i] = explSource[n + i];
            explSource[n + i] = null;
        }
        explCount = rest;
    }

    private void applyExplosion(GameWorld w, float x, float y, float z, float radius, float damage, Actor src) {
        float r2 = radius * radius;
        if (src == w.player) w.reportCrime("explosion", v1.set(x, y, z), 4);
        for (int i = 0, n = w.npcs.size; i <= n; i++) {
            Character c = i < n ? w.npcs.get(i) : w.player;
            if (c.dead || c.removed || c.vehicle != null) continue;
            float dx = c.pos.x - x, dy = (c.pos.y + 0.9f) - y, dz = c.pos.z - z;
            float d2 = dx * dx + dy * dy + dz * dz;
            if (d2 > r2) continue;
            float d = (float) Math.sqrt(d2);
            float k = 1f - d / radius;
            float dmg = damage * (0.25f + 0.75f * k);
            boolean killed = CombatUtil.applyDamage(w, c, dmg, src);
            float hl = (float) Math.sqrt(dx * dx + dz * dz);
            if (hl < 0.01f) { dx = 1; dz = 0; hl = 1; }
            float push = 6f + 10f * k;
            c.vel.x += dx / hl * push; c.vel.z += dz / hl * push;
            c.vel.y = Math.max(c.vel.y, 3f + 5f * k);
            c.onGround = false;
            if (!c.dead) c.knockdownTimer = Math.max(c.knockdownTimer, 1.5f + k);
            v2.set(c.pos).add(0, 1f, 0);
            v3.set(dx / hl, 0.3f, dz / hl);
            effects.blood(v2, v3, killed ? 6 : 3);
            if (src == w.player && c != w.player) onPlayerHit(c, killed);
        }
        for (int i = 0, n = w.vehicles.size; i < n; i++) {
            Vehicle v = w.vehicles.get(i);
            if (v.removed || v.dead) continue;
            float dx = v.pos.x - x, dy = (v.pos.y + 0.8f) - y, dz = v.pos.z - z;
            float rr = radius + v.length * 0.4f;
            float d2 = dx * dx + dy * dy + dz * dz;
            if (d2 > rr * rr) continue;
            float k = 1f - (float) Math.sqrt(d2) / rr;
            CombatUtil.applyDamage(w, v, damage * (0.3f + 0.9f * k), src);
            // leicht wegschieben
            float hl = (float) Math.sqrt(dx * dx + dz * dz);
            if (hl > 0.01f) { v.pos.x += dx / hl * 0.6f * k; v.pos.z += dz / hl * 0.6f * k; }
            v.speed *= 0.5f;
        }
    }

    // ---------- Shop-Zone ----------

    private void updateShopZone(GameWorld w, Player p, Controls c) {
        shopNearby = null;
        if (p.dead || p.vehicle != null || shopOpen != null) return;
        float r2 = SHOP_RADIUS * SHOP_RADIUS;
        for (int i = 0; i < shops.size; i++) {
            CityMap.PointOfInterest s = shops.get(i);
            float dx = s.pos.x - p.pos.x, dz = s.pos.z - p.pos.z;
            if (dx * dx + dz * dz < r2) { shopNearby = s; break; }
        }
        if (shopNearby != null) {
            p.actionClaimed = true; // E öffnet den Laden statt einzusteigen
            if (c.actionPressed) openShop(shopNearby);
        }
    }

    public void openShop(CityMap.PointOfInterest poi) {
        shopOpen = poi;
        shopJustOpened = true;
        world.paused = true;
        world.player.aiming = false;
    }

    public void closeShop() {
        shopOpen = null;
        world.paused = false;
    }

    /** Kauf einer Waffe (oder Munition, falls schon vorhanden). Gibt true bei Erfolg. */
    public boolean buy(int id) {
        Weapon wpn = Weapon.get(id);
        if (wpn.price <= 0) return false;
        if (!owned[id]) {
            if (!world.spendMoney(wpn.price, wpn.name)) return false;
            giveWeapon(id, wpn.ammoPack);
            select(id);
            return true;
        }
        if (!wpn.usesAmmo()) return false;
        if (!world.spendMoney(wpn.ammoPrice, "Munition " + wpn.name)) return false;
        addAmmo(id, wpn.ammoPack);
        return true;
    }

    public boolean buyArmor() {
        if (world.player.armor >= 99f) { world.toast("Schutzweste ist schon voll", 2f); return false; }
        if (!world.spendMoney(ARMOR_PRICE, "Schutzweste")) return false;
        world.player.armor = 100f;
        return true;
    }

    // ---------- Ereignisse ----------

    @Override
    public void onPlayerRespawn(GameWorld w) {
        Weapon wpn = weapon();
        if (wpn.usesAmmo() && totalAmmo(current) > 0) {
            clip[current] = 0;
            reserve[current] = 0;
            w.toast("Munition der " + wpn.name + " verloren", 3f, new Color(1f, 0.6f, 0.6f, 1));
        }
        reloading = false;
        target = null;
        lastHealth = w.player.health;
        damageFlash = 0;
        current = Weapon.FISTS;
        nextWeapon();
        if (!owned[current]) current = Weapon.FISTS;
    }

    // ---------- 3D ----------

    @Override
    public void render3d(GameWorld w, RenderContext ctx) {
        Player p = w.player;
        // Waffe in der Hand
        if (p.vehicle == null && !p.dead && current != Weapon.FISTS && p.instance != null) {
            ModelInstance wi = weaponInstances[current];
            Node arm = p.instance.getNode("armR");
            if (wi != null && arm != null) {
                wi.transform.set(p.instance.transform).mul(arm.globalTransform)
                        .translate(0, -0.62f, 0.02f).rotate(Vector3.X, 90f);
                ctx.batch.render(wi, ctx.env);
            }
        }
        // Projektile
        for (Projectile pr : projectiles) {
            if (!pr.active || pr.inst == null) continue;
            if (pr.rocket) {
                float yawDeg = MathUtils.atan2(pr.vel.x, pr.vel.z) * MathUtils.radiansToDegrees;
                float pitchDeg = MathUtils.atan2(pr.vel.y, (float) Math.sqrt(pr.vel.x * pr.vel.x + pr.vel.z * pr.vel.z)) * MathUtils.radiansToDegrees;
                pr.inst.transform.setToTranslation(pr.pos).rotate(Vector3.Y, yawDeg).rotate(Vector3.X, -pitchDeg).scale(0.16f, 0.16f, 0.6f);
            } else {
                pr.inst.transform.setToTranslation(pr.pos).rotate(Vector3.X, pr.spin).scale(1.4f, 1.4f, 1.4f);
            }
            ctx.draw(pr.inst, pr.pos, 1f);
        }
        // Waffenladen-Marker: schwebende, drehende Pistole + leuchtender Sockel
        for (int i = 0; i < shops.size; i++) {
            CityMap.PointOfInterest s = shops.get(i);
            ModelInstance gun = shopMarkers[i * 2], ring = shopMarkers[i * 2 + 1];
            float bob = MathUtils.sin(markerSpin * 2f + i) * 0.2f;
            v1.set(s.pos.x, 2.4f + bob, s.pos.z);
            gun.transform.setToTranslation(v1).rotate(Vector3.Y, markerSpin * 90f).scale(4.5f, 4.5f, 4.5f);
            ctx.draw(gun, v1, 2f);
            v1.set(s.pos.x, 0.2f, s.pos.z);
            ring.transform.setToTranslation(v1).rotate(Vector3.Y, -markerSpin * 60f).scale(1.6f, 0.12f, 1.6f);
            ctx.draw(ring, v1, 1.5f);
        }
        effects.render(ctx);
    }
}
