package ch.blockcity.story;

import ch.blockcity.GameWorld;
import ch.blockcity.activities.Activities;
import ch.blockcity.activities.Gangster;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.city.CityMap;
import ch.blockcity.combat.Weapon;
import ch.blockcity.combat.WeaponSystem;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Character;
import ch.blockcity.input.Controls;
import ch.blockcity.missions.MarkerRenderer;
import ch.blockcity.missions.Places;
import ch.blockcity.npc.Aussehen;
import ch.blockcity.npc.Sprechblasen;
import ch.blockcity.render.RenderContext;
import ch.blockcity.weltraum.Bau;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

import static ch.blockcity.story.Tyrannen.*;

/**
 * Auf den Hochsitz steigen, beobachten und im richtigen Moment schiessen. Jeder Tyrann hat eine Macke, die man durchs Zielfernrohr erkennt:
 * Pompo steht hinter Panzerglas, bis er salutiert. Frostina kreist auf dem Schlitten. Zack hat drei Doppelgänger. Am Gipfel rennen alle zum Bunker.
 */
final class Scharfschuss extends Schritt {
    private static final float HOCH = 7.6f, BUNKER = -13;
    private final Residenz haus; private final int art; // 3 ist der Gipfel
    private Vector3 z; final Vector3 sitz = new Vector3(); private final Array<Figur> leute = new Array<>(); private final Array<Figur> ziele = new Array<>();
    private boolean oben, geliehen; private int alarm, gezaehlt; private float uhr, versteckt, fall, takt, warnT; private int erledigt;
    private final Vector3 v = new Vector3(), q = new Vector3();

    Scharfschuss(Residenz haus) { this.haus = haus; art = haus.arten.length > 1 ? 3 : haus.arten[0]; }

    /** Eine Figur vor der Residenz. Sie läuft, wohin der Schritt sie schickt, und hält still, bis jemand trifft. */
    private final class Figur extends Character {
        final int tyrann; final boolean echt; int salut; private float gang;
        Figur(int tyrann, boolean echt, Aussehen a) { this.tyrann = tyrann; this.echt = echt; anziehen(a); maxHealth = health = 100; radius = tyrann >= 0 ? .62f : .34f; w.npcs.add(this); }
        @Override public void damage(float menge, Actor quelle) { if (!dead && quelle == w.player) getroffen(this); }
        void stelle(float x, float zz, float richtung, float dt) {
            float dx = x - pos.x, dz = zz - pos.z, d = (float) Math.sqrt(dx * dx + dz * dz), s = dt > 0 ? Math.min(6, d / dt) : 0; onGround = true;
            if (d > 3) s = 0; pos.x = x; pos.z = zz; pos.y = w.groundHeight(x, zz, z.y + 1); vel.set(s > .3f ? dx / d * s : 0, 0, s > .3f ? dz / d * s : 0); walkPhase += s * dt * 2.6f; yaw = lerpAngle(yaw, s > .4f ? MathUtils.atan2(dx, dz) : richtung, Math.min(1, 9 * dt));
        }
        @Override protected void stellen(float t, float tempo) {
            if (salut == 1) { pose[ARM_R] = -150; pose[SEIT_R] = 34; pose[ELL_R] = -112; pose[ARM_L] = 4; }
            else if (salut == 2) { float s = MathUtils.sin(t * 3); pose[ARM_R] = -95 + 30 * s; pose[ARM_L] = -80 - 30 * s; pose[ELL_R] = pose[ELL_L] = -40; pose[DREH] = 12 * s; }
            else if (salut == 3) { pose[ARM_R] = -100; pose[ELL_R] = -95 + 12 * MathUtils.sin(t * 9); pose[ARM_L] = -40; pose[ELL_L] = -80; }
            else if (salut == 4) { pose[ARM_L] = pose[ARM_R] = -58; pose[ELL_L] = pose[ELL_R] = -62; pose[NICK] = 18; }
        }
    }

    /** Platz für den Hochsitz: vor der Residenz, trocken, frei und mit Blick auf den Platz. */
    private static void suche(GameWorld w, Vector3 z, Vector3 aus) {
        CityMap m = w.city; float best = 1e9f; aus.set(z.x, 0, z.z + 60);
        for (int d = 52; d <= 82; d += 6) for (int i = 0; i < 17; i++) {
            float a = (i + 1) / 2 * (i % 2 == 0 ? .14f : -.14f), x = z.x + MathUtils.sin(a) * d, zz = z.z + MathUtils.cos(a) * d; byte t = m.tileAt(x, zz);
            if (t == CityMap.WATER || t == CityMap.BUILDING || t == CityMap.TREE || CityMap.roadTile(t) || m.oben(x, zz, 40) > -500) continue;
            float y = m.boden(x, zz), auge = y + HOCH + 1.6f, schlecht = Math.abs(d - 62) * .3f + Math.abs(a) * 14; if (m.plaetze.stoert(ch.blockcity.city.Plaetze.platz("", x, zz, 0, 0, 0, 2, 2), null) != null) schlecht += 60;
            for (int k = -1; k <= 1; k++) for (int s = 1; s < 24; s++) {
                float f = s / 24f, lx = x + (z.x + k * 8 - x) * f, lz = zz + (z.z - 3 - zz) * f, ly = auge + (z.y + 1 - auge) * f, frei = ly - m.boden(lx, lz); byte q = m.tileAt(lx, lz);
                if (frei < .4f) schlecht += 40; if (q == CityMap.TREE && frei < 7) schlecht += 9; if ((q == CityMap.BUILDING) && m.oben(lx, lz, ly + 60) > ly) schlecht += 40;
            }
            if (schlecht < best) { best = schlecht; aus.set(x, y, zz); }
        }
    }

    @Override void start() {
        z = haus.z; haus.fall = -1; oben = false; alarm = erledigt = 0; uhr = 0; versteckt = 0; fall = -1; suche(w, z, sitz); aufraeumen();
        haus.sitz = sitz; haus.zusatz = art;
        if (art == HUT) ziele.add(new Figur(HUT, true, Aussehen.tyrann(w, HUT)));
        else if (art == EIS) ziele.add(new Figur(EIS, true, Aussehen.tyrann(w, EIS)));
        else if (art == ECKE) { int e = MathUtils.random(3); for (int i = 0; i < 4; i++) ziele.add(new Figur(ECKE, i == e, Aussehen.tyrann(w, ECKE))); }
        else for (int i = 0; i < 3; i++) ziele.add(new Figur(i, true, Aussehen.tyrann(w, i)));
        for (int i = 0; i < 4; i++) leute.add(new Figur(-1, false, Aussehen.garde(w, art == 3 ? i % 3 : art, i)));
        stellen(0);
    }
    private void aufraeumen() { for (Figur f : ziele) f.removed = true; for (Figur f : leute) f.removed = true; ziele.clear(); leute.clear(); }

    // ---------------------------------------------------------------- Was die Leute dort unten tun
    private float ph() { return uhr % 12; }
    /** Knallt gerade die Salutkanone? Dann hört niemand einen Schuss. */
    private boolean laut() { float p = ph(); return art == HUT && p > 8.4f && p < 11.2f; }
    private boolean ball(Figur f) { return art == ECKE && f.echt && uhr % 8 < 3; }
    private boolean glace() { return art == EIS && uhr % 13 > 9.6f; }
    private float weg; // Frostinas Weg auf der Bahn
    private void stellen(float dt) {
        for (int i = 0; i < leute.size; i++) { Figur f = leute.get(i); if (!f.dead) f.stelle(z.x + (i % 2 == 0 ? -1 : 1) * (i < 2 ? 3.6f : 7.2f), z.z + (i < 2 ? 1.5f : -2), 0, dt); }
        for (int i = 0; i < ziele.size; i++) {
            Figur f = ziele.get(i); if (f.dead) continue; f.salut = 0;
            if (versteckt > 0) { f.stelle(z.x + (i - (ziele.size - 1) / 2f) * 1.2f, z.z + BUNKER, 0, dt); f.pos.y = z.y - 30; continue; }
            if (art == HUT) {
                float p = ph(), k = p < 7 ? 0 : p < 8.2f ? (p - 7) / 1.2f : p < 11 ? 1 : Math.max(0, 1 - (p - 11) / 1); k = k * k * (3 - 2 * k); f.stelle(z.x + MathUtils.lerp(5, 0, k), z.z + MathUtils.lerp(-6.1f, -3.4f, k), 0, dt); f.salut = k > .95f ? 1 : k < .05f ? 2 : 0;
                if (laut() && (takt -= dt) <= 0) { takt = .75f; AudioSystem.playAt("explosion", v.set(z.x - 5.4f, z.y + 1, z.z + 2), .5f); }
            } else if (art == EIS) {
                if (!glace()) weg += dt * .62f; float a = weg; f.stelle(z.x + MathUtils.sin(a) * 8.2f, z.z + 2.6f + MathUtils.cos(a) * 4.4f, 0, dt); f.vel.setZero(); f.walkPhase = 0; f.pos.y += .42f; f.salut = glace() ? 3 : 4; f.yaw = glace() ? .2f : a + MathUtils.HALF_PI;
            } else if (art == ECKE) {
                float s = ((marsch * .16f + i * .25f) % 1) * 4, k = (s % 1) * 2 - 1, r = 4.4f; int e = (int) s; float x = e == 0 ? k * r : e == 1 ? r : e == 2 ? -k * r : -r, y = e == 0 ? -r : e == 1 ? k * r : e == 2 ? r : -k * r; f.stelle(z.x + x, z.z + 2.4f + y, 0, dt); if (ball(f)) f.salut = 3; else if (!f.echt) f.salut = 0;
            } else {
                float x = i == 0 ? -7.6f : i == 1 ? -5 : -2.4f, y = i == 1 ? -1.4f : -3.9f; if (erledigt > 0) { float k = Math.min(1, flucht / 8.5f); x = MathUtils.lerp(x, (i - 1) * 1.4f + 3.6f, k); y = MathUtils.lerp(y, BUNKER, k); f.stelle(z.x + x, z.z + y, 0, dt); } else { f.stelle(z.x + x, z.z + y, i == 0 ? 1.2f : i == 1 ? MathUtils.PI * .9f : -1.2f, dt); f.salut = i == (int) (uhr / 3) % 3 ? 2 : 0; }
            }
        }
    }
    private float flucht, marsch;

    /** Steht etwas Hartes zwischen mir und der Figur? Panzerglas bei Pompo, Eissäulen bei Frostina. */
    private String deckung(Figur f) {
        if (f.tyrann < 0) return null; Vector3 a = w.camera.cam.position; float[][] kasten = art == HUT ? GLAS : art == EIS ? SAEULE : null; if (kasten == null) return null;
        for (float[] k : kasten) { float kz = z.z + k[1], t = (kz - a.z) / (f.pos.z - a.z); if (t <= 0 || t >= 1) continue; float x = a.x + (f.pos.x - a.x) * t - z.x; if (Math.abs(x - k[0]) < k[2]) return art == HUT ? "Panzerglas! Warte auf den Salut" : "Eissäule getroffen"; }
        return null;
    }
    private static final float[][] GLAS = {{5, -4.1f, 1.5f}}, SAEULE = {{-5, 9, .55f}, {-.6f, 9.6f, .55f}, {4, 9, .55f}};

    private void getroffen(Figur f) {
        String d = deckung(f); if (d != null) { AudioSystem.playAt("treffer_glas", f.pos, 1); laerm(d); gezaehlt = WeaponSystem.get(w).schuesse; return; }
        gezaehlt = WeaponSystem.get(w).schuesse;
        if (f.tyrann < 0) { laerm("Das war nur die Wache. Sie ist jetzt wach"); return; }
        if (!f.echt) { f.dead = true; f.health = 0; f.vel.setZero(); AudioSystem.playAt("aufprall1", f.pos, .8f); laerm("Ein Doppelgänger aus Karton"); return; }
        f.dead = true; f.health = 0; f.vel.setZero(); f.salut = 0; erledigt++; haus.funken(f.pos, f.tyrann); AudioSystem.play(w, "erfolg", .8f); w.camera.shake(.25f);
        m.sys.sage(WER[f.tyrann], f.tyrann == HUT ? "Mein Hut! Er war noch nicht abbezahlt!" : f.tyrann == EIS ? "Ich schmelze nicht! Ich lege mich nur strategisch hin!" : "Eine runde Kugel! Ausgerechnet!");
        boolean alle = true; for (Figur q : ziele) if (q.echt && !q.dead) alle = false; if (alle) { fall = 0; w.toast(art == 3 ? "Alle drei erledigt" : "Volltreffer", 2.5f, m.targetColor); } else { flucht = 0; w.toast(erledigt == 1 ? "Noch zwei. Sie rennen zum Bunker!" : "Noch einer!", 2.2f, m.targetColor); }
    }
    private void laerm(String text) {
        if (versteckt > 0) return; alarm++; warnT = 2.5f; if (alarm >= 3) { m.scheitern("Zu laut. Jetzt sitzen alle im Bunker."); return; } versteckt = 6; flucht = 0; w.toast(text + ". Noch " + (alarm == 1 ? "zwei Fehler" : "ein Fehler") + " erlaubt.", 3.5f, m.targetColor); AudioSystem.play(w, "gong", .6f); uhr = art == HUT ? 0 : art == ECKE ? 3 : uhr;
    }

    // ---------------------------------------------------------------- Ablauf
    private void hinauf() {
        oben = true; sauber = w.wantedLevel == 0; WeaponSystem ws = WeaponSystem.get(w); if (!ws.hasWeapon(Weapon.SNIPER)) geliehen = true; ws.giveWeapon(Weapon.SNIPER, 20); ws.select(Weapon.SNIPER); ws.aimMode = true; gezaehlt = ws.schuesse; w.player.vel.setZero(); platz();
        w.player.yaw = w.camera.yaw = MathUtils.atan2(z.x - sitz.x, z.z - 3 - sitz.z); w.camera.pitch = MathUtils.atan2(HOCH + sitz.y - z.y, z.dst(sitz)); w.camera.snapTo(w); AudioSystem.play(w, "treppe", .8f); w.toast("Wischen zum Zielen, FEUER zum Schiessen. Das Fadenkreuz schaltet das Fernrohr um.", 5, m.targetColor);
    }
    private void platz() { w.player.pos.set(sitz.x, sitz.y + HOCH, sitz.z); w.player.vel.setZero(); w.player.onGround = true; }
    @Override boolean lauf(float dt) {
        uhr += dt; if (uhr % 8 >= 3) marsch += dt; if (versteckt > 0) versteckt -= dt; if (erledigt > 0) flucht += dt; stellen(dt); m.keinZiel(); m.targetColor.set(1, .85f, .1f, 1); WeaponSystem ws = WeaponSystem.get(w); var p = w.player;
        if (p.dead) { oben = false; return false; }
        if (!oben) {
            m.objective = "Steig auf den Hochsitz"; m.info = null; m.targetPillar = true; m.ziel(sitz.x, sitz.z, 2.2f);
            for (Figur f : ziele) if (!f.dead && f.pos.dst2(p.pos) < 24 * 24) { m.info = "Zu nah! Von hier siehst du nichts. Der Hochsitz ist markiert"; }
            if (p.vehicle == null && Vector3.dst2(p.pos.x, 0, p.pos.z, sitz.x, 0, sitz.z) < 2.8f * 2.8f) { p.claimAction("HINAUF"); if (w.controls.actionPressed) { w.controls.actionPressed = false; hinauf(); } } return false;
        }
        if (sauber && w.wantedLevel > 0) ch.blockcity.police.WantedSystem.clear(w); // Auftrag vom Amt, die Polizei schaut weg
        platz(); w.controls.moveX = w.controls.moveY = 0; w.controls.jump = false;
        if (fall >= 0) { fall += dt; haus.fall = Math.max(0, fall - .8f); if (fall - dt < 1.9f && fall >= 1.9f) { AudioSystem.playAt("explosion", z, .8f); haus.funken(v.set(z.x, z.y, z.z - 5), -1); } m.objective = "Schau, das Denkmal kippt"; m.info = null; return fall > 4.6f; }
        p.claimAction("HINUNTER"); if (w.controls.actionPressed) { w.controls.actionPressed = false; oben = false; runter(); return false; }
        if (ws.schuesse > gezaehlt) { // geschossen und nichts getroffen
            if ((warte += dt) > .12f) { warte = 0; gezaehlt = ws.schuesse; if (laut()) w.toast("Daneben. Der Salut war lauter.", 2, m.targetColor); else laerm("Daneben"); }
        } else warte = 0;
        if (ws.totalAmmo(Weapon.SNIPER) == 0) ws.giveWeapon(Weapon.SNIPER, 5);
        // Am Gipfel: Wer den Bunker erreicht, kommt später wieder heraus
        if (art == 3 && erledigt > 0 && flucht > 8.6f && versteckt <= 0) laerm("Der Rest sitzt im Bunker");
        m.objective = versteckt > 0 ? "Bleib ruhig, gleich kommen sie wieder heraus" : art == HUT ? ph() < 7 ? "Warte, bis Pompo zum Salut hervorkommt" : "Jetzt! Triff Pompo" : art == EIS ? glace() ? "Glace-Pause! Triff Frostina" : "Triff Frostina auf dem Schlitten" : art == ECKE ? uhr % 8 < 3 ? "Jetzt! Wer spielt mit dem Ball?" : "Warte, bis der echte Zack mit dem Ball spielt" : erledigt == 0 ? "Triff alle drei, einer nach dem anderen" : "Schnell, bevor sie im Bunker sind";
        m.info = "Fehler: " + alarm + " / 2"; return false;
    }
    private float warte; private boolean sauber;
    private void runter() { w.player.pos.set(sitz.x, sitz.y, sitz.z + 1.8f); w.player.vel.setZero(); WeaponSystem.get(w).aimMode = false; w.camera.snapTo(w); }
    @Override void ende() {
        m.info = null; if (oben) runter(); oben = false; if (geliehen) { geliehen = false; WeaponSystem.get(w).zurueckgeben(Weapon.SNIPER); } boolean gut = fall >= 0;
        for (Figur f : leute) f.removed = true; for (Figur f : ziele) if (!f.dead || !gut) f.removed = true; haus.liegen.clear(); if (gut) for (Figur f : ziele) if (f.echt) haus.liegen.add(f); else f.removed = true; leute.clear(); ziele.clear();
    }

    // ---------------------------------------------------------------- Bild
    @Override void zeichne(RenderContext ctx, MarkerRenderer mr) {
        if (z == null || z.dst2(ctx.cam.position) > 260 * 260) return; if (bilder == null) bauen(); if (glas == null) dinge();
        for (Figur f : ziele) {
            if (versteckt > 0 && !f.dead || f.instance == null || f.removed) continue; schmuck(ctx, f, f.tyrann, f.dead ? 2 : 8, uhr);
            if (ball(f) && !f.dead) { float s = MathUtils.sin(f.yaw), c = MathUtils.cos(f.yaw), h = Math.abs(MathUtils.sin(uhr * 5)) * .5f; ding(ctx, ball, f.pos.x + s * .75f - c * .3f, f.pos.y + 1.1f + h, f.pos.z + c * .75f + s * .3f, uhr * 200); }
            if (art == EIS) ding(ctx, schlitten, f.pos.x, f.pos.y - .42f, f.pos.z, f.yaw * MathUtils.radiansToDegrees);
            if (art == EIS && glace() && !f.dead) { float s = MathUtils.sin(f.yaw), c = MathUtils.cos(f.yaw); ding(ctx, eis, f.pos.x + s * .5f - c * .28f, f.pos.y + 1.55f, f.pos.z + c * .5f + s * .28f, 0); }
        }
        if (art == HUT) { ding(ctx, kanone, z.x - 5.4f, z.y, z.z + 1.6f, -35); if (laut() && takt > .55f) { mr.box(ctx, z.x - 6.6f, z.y + 1.4f, z.z + 3.3f, 0, .8f, .8f, .8f, m.targetColor); } ctx.batch.flush(); glas.transform.setToTranslation(z.x + 5, z.y, z.z - 4.1f); ctx.batch.render(glas, ctx.env); }
        if (art == EIS) for (float[] k : SAEULE) ding(ctx, saeule, z.x + k[0], z.y, z.z + k[1], k[0] * 20);
    }
    private static void ding(RenderContext ctx, ModelInstance i, float x, float y, float zz, float grad) { i.transform.setToTranslation(x, y, zz).rotate(Vector3.Y, grad); ctx.batch.render(i, ctx.env); ctx.batch.flush(); }
    private static ModelInstance glas, ball, schlitten, eis, kanone, saeule, turm;
    private static void dinge() {
        Bau b = new Bau(); b.q(0xbfe6f4, 0, 1.35f, 0, 3, 2.7f, .08f); glas = new ModelInstance(b.modell(Bau.glas(.3f)));
        b.kugel((x, y, q) -> Math.abs(y) < .3f ? 0xf4f4f0 : 0xff8a20, 0, 0, 0, .27f, 1, 10, 8, -1); ball = m(b);
        for (int s = -1; s <= 1; s += 2) b.q(0xd8e4ec, s * .5f, .08f, 0, .1f, .12f, 2.2f).q(0xd8e4ec, s * .5f, .26f, 1.1f, .1f, .4f, .12f).q(0x9ad8f0, s * .5f, .22f, 0, .08f, .24f, 1.4f); b.q(0x4a90c0, 0, .36f, 0, 1.2f, .1f, 1.8f).q(0xf4fbff, 0, .62f, -.85f, 1.2f, .5f, .12f).q(0xf0c030, 0, .9f, -.85f, 1.3f, .08f, .16f); schlitten = m(b);
        b.rohr(0xd8a050, 0, -.26f, 0, .02f, 0, .1f, 6).kugel((x, y, q) -> 0xff90b0, 0, .08f, 0, .13f, 1, 8, 6, -1).kugel((x, y, q) -> 0xf4f0d8, 0, .24f, 0, .1f, 1, 8, 6, -1); eis = m(b);
        for (int s = -1; s <= 1; s += 2) { b.q(0x6a4224, s * .6f, .5f, 0, .16f, 1, 1).q(0x6a4224, s * .6f, .5f, 0, .16f, .7f, 1.3f).q(0xe0b840, s * .69f, .5f, 0, .04f, .3f, .3f); } b.q(0x8a5a34, 0, .7f, -.3f, 1, .3f, 1.8f); b.ort(0, .95f, .1f, 0); b.q(0xe0b030, 0, .1f, .2f, .5f, .5f, 1.9f).q(0xb8882a, 0, .1f, 1.1f, .6f, .6f, .2f).q(0x20242a, 0, .1f, 1.21f, .34f, .34f, .02f); b.ort(); kanone = m(b);
        b.rohr(0xa8dcf4, 0, 0, 0, .75f, 1.2f, .5f, 7).rohr(0xc8f0ff, 0, 1.2f, 0, .5f, 2.6f, .34f, 7).rohr(0xe8fbff, 0, 2.6f, 0, .34f, 3.4f, 0, 7); saeule = m(b);
        int h = 0x7a5230, d = 0x5a3a22; for (int s = -1; s <= 1; s += 2) for (int k = -1; k <= 1; k += 2) b.q(h, s * 1.15f, HOCH / 2 + 1.1f, k * 1.15f, .2f, HOCH + 2.2f, .2f); for (int e = 0; e < 3; e++) for (int s = -1; s <= 1; s += 2) b.q(d, 0, 1.6f + e * 2.3f, s * 1.15f, 2.3f, .14f, .1f).q(d, s * 1.15f, 2.4f + e * 2.3f, 0, .1f, .14f, 2.3f);
        for (int i = 0; i < 6; i++) b.q(i % 2 == 0 ? h : Bau.heller(h, 1.12f), -1.05f + i * .42f, HOCH - .08f, 0, .4f, .12f, 2.6f); for (int s = -1; s <= 1; s += 2) b.q(h, s * 1.2f, HOCH + .45f, 0, .1f, .8f, 2.5f); b.q(h, 0, HOCH + .3f, -1.2f, 2.5f, .6f, .1f).q(h, 0, HOCH + .3f, 1.2f, 2.5f, .6f, .1f);
        for (int i = 0; i < 5; i++) for (int s = -1; s <= 1; s += 2) b.q(i % 2 == 0 ? 0x3f6a38 : 0x35592f, s * (1.5f - i * .32f), HOCH + 2.3f + i * .16f, 0, .4f, .18f, 3.1f); for (int i = 0; i < 17; i++) b.q(0xa8804c, 0, .3f + i * .44f, 1.42f, .8f, .08f, .08f); for (int s = -1; s <= 1; s += 2) b.q(h, s * .42f, HOCH / 2, 1.42f, .1f, HOCH, .1f); turm = m(b);
    }
    /** Der Hochsitz gehört zur Kulisse und steht, bis die Mission vorbei ist. */
    static void hochsitz(RenderContext ctx, Vector3 s, GameWorld w) { if (glas == null) dinge(); if (w.camera.firstPerson(w) && s.dst2(ctx.cam.position.x, s.y, ctx.cam.position.z) < 9) return; ding(ctx, turm, s.x, s.y, s.z, 0); }

    /** Selbstspieler: hinauf, warten bis das Ziel frei steht, dann ein echter Schuss mit nachgeführter Kamera. */
    @Override void probe(Controls c, float dt) {
        w.player.health = w.player.maxHealth; if (fall >= 0) return; if (!oben) { if (t > 1) { Schritte.hin(w, sitz.x, sitz.y, sitz.z + 1); c.actionPressed = true; } return; } if (versteckt > 0) return;
        for (Figur f : ziele) if (f.echt && !f.dead) { if (art == HUT && f.salut != 1 || art == ECKE && !ball(f) || deckung(f) != null) return; if (deckung(f) != null || uhr < 3) return;
            float dx = f.pos.x - sitz.x, dz = f.pos.z - sitz.z, dy = f.pos.y + 1.1f - (sitz.y + HOCH + 1.62f), l = (float) Math.sqrt(dx * dx + dz * dz); w.camera.yaw = MathUtils.atan2(dx, dz); w.camera.pitch = -MathUtils.atan2(dy, l) + (float) Math.atan(.12f * Math.tan(w.camera.cam.fieldOfView * .5f * MathUtils.degreesToRadians)); if (t % .5f < dt) c.fire = true; return; }
    }

    // ---------------------------------------------------------------- Danach
    /** Nach dem Schuss rennt die Garde los. Weg hier. */
    static final class Abgang extends Schritt {
        private final Residenz haus; private Array<Gangster> garde; private final Vector3 z = new Vector3(); private static final float WEIT = 150;
        Abgang(Residenz haus) { this.haus = haus; }
        @Override void start() {
            z.set(haus.z); garde = Activities.get(w).gangs.spawnWar(w, 0, z.x, z.z + 6, 5); for (int i = 0; i < garde.size; i++) { Gangster g = garde.get(i); g.anziehen(Aussehen.garde(w, haus.arten[i % haus.arten.length], i)); g.armed = i < 2; } AudioSystem.play(w, "gong", .8f); m.sys.sage(Person.ZOPF, "Treffer bestätigt! Und jetzt weg. Die Garde kann rechnen, woher der Schuss kam.");
        }
        @Override boolean lauf(float dt) { haus.fall = 6; float d = m.weit(z.x, z.z); m.objective = "Verschwinde"; m.info = "Noch " + Math.max(0, Math.round(WEIT - d)) + " m"; m.progress = MathUtils.clamp(d / WEIT, 0, 1); m.keinZiel(); return d >= WEIT; }
        @Override void ende() { m.info = null; m.progress = -1; if (garde != null) for (Gangster g : garde) g.removed = true; garde = null; for (Character f : haus.liegen) f.removed = true; haus.liegen.clear(); }
        @Override void probe(Controls c, float dt) { w.player.health = w.player.maxHealth; if (t > 2) { Vector3 p = Places.nearestWalkable(w.city, z.x + 120, z.z + 130, new Vector3()); Schritte.hin(w, p.x, w.groundHeight(p.x, p.z, w.city.boden(p.x, p.z) + 1), p.z); } }
    }
}
