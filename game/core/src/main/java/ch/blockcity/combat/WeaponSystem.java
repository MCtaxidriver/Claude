package ch.blockcity.combat;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Character;
import ch.blockcity.entity.Player;
import ch.blockcity.entity.Schlag;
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
    /** Zielmodus (AIM-Knopf): Schulterkamera + Zoom + Fadenkreuz, Spieler schaut in Kamerarichtung. */
    public boolean aimMode;
    /** Debug (Desktop): BLOCKCITY_AIM=1 schaltet den Zielmodus automatisch ein. */
    private static final boolean DBG_AIM = System.getenv("BLOCKCITY_AIM") != null;

    // ---------- HUD-Rückmeldung ----------
    public float hitMarker, hitMarkerKill, damageFlash;
    private float lastHealth, sinceDamage, aimTimer, sinceCrime = 99f, noAmmoToast;

    // ---------- Shop ----------
    /** Offener Laden (Menü) oder null. */
    public CityMap.PointOfInterest shopOpen;
    /** Wird vom Shop-Menü genutzt, um im Öffnungsframe nicht gleich wieder zu schliessen. */
    public boolean shopJustOpened;
    public static final int ARMOR_PRICE = 500, MEDKIT_PRICE = 150;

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
        if (id == Weapon.GRENADE) reserve[id] = Math.min(reserve[id], 10);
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

    /** Vorherige besessene Waffe (Gegenstueck zu nextWeapon). */
    public void prevWeapon() {
        for (int k = 1; k <= N; k++) {
            int id = ((current - k) % N + N) % N;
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
        ch.blockcity.audio.AudioSystem.nachladen(current);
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

    @Override public boolean auchImAll() { return true; }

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
            aimMode = false;
        } else if (p.vehicle != null) {
            p.aiming = false;
            aimMode = false;
            updateDriveBy(w, p, c);
        } else {
            if (c.weaponNextPressed) nextWeapon();
            if (c.weaponPrevPressed) prevWeapon();
            updateAimMode(c);
            updateOnFoot(w, p, c, dt);
        }
        updateProjectiles(w, dt);
        processExplosions(w);
        effects.update(w, dt);
    }

    /** AIM-Knopf schaltet den Zielmodus um. Mit Fäusten und Schlagwaffen gehe ich dabei in Deckung und fasse einen Gegner ins Auge. */
    private void updateAimMode(Controls c) {
        Weapon wpn = weapon();
        if (shopOpen != null) { aimMode = false; return; }
        if (c.aimPressed) aimMode = !aimMode;
        if (DBG_AIM) aimMode = true;
    }

    /** Zoomfaktor fuers Sichtfeld im Zielmodus (Scharfschuetzengewehr zoomt staerker). */
    private float aimZoom(Weapon wpn) { return wpn.id == Weapon.SNIPER ? 0.19f : wpn.isMelee() ? 0.86f : 0.68f; }

    /** Schaue ich gerade durchs Zielfernrohr? Dann sitzt die Kamera am Auge. */
    public boolean fernrohr() { return aimMode && current == Weapon.SNIPER && !reloading && shopOpen == null; }
    /** Zählt jeden Schuss, damit ein Auftrag merkt, dass ich danebengeschossen habe. */
    public int schuesse;
    /** Nimmt eine geliehene Waffe wieder weg. */
    public void zurueckgeben(int id) { if (id <= 0 || id >= N) return; owned[id] = false; clip[id] = reserve[id] = 0; if (current == id) { current = Weapon.FISTS; aimMode = reloading = false; } }

    /** Am Schiessstand ist die Pistole geliehen. Hier steht meine eigene Munition für den Spielstand, -1 ohne eigene Pistole, -2 ausserhalb. */
    public int eigenePistole = -2;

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
    public void onPlayerShot() {
        damageFlash = Math.min(1f, damageFlash + 0.15f);
    }

    /** Wird gemeldet, wenn der Spieler etwas trifft. */
    void onPlayerHit(Actor a, boolean killed) {
        hitMarker = 0.18f;
        a.balkenZeit = killed ? 0f : 4f;
        if (killed) hitMarkerKill = 0.45f;
    }

    /** Fadenkreuz-Position auf dem Bildschirm (Anteil der Breite/Höhe, y nach oben). */
    public static final float CROSS_X = 0.5f, CROSS_Y = 0.56f;
    private final Vector3 rayO = new Vector3(), rayD = new Vector3();
    /** Letzte Kamera-Strahl-Richtung durch das Fadenkreuz (für andere Module). */
    public Vector3 aimDirection() { return rayD; }
    /** Nur Debug-Szenarien: Feuer halten, unabhaengig von der Systemreihenfolge. */
    public boolean dbgFire;

    /** Kamerastrahl durch das Fadenkreuz: rayO/rayD. */
    private void camRay(GameWorld w) {
        com.badlogic.gdx.graphics.PerspectiveCamera cam = w.camera.cam;
        rayO.set(cam.position);
        v3.set(CROSS_X * com.badlogic.gdx.Gdx.graphics.getWidth(), (1f - CROSS_Y) * com.badlogic.gdx.Gdx.graphics.getHeight(), 1f);
        cam.unproject(v3);
        rayD.set(v3).sub(rayO).nor();
    }

    /**
     * Fadenkreuz-Zielen: Strahl der Kamera durch das Fadenkreuz gegen Gebäude/Figuren/Fahrzeuge.
     * Setzt aimPoint, target (nur Markierung, kein Auto-Aim) und dir (von from zum Zielpunkt).
     */
    private void crosshairAim(GameWorld w, Actor shooter, Actor ignoreB, Vector3 from, float range) {
        camRay(w);
        // Der Strahl beginnt auf Höhe der Figur. Wer zwischen Kamera und Figur steht, ist kein Ziel
        float vor = Math.max(0f, (shooter.pos.x - rayO.x) * rayD.x + (shooter.pos.y + 1.45f - rayO.y) * rayD.y + (shooter.pos.z - rayO.z) * rayD.z);
        if (ignoreB == null) rayO.mulAdd(rayD, vor);
        CombatUtil.Hit h = CombatUtil.raycast(w, rayO, rayD, range, shooter, ignoreB);
        float d = Math.min(h.dist, range);
        aimPoint.set(rayO).mulAdd(rayD, d);
        target = h.actor != null && !h.actor.dead ? h.actor : null;
        v3.set(aimPoint).sub(from);
        if (target instanceof Character && v3.dot(rayD) < 0.6f) { // Nase an Nase: auf die Brust
            aimCenter(target, aimPoint);
            v3.set(aimPoint).sub(from);
        } else if (target == null && v3.dot(rayD) < 0.8f) { // Wand dicht an der Figur: geradeaus schiessen
            aimPoint.set(from).mulAdd(rayD, Math.max(6f, range * 0.5f));
            v3.set(rayD);
        }
        dir.set(v3).nor();
    }

    private void updateOnFoot(GameWorld w, Player p, Controls c, float dt) {
        Weapon wpn = weapon();
        boolean wantFire = c.fire || dbgFire;
        if (c.reloadPressed) manualReload(w);
        float cy = w.camera.yaw;
        float fx = MathUtils.sin(cy), fz = MathUtils.cos(cy);
        v1.set(p.pos).add(0, 1.4f, 0);
        boolean gun = !wpn.isMelee();
        if (!gun) {
            // Nahkampf: trifft, was vor dem Spieler (in Blickrichtung) ist
            // Beim Zielen zählt genauer, was im Fadenkreuz steht, und ich komme mit einem Satz etwas weiter
            target = aimMode ? findTarget(w, v1, fx, fz, wpn.range + 0.8f + SATZ, 0.86f, null, true) : findTarget(w, v1, fx, fz, wpn.range + 0.8f, 0.5f, null, false);
            satz(w, p, dt);
            if (trefferIn >= 0 && (trefferIn -= dt) < 0) treffen(w, p, wpn);
        }
        lastTarget = target;
        if (wantFire) aimTimer = wpn.isMelee() ? 0.25f : 0.9f;
        else aimTimer -= dt;
        p.aiming = aimMode || aimTimer > 0;
        p.nahkampf = gun ? 0 : wpn.id == Weapon.FISTS ? 1 : 2;
        if (aimMode) w.camera.requestAim(aimZoom(wpn));
        p.twoHanded = wpn.id == Weapon.SMG || wpn.id == Weapon.SHOTGUN || wpn.id == Weapon.RIFLE || wpn.id == Weapon.SNIPER || wpn.id == Weapon.ROCKET_LAUNCHER || wpn.id == Weapon.MINIGUN;
        p.traegt = wpn.id == Weapon.FISTS || wpn.id == Weapon.GRENADE ? 0 : wpn.isMelee() ? 3 : p.twoHanded ? 2 : 1;
        firing = wantFire;
        if (!gun && target != null && p.aiming) p.yaw = MathUtils.atan2(target.pos.x - p.pos.x, target.pos.z - p.pos.z);

        // Zielrichtung bestimmen
        computeAim(w, p, wpn);
        crosshair = aimMode || gun && w.camera.firstPerson(w); // Ego-Perspektive: Fadenkreuz immer

        if (wantFire && cooldown <= 0) {
            if (wpn.id == Weapon.FISTS && aimMode && target == null && ch.blockcity.world.Winter.an() && w.city.fremd == null && !ch.blockcity.innen.InnenSystem.kameraDrin) schneeball(w, p);
            else if (wpn.isMelee()) melee(w, p, wpn);
            else if (!reloading) fireRanged(w, p, wpn);
        }
        if (!reloading && wpn.usesAmmo() && clip[current] == 0 && reserve[current] > 0) startReload();
    }

    /** NACHLADEN-Knopf. */
    private void manualReload(GameWorld w) {
        Weapon wpn = weapon();
        if (!wpn.usesAmmo() || reloading) return;
        if (clip[current] >= wpn.clip) { w.toast("Magazin ist voll", 1.2f); return; }
        if (reserve[current] <= 0) { w.toast("Keine Reservemunition", 1.5f, new Color(1f, 0.5f, 0.4f, 1)); return; }
        startReload();
    }

    /** Berechnet Ursprung (v2 = Brust), Mündung (muzzle) und Richtung (dir) für den Spieler zu Fuss. */
    private void computeAim(GameWorld w, Player p, Weapon wpn) {
        float yaw = p.aiming ? p.yaw : w.camera.yaw;
        float s = MathUtils.sin(yaw), co = MathUtils.cos(yaw);
        // Handseite des Modells (armR, lokal +X)
        float hx = 0.36f, hz = 0.62f + wpn.length + 0.08f;
        v2.set(p.pos.x + hx * co, p.pos.y + 1.45f, p.pos.z - hx * s);
        muzzle.set(p.pos.x + hx * co + hz * s, p.pos.y + 1.5f, p.pos.z - hx * s + hz * co);
        if (wpn.isMelee()) {
            if (target != null) { aimCenter(target, v3); dir.set(v3).sub(v2).nor(); aimPoint.set(v3); }
            else { dir.set(MathUtils.sin(w.camera.yaw), 0, MathUtils.cos(w.camera.yaw)); aimPoint.set(v2).mulAdd(dir, 2f); }
            return;
        }
        float range = Math.min(wpn.range, wpn.id == Weapon.SNIPER ? 220f : 100f);
        // Die Kugel startet an der Mündung, sonst schneidet sie Ecken. Steht dort schon jemand oder eine Wand,
        // liegt die Mündung dahinter. Dann schiesse ich aus der Schulter, sonst ginge der Schuss durch ihn hindurch
        v3.set(muzzle).sub(v2);
        float lauf = v3.len();
        dir.set(v3).scl(1f / lauf);
        boolean eng = CombatUtil.raycast(w, v2, dir, lauf + 0.1f, p, null).dist < lauf + 0.09f;
        if (!eng) { // Auch neben dem Lauf, wenn der Gegner in der Bildmitte steht
            v3.set(p.pos.x, p.pos.y + 1.45f, p.pos.z);
            dir.set(MathUtils.sin(w.camera.yaw), 0, MathUtils.cos(w.camera.yaw));
            eng = CombatUtil.raycast(w, v3, dir, lauf + 0.1f, p, null).actor != null;
        }
        if (eng) {
            v2.set(p.pos.x, p.pos.y + 1.45f, p.pos.z);
            crosshairAim(w, p, null, v2, range);
            return;
        }
        crosshairAim(w, p, null, muzzle, range);
        v2.set(muzzle).mulAdd(dir, -0.3f);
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
                if (c.kind || c.dead || c.removed || c.vehicle != null || c == excl0 || c == excl1) continue;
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

    /** So weit springe ich beim Zielen auf den Gegner zu, in Metern. */
    private static final float SATZ = 1.7f;
    private float satzZeit, serieZeit;
    private int serie, kombo;
    private float trefferIn = -1f;
    private Schlag schlag;
    private boolean konter;
    /** Treffer in Folge, für die Anzeige beim Fadenkreuz. */
    public int kombo() { return serieZeit > 0 ? serie : 0; }
    /** Drei Abfolgen für die Fäuste, eine für Schlagwaffen. Der letzte Schlag wirft den Gegner um. */
    static final Schlag[][] KOMBOS = {{Schlag.LINKS, Schlag.RECHTS, Schlag.HAKEN, Schlag.AUFWAERTS}, {Schlag.LINKS, Schlag.RECHTS, Schlag.TRITT, Schlag.DREHKICK}, {Schlag.RECHTS, Schlag.HAKEN, Schlag.KNIE, Schlag.AUFWAERTS}};
    static final Schlag[] HIEBE = {Schlag.HIEB, Schlag.RUECKHAND, Schlag.UEBERKOPF};
    private int folge;
    private Actor satzZiel;

    private void satz(GameWorld w, Player p, float dt) {
        serieZeit -= dt; p.konterZeit -= dt;
        if (satzZeit <= 0) return;
        satzZeit -= dt;
        float dx = satzZiel.pos.x - p.pos.x, dz = satzZiel.pos.z - p.pos.z, d = (float) Math.sqrt(dx * dx + dz * dz), nah = satzZiel instanceof Vehicle ? 2.2f : 1.15f;
        if (d <= nah || satzZiel.removed) { satzZeit = 0; return; }
        float s = Math.min(d - nah, 13f * dt);
        p.pos.x += dx / d * s; p.pos.z += dz / d * s;
        w.city.resolveCircle(p.pos, p.radius, null);
    }

    /** Welcher Schlag jetzt passt. Aus dem Rennen und aus der Luft springe ich hinein, auf Liegende trete ich, nach einer Deckung kontere ich. */
    private Schlag naechster(Player p, Weapon wpn, Actor t) {
        if (serieZeit <= 0) { serie = 0; folge = 0; }
        boolean mensch = t instanceof Character;
        if (wpn.id != Weapon.FISTS) return HIEBE[folge++ % HIEBE.length];
        if (mensch && ((Character) t).knockdownTimer > 0.25f) return Schlag.STAMPFER;
        if (konter && mensch) { folge = 0; return Schlag.AUFWAERTS; }
        float v2 = p.vel.x * p.vel.x + p.vel.z * p.vel.z;
        if (!p.onGround || folge == 0 && v2 > 4.6f * 4.6f) return Schlag.SPRUNGTRITT;
        if (folge == 0) kombo = (kombo + 1) % KOMBOS.length;
        Schlag s = KOMBOS[kombo][folge];
        folge = (folge + 1) % KOMBOS[kombo].length;
        return s;
    }

    /** Im Winter werfe ich mit leeren Händen beim Zielen Schneebälle. */
    private void schneeball(GameWorld w, Player p) {
        cooldown = .5f; aimTimer = .4f;
        p.punchTimer = .28f;
        crosshairAim(w, p, null, muzzle, 60);
        w.system(ch.blockcity.world.Winter.class).werfen(p, muzzle, aimPoint);
    }

    private void melee(GameWorld w, Player p, Weapon wpn) {
        Actor t = target;
        float weit = wpn.range + 0.8f + (aimMode ? SATZ : 0);
        if (t != null && t.pos.dst2(p.pos) > weit * weit) t = null;
        konter = p.konterZeit > 0; p.konterZeit = 0;
        schlag = naechster(p, wpn, t);
        cooldown = Math.max(wpn.interval * 0.8f, schlag.dauer * 0.92f);
        aimTimer = Math.max(0.25f, schlag.dauer);
        p.schlagen(schlag);
        ch.blockcity.audio.AudioSystem.play(w, wpn.id == Weapon.BAT || schlag == Schlag.DREHKICK || schlag == Schlag.SPRUNGTRITT ? "schwung_schwer" : "schwung", 0.8f);
        serieZeit = Math.max(serieZeit, schlag.dauer + 0.7f);
        satzZiel = t;
        if (t == null) { trefferIn = -1; if (schlag == Schlag.SPRUNGTRITT) { p.vel.x += p.forwardX() * 2f; p.vel.z += p.forwardZ() * 2f; } return; }
        if (aimMode || schlag == Schlag.SPRUNGTRITT) satzZeit = 0.16f;
        trefferIn = schlag.dauer * Schlag.TREFFPUNKT;
    }

    /** Der Schlag kommt an, falls der Gegner noch da steht. */
    private void treffen(GameWorld w, Player p, Weapon wpn) {
        Actor t = satzZiel;
        float weit = wpn.range + 1.2f;
        if (t == null || t.removed || t.dead || p.dead || t.pos.dst2(p.pos) > weit * weit) return;
        serie++; serieZeit = 1.2f;
        aimCenter(t, v3);
        ch.blockcity.audio.AudioSystem.playAt(wpn.id == Weapon.KATANA ? "klinge" : wpn.id == Weapon.BAT ? "knueppel" : "faust", v3, schlag.boden > 0 ? 1.4f : 1.1f);
        dir.set(v3).sub(p.pos.x, p.pos.y + 1.3f, p.pos.z).nor();
        if (t instanceof Character ch) {
            boolean killed = CombatUtil.applyDamage(w, ch, wpn.damage * schlag.kraft * (konter ? 1.4f : 1f) * MathUtils.random(0.88f, 1.12f), p);
            float hl = (float) Math.sqrt(dir.x * dir.x + dir.z * dir.z) + 1e-4f;
            ch.vel.x += dir.x / hl * schlag.stoss; ch.vel.z += dir.z / hl * schlag.stoss;
            if (!ch.dead && (schlag.boden > 0 || wpn.id == Weapon.BAT || wpn.id == Weapon.KATANA)) ch.knockdownTimer = Math.max(ch.knockdownTimer, schlag.boden > 0 ? schlag.boden : 0.9f);
            if (schlag.boden > 0) w.camera.shake(schlag == Schlag.STAMPFER ? 0.08f : 0.16f);
            v3.set(ch.pos).add(0, ch.knockdownTimer > 0 ? 0.4f : 1.3f, 0);
            effects.blood(v3, dir, killed ? 8 : schlag.boden > 0 ? 5 : 2);
            onPlayerHit(ch, killed);
            if (konter) w.toast("Konter!", 0.9f, new Color(1f, 0.85f, 0.3f, 1));
            if (sinceCrime > 1f) { w.reportCrime("assault", p.pos, 1); sinceCrime = 0; }
        } else if (t instanceof Vehicle) {
            CombatUtil.applyDamage(w, t, wpn.id == Weapon.BAT || wpn.id == Weapon.KATANA ? 6f : 1f, p);
            effects.sparks(v3, dir);
            ch.blockcity.audio.AudioSystem.playAt("treffer_blech", v3, 1f);
            onPlayerHit(t, false);
        }
    }

    private void fireRanged(GameWorld w, Player p, Weapon wpn) {
        p.recoilTimer = 0.14f;
        if (clip[current] <= 0) {
            if (reserve[current] > 0) startReload();
            else {
                if (noAmmoToast <= 0) { w.toast("Keine Munition für " + wpn.name, 2f, new Color(1f, 0.5f, 0.4f, 1)); noAmmoToast = 3f; }
                ch.blockcity.audio.AudioSystem.play(w, "empty", 0.6f);
                cooldown = 0.4f;
            }
            return;
        }
        if (!ch.blockcity.activities.Cheats.ammo) clip[current]--;
        schuesse++; cooldown = wpn.interval;
        if (wpn.kind == Weapon.ROCKET) {
            launchRocket(w, p, muzzle, dir, wpn);
            effects.muzzleFlash(muzzle, dir, wpn.id);
            reportShot(w, p.pos, 4);
        } else if (wpn.kind == Weapon.THROWN) {
            throwGrenade(w, p, wpn);
        } else {
            for (int i = 0; i < wpn.pellets; i++) {
                v1.set(dir);
                CombatUtil.scatter(v1, wpn.spread);
                CombatUtil.fireBullet(w, p, v2, muzzle, v1, wpn.range, wpn.damage * MathUtils.random(0.9f, 1.1f), null);
            }
            effects.muzzleFlash(muzzle, dir, wpn.id);
            reportShot(w, p.pos, wpn.crimeSeverity);
        }
        if (clip[current] == 0 && reserve[current] > 0) startReload();
    }

    private void reportShot(GameWorld w, Vector3 where, int severity) {
        if (sinceCrime < 1.0f) return;
        sinceCrime = 0;
        // Schiessen allein ruft keine Polizei (nur Passanten erschrecken). Fahndung gibt es erst bei Treffern auf Menschen.
        w.reportCrime("shooting", where, 0);
    }

    // ---------- Drive-by ----------

    /** Am Steuer eines Panzers: Der Turm folgt der Kamera, FEUER schiesst die Kanone ab. */
    private void panzer(GameWorld w, Player p, ch.blockcity.entity.Car pz, Controls c) {
        pz.turmNach(w.camera.yaw, Math.min(0.05f, com.badlogic.gdx.Gdx.graphics.getDeltaTime()));
        crosshair = true;
        if (!c.fire || cooldown > 0) return;
        cooldown = 1.5f;
        pz.muendung(muzzle);
        crosshairAim(w, p, pz, muzzle, 160f);
        kanone(pz, p, muzzle, dir, 170f, 6.5f);
        reportShot(w, pz.pos, 3);
    }

    /** Eine Panzergranate. Schütze ist, wer am Steuer sitzt, sein Panzer steht der Granate nicht im Weg. */
    public void kanone(ch.blockcity.entity.Car pz, Actor schuetze, Vector3 von, Vector3 richtung, float schaden, float radius) {
        Weapon wpn = Weapon.ALL[Weapon.ROCKET_LAUNCHER];
        v3.set(richtung);
        Projectile pr = launchRocket(world, schuetze, von, v3, wpn);
        pr.vel.scl(1.5f); pr.damage = schaden; pr.radius = radius; pr.ownerVehicle = pz; pr.life = 3f;
        effects.muzzleFlash(von, v3, Weapon.ROCKET_LAUNCHER);
        effects.smokePuff(von);
        world.camera.shakeAt(von, 0.4f, 40f);
    }

    private void updateDriveBy(GameWorld w, Player p, Controls c) {
        Vehicle veh = p.vehicle;
        target = null;
        if (veh instanceof ch.blockcity.entity.Car pz && pz.panzer()) { panzer(w, p, pz, c); return; }
        if (!(veh instanceof ch.blockcity.netz.Geist)) return; // nur als Beifahrer eines Freundes
        if (c.weaponNextPressed) nextWeapon();
        if (c.weaponPrevPressed) prevWeapon();
        if (c.reloadPressed) manualReload(w);
        int wid = -1;
        Weapon cw = weapon();
        if (!cw.isMelee() && cw.kind != Weapon.ROCKET && cw.kind != Weapon.THROWN && totalAmmo(current) > 0) wid = current;
        else if (owned[Weapon.SMG] && totalAmmo(Weapon.SMG) > 0) wid = Weapon.SMG;
        else if (owned[Weapon.PISTOL] && totalAmmo(Weapon.PISTOL) > 0) wid = Weapon.PISTOL;
        crosshair = wid >= 0;
        if (!c.fire) return;
        if (wid < 0) {
            if (noAmmoToast <= 0) { w.toast("Du hast keine Waffe mit Munition", 2f, new Color(1f, 0.5f, 0.4f, 1)); noAmmoToast = 4f; ch.blockcity.audio.AudioSystem.play(w, "empty", 0.6f); }
            return;
        }
        firing = true;
        Weapon wpn = Weapon.ALL[wid];
        if (cooldown > 0) return;
        if (clip[wid] <= 0) {
            // im Auto: schnelles Nachladen aus der Reserve
            int take = Math.min(wpn.clip, reserve[wid]);
            clip[wid] += take; reserve[wid] -= take;
            cooldown = wpn.reload * 0.8f;
            return;
        }
        if (!ch.blockcity.activities.Cheats.ammo) clip[wid]--;
        cooldown = wpn.interval * 1.25f;
        camRay(w);
        float hl = (float) Math.sqrt(rayD.x * rayD.x + rayD.z * rayD.z);
        float hx = hl > 1e-4f ? rayD.x / hl : 0, hz = hl > 1e-4f ? rayD.z / hl : 1;
        float side = veh.width * 0.5f + 0.25f;
        muzzle.set(veh.pos.x + hx * side, veh.pos.y + 1.3f, veh.pos.z + hz * side);
        crosshairAim(w, p, veh, muzzle, Math.min(wpn.range, 90f));
        v2.set(muzzle);
        muzzle.mulAdd(dir, 0.3f);
        v3.set(dir);
        CombatUtil.scatter(v3, wpn.spread * 1.5f);
        CombatUtil.fireBullet(w, p, v2, muzzle, v3, wpn.range, wpn.damage, veh);
        effects.muzzleFlash(muzzle, dir, wpn.id);
        reportShot(w, veh.pos, 2);
    }

    // ---------- Projektile ----------

    private Projectile obtainProjectile() {
        for (Projectile pr : projectiles) if (!pr.active) return pr;
        return projectiles[0];
    }

    private Projectile launchRocket(GameWorld w, Actor owner, Vector3 from, Vector3 direction, Weapon wpn) {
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
        return pr;
    }

    /** Öffentlich für NPCs/Missionen: Rakete von from in Richtung direction. */
    public void fireRocket(Actor owner, Vector3 from, Vector3 direction) {
        launchRocket(world, owner, from, direction, Weapon.ALL[Weapon.ROCKET_LAUNCHER]);
        effects.muzzleFlash(from, direction, Weapon.ROCKET_LAUNCHER);
    }

    private void throwGrenade(GameWorld w, Player p, Weapon wpn) {
        Projectile pr = obtainProjectile();
        pr.active = true; pr.rocket = false;
        pr.pos.set(muzzle);
        float g = 20f;
        {
            float dx = aimPoint.x - muzzle.x, dz = aimPoint.z - muzzle.z, dy = aimPoint.y - muzzle.y;
            float dist = (float) Math.sqrt(dx * dx + dz * dz);
            if (dist > 40f) { dx *= 40f / dist; dz *= 40f / dist; dy *= 40f / dist; dist = 40f; }
            float T = MathUtils.clamp(dist / 15f, 0.35f, 1.6f);
            pr.vel.set(dx / T, (dy + 0.5f * g * T * T) / T, dz / T);
            pr.life = T + 0.5f;
        }
        pr.vel.add(p.vel.x * 0.5f, 0, p.vel.z * 0.5f);
        pr.damage = wpn.damage; pr.radius = wpn.blastRadius;
        pr.owner = p; pr.ownerVehicle = null;
        pr.inst = weaponInstances[Weapon.GRENADE];
        pr.spin = 0;
        ch.blockcity.audio.AudioSystem.play(w, "schwung", 0.8f);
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
                    if (pr.vel.y < -2f) { pr.vel.y = -pr.vel.y * 0.35f; ch.blockcity.audio.AudioSystem.playAt("granate", pr.pos, 1f); } else pr.vel.y = 0;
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
        if (source == w.player) ch.blockcity.netz.Netz.explosion(pos, radius);
    }

    /** Schuss eines Mitspielers: nur Bild und Ton, den Schaden meldet sein Gerät selber. */
    public void fremderSchuss(Vector3 von, Vector3 bis, int waffe) {
        v3.set(bis).sub(von).nor();
        effects.muzzleFlash(von, v3, Math.max(0, Math.min(Weapon.ALL.length - 1, waffe)));
        effects.tracer(von, bis, 1f, 0.85f, 0.45f, 0.035f, 0.07f);
        effects.impact(bis, v3);
    }
    public void rauch(Vector3 wo) { effects.smokePuff(wo); }
    public void fremdeExplosion(Vector3 wo, float radius) { effects.explosion(wo, radius); }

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
            if (c.kind || c.dead || c.removed || c.vehicle != null) continue;
            if (c == w.player && ch.blockcity.world.Falke.an) { if (src != c && c.pos.dst2(x, y, z) < r2) CombatUtil.applyDamage(w, c, damage * .5f, src); continue; } // der Anzug steht fest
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
    public boolean buy(int id) { return buy(id, false); }

    /** Kauf im Laden (inShop: 20 % Rabatt) oder per App (voller Preis). Besitzt man die Waffe schon, gibt es Munition. */
    public boolean buy(int id, boolean inShop) {
        Weapon wpn = Weapon.get(id);
        if (wpn.price <= 0) return false;
        int price = inShop ? WeaponShops.shopPrice(wpn.price) : wpn.price, ammo = inShop ? WeaponShops.shopPrice(wpn.ammoPrice) : wpn.ammoPrice;
        if (!owned[id]) {
            if (!world.spendMoney(price, wpn.name)) return false;
            giveWeapon(id, wpn.ammoPack);
            select(id);
            return true;
        }
        if (!wpn.usesAmmo()) return false;
        if (!world.spendMoney(ammo, "Munition " + wpn.name)) return false;
        addAmmo(id, wpn.ammoPack);
        return true;
    }

    public boolean buyMedkit() {
        if (world.player.health >= world.player.maxHealth - 0.5f) { world.toast("Du bist schon gesund", 2f); return false; }
        if (!world.spendMoney(MEDKIT_PRICE, "Erste Hilfe")) return false;
        world.player.health = world.player.maxHealth;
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
    public void onActorKilled(GameWorld w, Actor victim, Actor killer) {
        boolean armedNpc = victim instanceof ch.blockcity.police.Officer || victim instanceof ch.blockcity.netz.FremdMensch f && f.waffe > 0
                || victim instanceof ch.blockcity.activities.Gangster && ((ch.blockcity.activities.Gangster) victim).armed
                || victim instanceof ch.blockcity.innen.Insasse q && q.istWache();
        if (!armedNpc || killer != w.player) return;
        boolean smg = victim instanceof ch.blockcity.police.Officer ? ((ch.blockcity.police.Officer) victim).variant % 4 == 0
                : (System.identityHashCode(victim) >> 4) % 3 == 0;
        ch.blockcity.npc.PickupSystem ps = w.system(ch.blockcity.npc.PickupSystem.class);
        if (ps != null) ps.spawn(w, "ammo", victim.pos.x, victim.pos.z, smg ? 30 : 12, smg ? "smg" : "pistol", 60f);
    }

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

    /** Darstellungsgroesse der Waffe in der Hand (Klötzchen-Proportionen, gut sichtbar von hinten). */
    private static final float GUN_SCALE = 1.9f;

    /** Waffe, die eine Figur sichtbar in der Hand hält, 0 = keine. */
    public static int waffeVon(Character c) {
        if (c instanceof ch.blockcity.police.Officer o) return o.soldat ? Weapon.RIFLE : o.variant % 4 == 0 ? Weapon.SMG : Weapon.PISTOL;
        if (c instanceof ch.blockcity.activities.Gangster g) return !g.armed ? 0 : (System.identityHashCode(c) >> 4) % 3 == 0 ? Weapon.SMG : Weapon.PISTOL;
        if (c instanceof ch.blockcity.innen.Insasse q) return q.kaempft() ? Weapon.PISTOL : 0;
        if (c instanceof ch.blockcity.story.Figur f) return f.bewaffnet() ? Weapon.PISTOL : 0;
        if (c instanceof ch.blockcity.netz.Mitspieler m) return m.waffe;
        return c instanceof ch.blockcity.netz.FremdMensch f ? f.waffe : 0;
    }

    @Override
    public void render3d(GameWorld w, RenderContext ctx) {
        Player p = w.player;
        boolean fp = w.camera.firstPerson(w) && p.vehicle == null;
        // Ego-Perspektive: Waffe rechts unten vor der Kamera
        if (fp && current != Weapon.FISTS) {
            ModelInstance wi = weaponInstances[current];
            if (wi != null) {
                com.badlogic.gdx.graphics.PerspectiveCamera cam = w.camera.cam;
                float yawDeg = w.camera.yaw * MathUtils.radiansToDegrees, pitchDeg = w.camera.pitch * MathUtils.radiansToDegrees;
                float kick = cooldown > 0f && firing ? 0.03f : 0f; // kleiner Rückstoss beim Schiessen
                float rx = -MathUtils.cos(w.camera.yaw), rz = MathUtils.sin(w.camera.yaw); // rechts von der Blickrichtung
                v3.set(cam.position).mulAdd(cam.direction, 0.42f - kick).add(rx * 0.24f, 0f, rz * 0.24f).mulAdd(cam.up, -0.22f);
                wi.transform.setToTranslation(v3).rotate(Vector3.Y, yawDeg).rotate(Vector3.X, pitchDeg).rotate(Vector3.Y, 180f).scale(GUN_SCALE * 0.45f, GUN_SCALE * 0.45f, GUN_SCALE * 0.45f);
                ctx.batch.render(wi, ctx.env);
            }
        }
        // Waffe in der Hand
        if (!fp && p.vehicle == null && !p.dead && current != Weapon.FISTS && p.instance != null) {
            ModelInstance wi = weaponInstances[current];
            Node arm = p.instance.getNode("ellR");
            if (wi != null && arm != null) {
                wi.transform.set(p.instance.transform).mul(arm.globalTransform)
                        .translate(0, -0.3f, 0.02f).rotate(Vector3.X, 90f).scale(GUN_SCALE, GUN_SCALE, GUN_SCALE);
                ctx.batch.render(wi, ctx.env);
            }
        }
        // Besitzende Langwaffen (nicht in der Hand) hängen schräg auf dem Rücken
        if (!fp && !p.dead && p.instance != null && p.vehicle == null) {
            Node torso = p.instance.getNode("torso");
            if (torso != null) {
                int slot = 0;
                for (int id = Weapon.SHOTGUN; id <= Weapon.ROCKET_LAUNCHER && slot < 2; id++) {
                    if (!owned[id] || id == current) continue;
                    ModelInstance wi = weaponInstances[id];
                    if (wi == null) continue;
                    float sgn = slot == 0 ? 1f : -1f;
                    wi.transform.set(p.instance.transform).mul(torso.globalTransform)
                            .translate(0.06f * sgn, 0.3f, -0.26f - 0.07f * slot).rotate(Vector3.Z, 28f * sgn).rotate(Vector3.X, -90f).translate(0, 0, -0.1f).scale(1.6f, 1.6f, 1.6f);
                    ctx.batch.render(wi, ctx.env);
                    slot++;
                }
            }
        }
        // Waffen in den Händen von Polizisten und bewaffneten Gangstern
        for (int i = 0, n = w.npcs.size; i < n; i++) {
            Character c = w.npcs.get(i);
            int wid = waffeVon(c);
            if (wid <= 0 || wid >= weaponInstances.length) { c.traegt = 0; continue; }
            if (c.dead || c.removed || c.vehicle != null || c.instance == null || c.knockdownTimer > 0 || ch.blockcity.render.WorldRenderer.vorDerLinse(w, c, ctx.cam.position)) continue;
            float dx = c.pos.x - p.pos.x, dz = c.pos.z - p.pos.z;
            if (dx * dx + dz * dz > 3600f) continue;
            if (!(c instanceof ch.blockcity.netz.Mitspieler) && !(c instanceof ch.blockcity.netz.Fremd)) c.twoHanded = wid == Weapon.SMG || wid == Weapon.RIFLE;
            c.traegt = wid == Weapon.BAT || wid == Weapon.KATANA ? 3 : wid == Weapon.SHOTGUN || wid == Weapon.SNIPER || wid == Weapon.ROCKET_LAUNCHER || wid == Weapon.MINIGUN || c.twoHanded ? 2 : 1;
            ModelInstance wi = weaponInstances[wid];
            Node arm = c.instance.getNode("ellR");
            if (wi == null || arm == null) continue;
            wi.transform.set(c.instance.transform).mul(arm.globalTransform).translate(0, -0.3f, 0.02f).rotate(Vector3.X, 90f).scale(GUN_SCALE, GUN_SCALE, GUN_SCALE);
            ctx.batch.render(wi, ctx.env);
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
        effects.render(ctx);
    }
}
