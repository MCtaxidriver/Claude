package ch.blockcity.npc;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Character;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.systems.GameListener;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.innen.Tuer;
import ch.blockcity.weather.WeatherSystem;
import ch.blockcity.netz.Netz;
import ch.blockcity.render.RenderContext;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.IntArray;

/**
 * Spawnt/despawnt Fussgänger rund um den Spieler (Trottoir/Platz/Park, im Zentrum dichter), aktualisiert sie
 * (ferne seltener), lässt sie auf Verbrechen, Schüsse, Hupen und Fahrzeuge reagieren.
 * API: {@link #alarm}, {@link #peds}, {@link #spawnAt}.
 */
public class PedestrianSystem implements GameSystem, GameListener {
    static final float SPAWN_MIN = 40f, SPAWN_MAX = 118f, DESPAWN = 135f;

    /** Alle von diesem System verwalteten Fussgänger. */
    public final Array<Pedestrian> peds = new Array<>();
    private float spawnTimer, densityTimer, hornCooldown, takt;
    private int targetCount;
    private int fails;
    private boolean regen;
    private final Handsachen sachen = new Handsachen();
    public final Begegnung begegnung = new Begegnung();
    private final Vector3 ptmp = new Vector3();

    @Override
    public void render3d(GameWorld w, RenderContext ctx) {
        sachen.zeichnen(w, ctx, peds, regen);
        if (Netz.inst != null && Netz.inst.umfeld.passanten.size > 0) sachen.zeichnen(w, ctx, Netz.inst.umfeld.passanten, regen);
        begegnung.zeichnen(w, ctx);
    }

    /** So viele Leute sollen gerade um mich herum unterwegs sein. */
    private int soll(GameWorld w, float px, float pz) {
        int cx = CityMap.cellOf(px), cz = CityMap.cellOf(pz);
        float n = 1.3f * w.city.fusswege.dichte(cx, cz) * Tageslauf.menge(w.dayTime, regen);
        // Am Strand, im Wald und auf dem Feld zählt der Boden rundherum
        int land = 0;
        for (int i = -1; i <= 1; i++) for (int k = -1; k <= 1; k++) land = Math.max(land, Tageslauf.land(w.city.districtAt(px + i * 50f, pz + k * 50f), w.city.tileAt(px + i * 50f, pz + k * 50f), w.dayTime, regen));
        return Math.round((n + (n > 20 ? land * 0.4f : land)) * ch.blockcity.ui.Settings.pedScale());
    }

    @Override
    public void update(GameWorld w, float dt) {
        float px = w.player.pos.x, pz = w.player.pos.z;
        Vehicle pv = w.player.vehicle;

        densityTimer -= dt;
        if (densityTimer <= 0) { densityTimer = .5f; regen = WeatherSystem.rain > 0.3f; targetCount = (int) Math.ceil(soll(w, px, pz) * Netz.anteil(110)); }

        // Update + Despawn
        hornCooldown -= dt;
        boolean horn = pv != null && w.controls.hornPressed && hornCooldown <= 0;
        if (horn) hornCooldown = 0.6f;
        for (int i = peds.size - 1; i >= 0; i--) {
            Pedestrian p = peds.get(i);
            if (p.removed) { peds.removeIndex(i); continue; }
            float dx = p.pos.x - px, dz = p.pos.z - pz;
            float d2 = dx * dx + dz * dz;
            if (!p.persistent && p.state != Pedestrian.State.SCRIPTED &&
                    (d2 > DESPAWN * DESPAWN || peds.size > targetCount && p.isCalm()
                    && d2 > 625f && !sichtbar(w,p.pos.x,p.pos.z))) { Netz.abgeben(p, 115); p.removed = true; peds.removeIndex(i); continue; }
            if (d2 < 55f * 55f) {
                p.tick(dt);
                if (!p.dead && !p.removed) reactToVehicles(w, p, pv, horn, d2);
                if (d2 < 16f && !p.dead && pv == null) anstossen(w, p);
            } else {
                p.lodAccum += dt;
                float step = d2 < 90f * 90f ? 0.15f : 0.4f;
                if (p.lodAccum >= step) { p.tick(Math.min(p.lodAccum, 0.5f)); p.lodAccum = 0; }
            }
        }
        abstand(w, px, pz);
        bedrohen(w);
        takt -= dt;
        if (takt <= 0) { takt = 0.5f; gaffer(w, 0.5f); melden(w, 0.5f); schirme(); }
        begegnung.update(w, this, dt);

        // Spawn
        spawnTimer -= dt;
        if (spawnTimer <= 0 && peds.size < targetCount && !ch.blockcity.minigames.Minigames.zombieActive) { // [MINIGAMES] keine Passanten im Zombie-Modus
            spawnTimer = fails > 10 ? 0.5f : 0.08f;
            if (spawnNear(w, px, pz)) fails = 0; else fails++;
        }
    }

    /** Bei Regen spannt gut die Hälfte der Leute einen Schirm auf. */
    private void schirme() {
        for (int i = 0; i < peds.size; i++) {
            Pedestrian p = peds.get(i);
            p.schirm = regen && p.nummer % 5 < 3 && !p.jogger && !p.kind && p.dogType < 0 && !p.rolle.arbeitet() && p.isCalm() && (p.state != Pedestrian.State.SIT || p.standWait)
                    && !(p.world.city.innen != null && p.world.city.innen.drin(p.pos));
        }
    }

    // ---------------------------------------------------------------- Platz auf dem Trottoir

    /** Leute gehen nicht durcheinander hindurch. Nur in meiner Nähe, dort sieht man es. */
    private void abstand(GameWorld w, float px, float pz) {
        for (int i = 0; i < peds.size; i++) {
            Pedestrian a = peds.get(i);
            if (a.dead || a.knockdownTimer > 0 || a.sitPose || a.state == Pedestrian.State.LIEGEN || a.state == Pedestrian.State.TUER || Math.abs(a.pos.x - px) > 30f || Math.abs(a.pos.z - pz) > 30f) continue;
            for (int k = i + 1; k < peds.size; k++) {
                Pedestrian b = peds.get(k);
                float dx = b.pos.x - a.pos.x, dz = b.pos.z - a.pos.z, d2 = dx * dx + dz * dz;
                if (d2 > 0.5f || b.dead || b.knockdownTimer > 0 || b.sitPose || b.state == Pedestrian.State.LIEGEN || b.state == Pedestrian.State.TUER) continue;
                float d = (float) Math.sqrt(d2) + 1e-3f, s = (0.71f - d) * 0.12f;
                // Leicht nach rechts, damit zwei Entgegenkommende aneinander vorbeifinden
                float nx = dx / d, nz = dz / d, qx = nx + nz * 0.6f, qz = nz - nx * 0.6f;
                if (a.state != Pedestrian.State.SCRIPTED) { a.pos.x -= qx * s; a.pos.z -= qz * s; }
                if (b.state != Pedestrian.State.SCRIPTED) { b.pos.x += qx * s; b.pos.z += qz * s; }
            }
        }
    }

    private void anstossen(GameWorld w, Pedestrian p) {
        ch.blockcity.entity.Player ich = w.player;
        float dx = p.pos.x - ich.pos.x, dz = p.pos.z - ich.pos.z, d2 = dx * dx + dz * dz;
        if (d2 > 0.72f * 0.72f || ich.dead || Math.abs(p.pos.y - ich.pos.y) > 1.2f || p.knockdownTimer > 0 || p.state == Pedestrian.State.LIEGEN) return;
        float tempo = (float) Math.sqrt(ich.vel.x * ich.vel.x + ich.vel.z * ich.vel.z), d = (float) Math.sqrt(d2) + 1e-3f;
        if (p.state != Pedestrian.State.SCRIPTED && !p.sitPose) { p.pos.x += dx / d * (0.72f - d) * 0.6f; p.pos.z += dz / d * (0.72f - d) * 0.6f; w.city.resolveCircle(p.pos, p.radius, null); }
        // Nur wenn ich auf ihn zugehe, nicht wenn er an mir vorbeistreift
        if (ich.vel.x * dx + ich.vel.z * dz > 0.5f * d) p.anrempeln(ich.pos.x, ich.pos.z, tempo);
    }

    /** Wer im Fadenkreuz steht, nimmt die Hände hoch. */
    private void bedrohen(GameWorld w) {
        ch.blockcity.combat.WeaponSystem ws = ch.blockcity.combat.WeaponSystem.get(w);
        if (ws == null || !w.player.aiming || w.player.dead || ws.weapon().isMelee()) return;
        // Solange ich ungefähr in seine Richtung ziele, lässt er die Hände oben
        Vector3 blick = w.camera.cam.direction;
        for (int i = 0; i < peds.size; i++) {
            Pedestrian q = peds.get(i);
            if (q.state != Pedestrian.State.HAENDE) continue;
            ptmp.set(q.pos).sub(w.player.pos).y = 0;
            float l = ptmp.len();
            if (l < 16f && ptmp.x * blick.x + ptmp.z * blick.z > 0.93f * l * Math.sqrt(blick.x * blick.x + blick.z * blick.z)) q.bedroht(w.player);
        }
        if (!(ws.target instanceof Pedestrian p)) return;
        if (p.pos.dst2(w.player.pos) < 22f * 22f) p.bedroht(w.player);
    }

    // ---------------------------------------------------------------- Schaulustige und Anrufe

    private static final int VORFAELLE = 6;
    private final float[] vx = new float[VORFAELLE], vz = new float[VORFAELLE], vZeit = new float[VORFAELLE];
    private final int[] vLeute = new int[VORFAELLE];
    private int vNaechster;

    /** Hier ist etwas passiert. Ein paar Sekunden später kommen die ersten Schaulustigen. */
    public void vorfall(float x, float z) {
        for (int i = 0; i < VORFAELLE; i++) if (vZeit[i] > 0 && Math.abs(vx[i] - x) < 10 && Math.abs(vz[i] - z) < 10) return;
        vx[vNaechster] = x; vz[vNaechster] = z; vZeit[vNaechster] = 45f; vLeute[vNaechster] = 0;
        vNaechster = (vNaechster + 1) % VORFAELLE;
    }

    private void gaffer(GameWorld w, float dt) {
        for (int v = 0; v < VORFAELLE; v++) {
            if (vZeit[v] <= 0) continue;
            vZeit[v] -= dt;
            // Zuerst muss sich die Lage beruhigen
            if (vZeit[v] > 39f || vLeute[v] >= 6) continue;
            for (int i = 0; i < peds.size; i++) {
                Pedestrian p = peds.get(i);
                if (p.kind || p.jogger || !p.isCalm() || p.state == Pedestrian.State.LIEGEN || p.persistent || p.chef != null || w.rnd.nextFloat() > 0.25f) continue;
                float dx = p.pos.x - vx[v], dz = p.pos.z - vz[v];
                if (dx * dx + dz * dz > 38f * 38f) continue;
                p.gaffen(vx[v], vz[v], 10f + w.rnd.nextFloat() * 12f); vLeute[v]++;
                break;
            }
        }
    }

    private float meldungIn = -1f, meldungHitze;
    private int versuche;
    private Pedestrian zeuge;
    private final Vector3 tatort = new Vector3();

    /** Eine kleine Tat ohne Polizei in Sicht: jemand muss sie erst telefonisch melden. false, wenn niemand da ist, der es könnte. */
    public boolean polizeiRufen(GameWorld w, Vector3 wo, float hitze, boolean opfer) {
        if (meldungIn >= 0 || zeuge != null) { meldungHitze = Math.min(2f, meldungHitze + hitze * 0.5f); return true; }
        if (!opfer && !jemandDa(w, wo)) return false; // der Bestohlene steigt erst gleich aus und meldet es dann selber
        tatort.set(wo); meldungHitze = hitze; meldungIn = 1.2f; versuche = 0;
        return true;
    }

    /** Sieht es überhaupt jemand? Auch wer am Boden liegt oder am Steuer sitzt, kann später noch anrufen. */
    private boolean jemandDa(GameWorld w, Vector3 wo) {
        for (int i = 0; i < w.npcs.size; i++) { Character c = w.npcs.get(i); if (!c.kind && !c.dead && !c.removed && (c.vehicle != null || c instanceof Pedestrian) && c.pos.dst2(wo) < 900f) return true; }
        return false;
    }

    private Pedestrian findeZeuge(GameWorld w, Vector3 wo) {
        Pedestrian best = null; float bd = 1e9f;
        for (int i = 0; i < peds.size; i++) {
            Pedestrian p = peds.get(i);
            if (p.kind || p.dead || p.removed || p.knockdownTimer > 0 || p.persistent || p.state == Pedestrian.State.SCRIPTED || p.state == Pedestrian.State.FIGHT || p.state == Pedestrian.State.HAENDE || p.state == Pedestrian.State.TUER || p.rolle == Rolle.RAEUBER) continue;
            float d = Math.abs((float) Math.sqrt(p.pos.dst2(wo)) - 11f); // weder direkt daneben noch zu weit weg
            if (d < bd && d < 30f) { bd = d; best = p; }
        }
        return best;
    }

    private void melden(GameWorld w, float dt) {
        if (w.wantedLevel > 0 || w.player.dead) { meldungIn = -1f; zeuge = null; return; }
        if (zeuge != null) {
            if (zeuge.state == Pedestrian.State.ANRUF && !zeuge.dead && !zeuge.removed) return;
            zeuge = null; meldungIn = 3f; // Anruf unterbrochen, vielleicht probiert es noch jemand
            if (++versuche > 1) { meldungIn = -1f; return; }
        }
        if (meldungIn < 0 || (meldungIn -= dt) > 0) return;
        meldungIn = -1f;
        zeuge = findeZeuge(w, tatort);
        if (zeuge == null && Netz.zusammen()) { ch.blockcity.police.WantedSystem.addHeat(w, meldungHitze, 2f); return; } // jemand aus der Stadt des anderen hat es gesehen
        if (zeuge == null) { if (++versuche < 4) meldungIn = 2f; return; } // vielleicht steht das Opfer bald wieder auf
        zeuge.anrufen(tatort.x, tatort.z, 5.5f);
        if (zeuge.pos.dst2(w.player.pos) < 45f * 45f) w.toast("Jemand ruft die Polizei", 2.2f, WARNUNG);
    }

    private static final com.badlogic.gdx.graphics.Color WARNUNG = new com.badlogic.gdx.graphics.Color(1f, 0.85f, 0.4f, 1);
    /** Zeuge am Telefon, oder null. */
    public Pedestrian zeuge() { return zeuge; }

    void anrufFertig(Pedestrian p) {
        if (p != zeuge) return;
        zeuge = null;
        ch.blockcity.police.WantedSystem.addHeat(p.world, meldungHitze, 2f);
    }

    // ---------------------------------------------------------------- Haustüren

    /** Türen nach Kartenfeldern von 64 m sortiert, damit niemand alle Häuser der Stadt absucht. */
    private IntArray[] tuerFeld;
    private static final int FELD = 64, FELDER = (int) (CityMap.WORLD_SIZE / FELD) + 1;

    private static int feld(float x, float z) { return MathUtils.clamp((int) (z / FELD), 0, FELDER - 1) * FELDER + MathUtils.clamp((int) (x / FELD), 0, FELDER - 1); }

    /** Sucht eine Tür im Umkreis, für die sich diese Person gerade interessiert. */
    private Tuer tuer(GameWorld w, float x, float z, float weit, Rolle rolle) {
        if (w.city.tueren == null) return null;
        Array<Tuer> alle = w.city.tueren.alle;
        if (tuerFeld == null) {
            tuerFeld = new IntArray[FELDER * FELDER];
            for (int i = 0; i < alle.size; i++) {
                Tuer t = alle.get(i);
                if (t.stock != 0 || t.vorlage == null) continue;
                int f = feld(t.x, t.z);
                if (tuerFeld[f] == null) tuerFeld[f] = new IntArray();
                tuerFeld[f].add(i);
            }
        }
        IntArray f = tuerFeld[feld(x, z)];
        if (f == null) return null;
        for (int v = 0; v < 6; v++) {
            Tuer t = alle.get(f.get(w.rnd.nextInt(f.size)));
            if (Math.abs(t.x - x) > weit || Math.abs(t.z - z) > weit) continue;
            // Vor meinen Augen direkt neben mir geht niemand durch die geschlossene Tür
            float dx = t.x - w.player.pos.x, dz = t.z - w.player.pos.z;
            if (dx * dx + dz * dz < 17f * 17f || w.rnd.nextFloat() > Tageslauf.tuerLust(t.vorlage, rolle, w.dayTime)) continue;
            return t;
        }
        return null;
    }

    boolean tuerSuchen(Pedestrian p) {
        if (p.persistent || p.world.rnd.nextFloat() > 0.3f) return false;
        Tuer t = tuer(p.world, p.pos.x, p.pos.z, 26f, p.rolle);
        if (t == null || !NpcNav.lineClear(p.world.city, p.pos.x, p.pos.z, t.x - t.nx * 1.5f, t.z - t.nz * 1.5f)) return false;
        p.durchTuer(t, false);
        return true;
    }

    private void reactToVehicles(GameWorld w, Pedestrian p, Vehicle pv, boolean horn, float d2ToPlayer) {
        if (p.state == Pedestrian.State.SCRIPTED && p.knockdownTimer > 0) return;
        for (int i = 0; i < w.vehicles.size; i++) {
            Vehicle v = w.vehicles.get(i);
            float adx = p.pos.x - v.pos.x, adz = p.pos.z - v.pos.z;
            if (adx * adx + adz * adz > 100f) continue;
            float sp = Math.abs(v.speed);
            if (v.exploded) continue;
            float fx = v.forwardX(), fz = v.forwardZ();
            float f = adx * fx + adz * fz;
            float lat = -adx * fz + adz * fx;
            float hl = v.length * 0.5f + 0.3f, hw = v.width * 0.5f + 0.3f;
            if (sp > 2.5f && Math.abs(f) < hl && Math.abs(lat) < hw && p.pos.y < v.pos.y + 1.8f) {
                boolean lebte = !p.dead;
                int geld = p.cash;
                if (v instanceof ch.blockcity.netz.Geist) p.cash = 0;
                p.hitByVehicle(v, sp);
                if (p.kind) return;
                if (v instanceof ch.blockcity.netz.Geist g) { if (!p.dead) p.cash = geld; if (lebte) Netz.tat(g.wer, p.dead ? "murder" : "hit_pedestrian", p.pos, p.dead ? 3 : 1); }
                vorfall(p.pos.x, p.pos.z);
                if (v == pv && !p.dead) w.reportCrime("hit_pedestrian", p.pos, 1);
                return;
            }
            if (sp > 5f && p.knockdownTimer <= 0 && !p.dead) {
                float dirSign = v.speed >= 0 ? 1 : -1;
                float ahead = f * dirSign - hl;
                if (ahead > 0 && ahead < 4f + sp * 0.7f && Math.abs(lat) < hw + 0.6f) {
                    p.tryDodge(v, lat >= 0 ? 1 : -1);
                } else if (v == pv && sp > 7f && adx * adx + adz * adz < 49f && p.isCalm()) {
                    p.onThreat(v.pos.x, v.pos.z, 1, (float) Math.sqrt(adx * adx + adz * adz));
                }
            }
            if (horn && v == pv && f * (v.speed >= 0 ? 1 : -1) > 0 && f * f < 400f && Math.abs(lat) < 6f && p.isCalm()) {
                { p.startFlee(v.pos.x, v.pos.z, 2.5f); if (w.rnd.nextFloat() < 0.4f) p.sag(p.kind ? Sprueche.Anlass.KIND_WEG : Sprueche.Anlass.HUPE, false); }
            }
        }
    }

    private boolean spawnNear(GameWorld w, float px, float pz) {
        float ang = w.rnd.nextFloat() * MathUtils.PI2;
        float dist = SPAWN_MIN + w.rnd.nextFloat() * (SPAWN_MAX - SPAWN_MIN);
        float x = px + MathUtils.sin(ang) * dist, z = pz + MathUtils.cos(ang) * dist;
        int cx = CityMap.cellOf(x), cz = CityMap.cellOf(z);
        byte gebiet = w.city.districtAt(x, z), boden = w.city.tileAt(x, z);
        if (!w.city.fusswege.erlaubt(cx,cz)) return landSpawn(w, x, z, gebiet, boden);
        if (w.rnd.nextFloat() < 0.18f && ausDerTuer(w, x, z)) return true;
        if (sichtbar(w,CityMap.cellCenter(cx),CityMap.cellCenter(cz))) return false;
        if (!regen && w.rnd.nextFloat() < 0.2f && trySpawnSitter(w, cx, cz)) return true;
        if (w.rnd.nextFloat() < 0.15f && trySpawnBusWaiter(w, cx, cz)) return true;
        x = CityMap.cellCenter(cx) + (w.rnd.nextFloat() - 0.5f) * 5f;
        z = CityMap.cellCenter(cz) + (w.rnd.nextFloat() - 0.5f) * 5f;
        if (sichtbar(w,x,z)) return false;
        Pedestrian p = spawnAt(w, x, z, Tageslauf.rolle(gebiet, boden, w.dayTime, regen, w.rnd));
        gruppe(w, p, gebiet, boden);
        return true;
    }

    /** Jemand zu p dazu, aber nicht im genau gleichen Aufzug wie die Leute daneben. */
    private Pedestrian begleiter(GameWorld w, Pedestrian p, float x, float z, Rolle r) {
        Pedestrian q = spawnAt(w, x, z, r);
        for (int i = 0; i < 6 && gleichDaneben(q, p); i++) q.umziehen(r, Tageslauf.variante(r, w.dayTime, regen, w.rnd));
        return q;
    }
    private boolean gleichDaneben(Pedestrian q, Pedestrian p) {
        if (q.look == p.look) return true;
        for (int i = Math.max(0, peds.size - 4); i < peds.size; i++) { Pedestrian o = peds.get(i); if (o != q && o.look == q.look && o.pos.dst2(q.pos) < 16f) return true; }
        return false;
    }

    /** Kinder sind mit anderen unterwegs, und auch Erwachsene gehen gern zu zweit oder zu dritt. */
    private void gruppe(GameWorld w, Pedestrian p, byte gebiet, byte boden) {
        float z = w.rnd.nextFloat();
        if (p.kind) {
            boolean familie = z < 0.6f;
            if (familie) p.umziehen(w.rnd.nextInt(5) == 0 ? Rolle.SENIOR : Rolle.PASSANT, w.rnd.nextInt(30));
            if (familie) { p.walkSpeed = 1.15f; p.cash = 20; p.accessory = 0; p.dogType = -1; p.handyGang = false; }
            int n = 1 + w.rnd.nextInt(2);
            for (int i = 1; i <= n; i++) begleiter(w, p, p.pos.x - i * 0.8f, p.pos.z + i * 0.5f, Rolle.KIND).folge(p, i);
            return;
        }
        if (z > 0.9f && !p.jogger && !regen && p.state == Pedestrian.State.WALK) { // zwei bleiben auf einen Schwatz stehen
            Pedestrian q = begleiter(w, p, p.pos.x + 0.55f, p.pos.z + 0.95f, w.rnd.nextBoolean() ? p.rolle : Rolle.PASSANT);
            float sekunden = 25f + w.rnd.nextFloat() * 45f;
            p.startChat(q, sekunden); q.startChat(p, sekunden + 1f);
            return;
        }
        if (p.jogger ? z > 0.15f : z > 0.3f || p.rolle.arbeitet() && p.rolle != Rolle.BAU) return;
        if (p.dogType >= 0) return;
        int n = z < 0.07f ? 2 : 1;
        for (int i = 1; i <= n; i++) begleiter(w, p, p.pos.x - i * 0.8f, p.pos.z + i * 0.5f, w.rnd.nextFloat() < 0.7f ? p.rolle : Rolle.PASSANT).folge(p, i);
    }

    private boolean ausDerTuer(GameWorld w, float x, float z) {
        Tuer t = tuer(w, x, z, 32f, Rolle.PASSANT);
        if (t == null || !w.city.fusswege.erlaubt(CityMap.cellOf(t.x - t.nx * 3f), CityMap.cellOf(t.z - t.nz * 3f))) return false;
        Rolle r = Tageslauf.rolle(w.city.districtAt(t.x, t.z), CityMap.SIDEWALK, w.dayTime, regen, w.rnd);
        Pedestrian p = spawnAt(w, t.x - t.nx * 1.5f, t.z - t.nz * 1.5f, r == Rolle.KIND ? Rolle.PASSANT : r);
        p.dogType = -1;
        p.durchTuer(t, true);
        return true;
    }

    /** Leute abseits der Trottoirs: Badegäste, Wanderer, Bauern, Spaziergänger im Park. */
    private boolean landSpawn(GameWorld w, float x, float z, byte gebiet, byte boden) {
        if (w.rnd.nextInt(16) >= Tageslauf.land(gebiet, boden, w.dayTime, regen) || !Pedestrian.freiesLand(w, x, z) || sichtbar(w, x, z)) return false;
        Rolle r = Tageslauf.rolle(gebiet, boden, w.dayTime, regen, w.rnd);
        Pedestrian p = spawnAt(w, x, z, r);
        p.startStreifen();
        if (r == Rolle.STRAND && w.rnd.nextFloat() < 0.5f) p.hinlegen();
        else if (r != Rolle.BAUER) gruppe(w, p, gebiet, boden);
        return true;
    }

    boolean sichtbar(GameWorld w, float x, float z) {
        return Netz.freundSieht(x, z, 32, 110) || w.camera.cam.frustum.sphereInFrustum(x,w.groundHeight(x,z,1f)+1,z,2.5f);
    }

    private final float[] benchTmp = new float[3];

    /** Sucht eine Bank in der Nähe der Zelle und setzt jemanden darauf (falls frei). */
    private boolean trySpawnSitter(GameWorld w, int cx, int cz) {
        for (int i = -5; i <= 5; i++)
            for (int j = -5; j <= 5; j++) {
                if (!ch.blockcity.render.CityRenderer.sidewalkBenchSeat(w.city, cx + i, cz + j, benchTmp)) continue;
                if (!w.city.fusswege.erlaubt(CityMap.cellOf(benchTmp[0]),CityMap.cellOf(benchTmp[1]))
                        || sichtbar(w,benchTmp[0],benchTmp[1])) continue;
                for (int k = 0; k < peds.size; k++) {
                    Pedestrian o = peds.get(k);
                    float dx = o.pos.x - benchTmp[0], dz = o.pos.z - benchTmp[1];
                    if (dx * dx + dz * dz < 1.2f) return false;
                }
                Pedestrian p = erwachsener(w, benchTmp[0], benchTmp[1]);
                p.startSit(benchTmp[0], benchTmp[1], benchTmp[2], 25f + w.rnd.nextFloat() * 60f);
                return true;
            }
        return false;
    }

    /** Setzt jemanden stehend an eine Bushaltestelle in der Nähe der Zelle. */
    private boolean trySpawnBusWaiter(GameWorld w, int cx, int cz) {
        for (int i = -5; i <= 5; i++)
            for (int j = -5; j <= 5; j++) {
                if (!ch.blockcity.render.CityRenderer.busStopSpot(w.city, cx + i, cz + j, benchTmp)) continue;
                if (!w.city.fusswege.erlaubt(CityMap.cellOf(benchTmp[0]),CityMap.cellOf(benchTmp[1]))
                        || sichtbar(w,benchTmp[0],benchTmp[1])) continue;
                for (int k = 0; k < peds.size; k++) {
                    Pedestrian o = peds.get(k);
                    float dx = o.pos.x - benchTmp[0], dz = o.pos.z - benchTmp[1];
                    if (dx * dx + dz * dz < 6f) return false;
                }
                Pedestrian p = erwachsener(w, benchTmp[0], benchTmp[1]);
                p.dogType = -1;
                p.startBusWait(benchTmp[0], benchTmp[1], benchTmp[2], 20f + w.rnd.nextFloat() * 40f);
                return true;
            }
        return false;
    }

    /** Jemand aus dem Quartier, der allein sitzen oder warten kann. */
    private Pedestrian erwachsener(GameWorld w, float x, float z) {
        Rolle r = Tageslauf.rolle(w.city.districtAt(x, z), CityMap.SIDEWALK, w.dayTime, regen, w.rnd);
        return spawnAt(w, x, z, r == Rolle.KIND || r == Rolle.JOGGER ? Rolle.PASSANT : r);
    }

    /** Erzeugt einen Fussgänger an (x,z) (z.B. für Missionen: danach setScripted/persistent setzen). */
    public Pedestrian spawnAt(GameWorld w, float x, float z) { return spawnAt(w, x, z, null); }

    /** Wie oben, aber in einer bestimmten Rolle. */
    public Pedestrian spawnAt(GameWorld w, float x, float z, Rolle rolle) {
        Pedestrian p = new Pedestrian(w, rolle);
        p.placeAt(x, z);
        peds.add(p);
        w.npcs.add(p);
        return p;
    }

    /** Alarmiert Fussgänger im Umkreis (z.B. nach Schüssen oder einem Todesfall). */
    public void alarm(GameWorld world, float x, float z, float radius, int level, Pedestrian source) {
        float r2 = radius * radius;
        for (int i = 0; i < peds.size; i++) {
            Pedestrian p = peds.get(i);
            if (p == source || p.dead) continue;
            float dx = p.pos.x - x, dz = p.pos.z - z;
            float d2 = dx * dx + dz * dz;
            if (d2 > r2) continue;
            p.onThreat(x, z, level, (float) Math.sqrt(d2));
        }
    }

    @Override
    public void onCrime(GameWorld w, String type, Vector3 where, int severity) {
        if ("hit_pedestrian".equals(type) && severity <= 1) { alarm(w, where.x, where.z, 12f, 1, null); return; }
        alarm(w, where.x, where.z, 14f + severity * 11f, Math.max(1, severity), null);
    }

    @Override
    public void onActorKilled(GameWorld w, Actor victim, Actor killer) {
        // Pedestrian.onDeath alarmiert bereits selbst.
        if (victim instanceof Character && !(w.city.innen != null && w.city.innen.drin(victim.pos))) vorfall(victim.pos.x, victim.pos.z);
    }

    /** Aus dem Fahrer im Auto wird ein richtiger Fussgänger. */
    public Pedestrian aussteigen(GameWorld w, Character fahrer, ch.blockcity.entity.Car auto) {
        Pedestrian p = new Pedestrian(w, w.rnd.nextInt(4) == 0 ? Rolle.BUERO : Rolle.PASSANT);
        p.dogType = -1; p.accessory = 0; p.handyGang = false; p.schirm = false;
        p.pos.set(fahrer.pos); p.pos.y = w.groundHeight(p.pos.x, p.pos.z, auto.pos.y + 0.5f);
        w.city.resolveCircle(p.pos, p.radius, null);
        p.vel.set(fahrer.vel); p.yaw = auto.yaw; p.health = Math.max(1f, Math.min(p.maxHealth, fahrer.health));
        p.knockdownTimer = fahrer.knockdownTimer; p.threatX = auto.pos.x; p.threatZ = auto.pos.z; p.lastX = p.pos.x; p.lastZ = p.pos.z;
        fahrer.removed = true;
        peds.add(p); w.npcs.add(p);
        return p;
    }
}
