package ch.blockcity.story;

import static ch.blockcity.story.Person.*;

import ch.blockcity.GameWorld;
import ch.blockcity.activities.Activities;
import ch.blockcity.activities.Gangster;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.combat.CombatUtil;
import ch.blockcity.combat.Weapon;
import ch.blockcity.combat.WeaponSystem;
import ch.blockcity.entity.Character;
import ch.blockcity.input.Controls;
import ch.blockcity.city.CityMap;
import ch.blockcity.missions.MarkerRenderer;
import ch.blockcity.missions.Places;
import ch.blockcity.npc.Aussehen;
import ch.blockcity.render.RenderContext;
import ch.blockcity.story.Schritte.*;
import ch.blockcity.weather.WeatherSystem;
import ch.blockcity.weltraum.Bau;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/** Drei frei erfundene Tyrannen mit eigenen Ländern: Pompo mit dem Hut, Frostina ohne Sommer, Zack ohne runde Ecken. Am Schluss treffen sich alle drei. */
public final class Tyrannen {
    private Tyrannen() { }
    static final int HUT = 0, EIS = 1, ECKE = 2;
    private static final Person[] WER = {POMPO, FROSTINA, ZACK};
    private static final int[] TUCH = {0x6a2a9a, 0x3a9ad0, 0x16181c}, ZIER = {0xf0c030, 0xf4fbff, 0xa8e020};
    private static final Color[] RAND = {new Color(1, .8f, .25f, 1), new Color(.55f, .9f, 1, 1), new Color(.68f, .95f, .2f, 1)};
    private static final float[][] LAND = {{3130, 640}, {4640, 2960}, {4260, 4470}, {2230, 5080}};
    private static final int STOCK = 8; // so viele Stockwerke hat der Hut

    /** Freie Wiese für ein sehr kleines Land: flach, ohne Bäume, Strassen und andere Plätze. Die nächste beim Wunschort gewinnt. */
    private static Vector3 land(GameWorld w, int nr) {
        CityMap m = w.city; int cx = CityMap.cellOf(LAND[nr][0]), cz = CityMap.cellOf(LAND[nr][1]); Vector3 best = null; float bd = 1e9f;
        for (int weit = 64; weit < 200 && best == null; weit += 66) for (int a = -weit; a <= weit; a++) for (int c = -weit; c <= weit; c++) {
            float d = a * a + c * c; if (d >= bd || cx + a < 6 || cz + c < 6 || cx + a > CityMap.SIZE - 7 || cz + c > CityMap.SIZE - 7) continue; boolean gut = true;
            for (int i = -2; i <= 2 && gut; i++) for (int j = -3; j <= 3 && gut; j++) { byte t = m.tile(cx + a + i, cz + c + j); gut = t == CityMap.GRASS || t == CityMap.BEACH || (Math.abs(i) == 2 || Math.abs(j) == 3) && (t == CityMap.SIDEWALK || t == CityMap.PLAZA); } if (!gut) continue;
            float x = CityMap.cellCenter(cx + a), z = CityMap.cellCenter(cz + c), t = 1e9f, h = -1e9f; for (int i = -2; i <= 2; i++) for (int j = -2; j <= 2; j++) { float y = m.boden(x + i * 6, z + j * 6); t = Math.min(t, y); h = Math.max(h, y); }
            if (h - t > .35f || t < -.2f || m.plaetze.stoert(ch.blockcity.city.Plaetze.platz("", x, z, 0, 0, 0, 11, 14), null) != null) continue; bd = d; best = new Vector3(x, 0, z);
        }
        if (System.getenv("BLOCKCITY_SCENARIO") != null) System.out.println("[STORY] Land " + nr + " " + best); return best != null ? best : Places.nearestWalkable(m, LAND[nr][0], LAND[nr][1], new Vector3());
    }

    static void alle(Array<StoryMission> a) {
        a.add(new StoryMission("e_hut", 11, false, "Der höchste Hut", ZOPF, 9000, "Generalissimus Pompo hat ein eigenes Land gegründet. Es ist vierzig Meter lang, Applaus ist Pflicht, und sein Hut hat acht Stockwerke.", "Pomponien ist wieder eine Wiese. Der Hut steht jetzt im Museum. In zwei Räumen.", (m, o) -> { Vector3 p = land(o.w, 0); Residenz k = new Residenz(m, p, HUT); m
                .s(new Tu(() -> { WeaponSystem.get(o.w).giveWeapon(Weapon.SMG, 240); o.w.player.armor = 100; }))
                .s(new Gehe(() -> p, 62, "Fahr nach Pomponien, gleich neben dem Flughafen").dazu(ZOPF, "Zopf, Amt für Weltfrieden, Schalter drei. Drei Grössenwahnsinnige haben eigene Länder gegründet. Der erste heisst Pompo.", ZOPF, "Er hat den Applaus zur Pflicht gemacht und die Schwerkraft verboten. Die Schwerkraft hält sich nicht daran."))
                .s(new Sammle(() -> { Array<Vector3> l = new Array<>(); for (int i = 0; i < 4; i++) l.add(Places.nearestWalkable(o.w.city, p.x + MathUtils.sin(i * 1.57f + .8f) * 40, p.z + MathUtils.cos(i * 1.57f + .8f) * 40, new Vector3())); return l; }, "Zieh bei seinen Lautsprechern den Stecker", 3.4f, -1, false, false).halt().dazu(POMPO, "BÜRGER! Heute ist mein Geburtstag! Wie gestern! Klatscht!", DU, "Es klatscht niemand.", POMPO, "Dann klatscht das Tonband!"))
                .s(new Tyrann(k, 4).halt())
                .s(new Rede(ZOPF, "Pompo ist weg. Seine zwölf Untertanen wollen wissen, ob sie die Hände jetzt herunternehmen dürfen.", DU, "Ja.", ZOPF, "Sie klatschen. Diesmal freiwillig.")); }).baum(0, -2));
        a.add(new StoryMission("e_eis", 11, false, "Sommer verboten", ZOPF, 14000, "Kaiserin Frostina von Tiefkühlistan hat den Sommer abgeschafft. Glace ist jetzt eine Waffe und Pullover sind eine Steuer.", "Der Sommer ist zurück. Die Badi hat Überstunden.", (m, o) -> { Vector3 p = land(o.w, 1); Residenz k = new Residenz(m, p, EIS); m
                .s(new Tu(() -> { WeaponSystem.get(o.w).giveWeapon(Weapon.SMG, 240); o.w.player.armor = 100; WeatherSystem.get(o.w).force(WeatherSystem.FOG); }))
                .s(new Gehe(() -> p, 46, "Fahr nach Tiefkühlistan, am Strand hinter Seeburg").dazu(ZOPF, "Nummer zwei: Kaiserin Frostina. Sie hat den Strand beschlagnahmt und lagert den Sommer im Kühlhaus. Ziehen Sie etwas an.", FROSTINA, "Wer schwitzt, zahlt Busse! Wer lächelt, auch! Lächeln erzeugt Wärme!"))
                .s(new Knack(() -> Places.nearestWalkable(o.w.city, p.x + 27, p.z + 12, new Vector3()), true, 2, 4, "das Schloss der Wetterkanone").halt())
                .s(new Tyrann(k, 4).halt().dazu(FROSTINA, "Meine Kanone! Sie haben auf SOMMER gestellt! Ich hatte nicht einmal eine Sonnenbrille!"))
                .s(new Tu(() -> WeatherSystem.get(o.w).force(WeatherSystem.SUNNY)))
                .s(new Rede(ZOPF, "Es taut! Im Kühlhaus lagen übrigens 4000 Portionen Glace.", DU, "Und jetzt?", ZOPF, "Jetzt sind es noch 3998. Eine ist für Sie.")); }).baum(1, -2, "e_hut"));
        a.add(new StoryMission("e_eck", 11, false, "Eckig ist Pflicht", ZOPF, 20000, "Oberst Zack von Zackistan verbietet alles, was rund ist: Räder, Bälle, Pizza. In dieser Stadt fiel es lange niemandem auf.", "Rund ist wieder erlaubt. Die Pizzeria weint vor Glück. Runde Tränen.", (m, o) -> { Vector3 p = land(o.w, 2); Residenz k = new Residenz(m, p, ECKE); m
                .s(new Tu(() -> { WeaponSystem.get(o.w).giveWeapon(Weapon.SMG, 240); o.w.player.armor = 100; }))
                .s(new Gehe(() -> p, 40, "Fahr nach Zackistan, unten am See bei Eisenau").dazu(ZOPF, "Nummer drei: Oberst Zack. Bei ihm ist alles Runde verboten. Sein Dienstwagen fährt deshalb nicht.", ZACK, "Achtung! Kurven sind Verrat! Es wird rechtwinklig marschiert!"))
                .s(new Wahl("zack", "Grenzkontrolle", "Halt! Eine Prüfungsfrage. Welche Form hat die Sonne?", "Viereckig, Herr Oberst!", "Vier Ecken, vier Freunde", "eckig", "Rund natürlich", "Wie eine Pizza", "rund"))
                .s(new Rede(ZACK, "Korrekt! Die halbe Wache bekommt frei!", DU, "Und die andere Hälfte?", ZACK, "Verhaftet Sie trotzdem.").falls(() -> m.sys.wahl("zack").equals("eckig")))
                .s(new Rede(ZACK, "RUND?! Er hat das R-Wort gesagt! WACHE!").falls(() -> !m.sys.wahl("zack").equals("eckig")))
                .s(new Tyrann(k, 6) { @Override int wachen() { return m.sys.wahl("zack").equals("eckig") ? 3 : 6; } }.halt())
                .s(new Rede(ZOPF, "Drei von drei! Der Frieden ist gerettet.", ZOPF, "Moment. Hier steht, die drei haben sich im Gefängnis kennengelernt. Und sind ausgebrochen. Zusammen.")); }).baum(2, -2, "e_eis"));
        a.add(new StoryMission("e_gipfel", 11, true, "Gipfel der Tyrannen", ZOPF, 60000, "Pompo, Frostina und Zack haben sich zusammengetan. Sie teilen gerade den Mond auf und streiten um die Rückseite.", "Alle drei sitzen im Heim für pensionierte Bösewichte. Sie regieren dort abwechselnd den Fernseher.", (m, o) -> { Vector3 p = land(o.w, 3); Residenz k = new Residenz(m, p, HUT, EIS, ECKE); m
                .s(new Tu(() -> { WeaponSystem.get(o.w).giveWeapon(Weapon.SMG, 360); WeaponSystem.get(o.w).giveWeapon(Weapon.SHOTGUN, 40); o.w.player.armor = 100; o.w.player.health = o.w.player.maxHealth; }))
                .s(new Gehe(() -> p, 48, "Fahr zum Gipfeltreffen bei Westfeld").dazu(ZOPF, "Alle drei an einem Tisch! Der Tisch ist viereckig, gefroren und hat einen Hut.", POMPO, "Der Mond gehört mir! Ich habe ihn zuerst gesehen!", FROSTINA, "Er ist kalt, also gehört er mir!", ZACK, "Er ist RUND! Er gehört verboten!"))
                .s(new Tyrann(k, 3).halt().dazu(POMPO, "Ein Gast! Hat er ein Geschenk?", DU, "Ja. Drei Fahrkarten ins Heim."))
                .s(new Tu(() -> { ch.blockcity.missions.Achievements.gib(o.w, "Schluss mit lustig"); ch.blockcity.politik.Politik.get(o.w).beliebter(10); }))
                .s(new Rede(ZOPF, "Weltfrieden! Um 16 Uhr 40! Zwanzig Minuten vor Feierabend!", DU, "Und der Mond?", ZOPF, "Bleibt rund, kalt und ohne Hut. Ich habe es ihm schriftlich gegeben.")); }).baum(3, -2, "e_eck"));
    }

    // ---------------------------------------------------------------- Kampf
    /** Residenz mit Denkmal, Leibgarde und einem, zwei oder drei Tyrannen. Sie werfen Dinge, die vorher am Boden angezeigt werden. */
    static class Tyrann extends Schritt {
        private final Residenz haus; private final int zahl; private final int[] arten;
        private Vector3 z; private final Array<Gangster> garde = new Array<>(); private final Gangster[] boss; private final float[] naechster; private final int[] satz;
        private final Array<float[]> wurf = new Array<>(); private final Array<float[]> teile = new Array<>(); private final int[] hut; private float fall = -1, uhr; private boolean steht;
        private final Vector3 v = new Vector3(); private final Matrix4 mat = new Matrix4();
        Tyrann(Residenz haus, int zahl) { this.haus = haus; this.zahl = zahl; arten = haus.arten; boss = new Gangster[arten.length]; naechster = new float[arten.length]; satz = new int[arten.length]; hut = new int[arten.length]; }
        int wachen() { return zahl; }
        @Override void start() { z = haus.z; fall = haus.fall = -1; steht = false; garde.clear(); wurf.clear(); teile.clear(); }
        private void aufstellen() {
            steht = true; int n = wachen(); Array<Gangster> l = Activities.get(w).gangs.spawnWar(w, 0, z.x, z.z, n + arten.length);
            for (int i = 0; i < l.size; i++) {
                Gangster g = l.get(i); if (i < arten.length) { boss[i] = g; int a = arten[i]; g.anziehen(Aussehen.tyrann(w, a)); g.maxHealth = g.health = arten.length > 1 ? 330 : 520 + a * 60; g.radius = .5f; float x = (i - (arten.length - 1) / 2f) * 5; g.pos.set(z.x + x, w.groundHeight(z.x + x, z.z - 4, z.y + 1), z.z - 4); naechster[i] = 3 + i * 1.4f; satz[i] = 0; hut[i] = STOCK; }
                else { int k = i - arten.length; g.anziehen(Aussehen.garde(w, arten[k % arten.length], k)); float x = (k - (n - 1) / 2f) * 3.4f; g.pos.set(z.x + x, w.groundHeight(z.x + x, z.z + 3, z.y + 1), z.z + 3); garde.add(g); }
                g.yaw = 0;
            }
            AudioSystem.play(w, "gong", .8f);
        }
        private void weg() { for (Gangster g : garde) g.removed = true; for (Gangster g : boss) if (g != null) g.removed = true; garde.clear(); java.util.Arrays.fill(boss, null); steht = false; }
        private static final String[][] SPRUCH = {{"Mein Hut! Er hat ein Stockwerk weniger!", "Hört auf zu schiessen! Ich habe noch keine Rede gehalten!"}, {"Mir wird warm! Das ist verboten!", "Ich schmelze nicht! Ich tropfe nur strategisch!"}, {"Kugeln sind rund! Das ist gegen das Gesetz!", "Meine Ecken! Jemand hat sie abgerundet!"}};
        @Override boolean lauf(float dt) {
            uhr += dt; bewegen(dt); if (fall >= 0) { fall += dt; haus.fall = fall; m.objective = arten.length > 1 ? "Alle drei sind besiegt" : "Schau, das Denkmal kippt"; m.info = null; m.progress = -1; m.keinZiel(); if (fall - dt < 1.1f && fall >= 1.1f) { AudioSystem.playAt("explosion", z, .8f); staub(z.x, z.y, z.z - 6, 26, 0xc8c0b0); } return fall > 4.4f; }
            if (!steht) { if (m.weit(z.x, z.z) > 52) { m.objective = arten.length > 1 ? "Geh zum Gipfeltreffen" : "Geh zum Palast von " + WER[arten[0]].name; m.ziel(z.x, z.z, 8); return false; } aufstellen(); }
            for (Gangster g : boss) if (g.removed && !g.dead) { weg(); return false; }
            // Niemand steht im Denkmal
            schieben(w.player); for (Gangster g : garde) schieben(g); int leben = 0; float hp = 0, max = 0; Gangster nah = null; float bd = 1e9f; m.extra.clear();
            for (int i = 0; i < boss.length; i++) {
                Gangster g = boss[i]; int a = arten[i]; max += g.maxHealth; schieben(g); if (a == HUT) { int s = MathUtils.ceil(Math.max(0, g.health) / g.maxHealth * STOCK); while (hut[i] > s) { hut[i]--; abfliegen(g, hut[i]); } }
                if (g.dead) { if (satz[i] < 9) { satz[i] = 9; staub(g.pos.x, g.pos.y + 1, g.pos.z, 30, ZIER[a]); AudioSystem.play(w, "erfolg", .8f); } continue; }
                leben++; hp += g.health; float d = g.pos.dst2(w.player.pos); if (d < bd) { bd = d; nah = g; } m.extra.add(g.pos); float q = g.health / g.maxHealth; if (satz[i] < 2 && q < (satz[i] == 0 ? .7f : .36f)) m.sys.sage(WER[a], SPRUCH[a][satz[i]++]);
                if (Vector3.dst(g.pos.x, 0, g.pos.z, z.x, 0, z.z) > 30) g.pos.lerp(v.set(z.x, g.pos.y, z.z), Math.min(1, dt)); // er verlässt sein Land nicht
                if ((naechster[i] -= dt) <= 0 && d < 45 * 45 && !w.player.dead) { naechster[i] = (q < .4f ? 2.6f : 3.8f) + (arten.length > 1 ? 2 : 0); int n = q < .4f ? 4 : 3; Vector3 p = w.player.pos; for (int k = 0; k < n; k++) { float w0 = k * MathUtils.PI2 / Math.max(1, n - 1) + uhr, r = k == 0 ? 0 : 4.6f; wurf.add(new float[]{p.x + w.player.vel.x * .5f + MathUtils.sin(w0) * r, 0, p.z + w.player.vel.z * .5f + MathUtils.cos(w0) * r, -k * .14f, a, 0}); } for (float[] f : wurf) if (f[3] <= 0) f[1] = w.groundHeight(f[0], f[2], p.y + 1); g.geste = 0; AudioSystem.playAt("schwung", g.pos, .8f); }
            }
            if (leben == 0) { fall = 0; wurf.clear(); for (Gangster g : garde) if (!g.dead) g.removed = true; m.extra.clear(); return false; }
            m.progress = hp / max; m.objective = arten.length > 1 ? "Besieg alle drei Tyrannen" : "Besieg " + WER[arten[0]].name; m.info = "Weich den Kreisen aus"; m.targetPillar = false; m.targetColor.set(1, .35f, .25f, 1); m.ziel(nah.pos.x, nah.pos.y + (arten.length == 1 && arten[0] == HUT ? hut[0] * .2f : .5f), nah.pos.z, 1); return false;
        }
        private void schieben(Character c) { if (c == null || c.dead || c.vehicle != null) return; float dx = c.pos.x - z.x, dz = c.pos.z - (z.z - 9); if (Math.abs(dx) > 2.1f || Math.abs(dz) > 2.1f) return; if (Math.abs(dx) > Math.abs(dz)) c.pos.x = z.x + Math.signum(dx) * 2.1f; else c.pos.z = z.z - 9 + (dz < 0 ? -2.1f : 2.1f); }
        private void bewegen(float dt) {
            for (int i = wurf.size - 1; i >= 0; i--) { float[] f = wurf.get(i); f[3] += dt; if (f[3] >= DAUER && f[5] == 0) { f[5] = 1; staub(f[0], f[1] + .3f, f[2], 9, f[4] == HUT ? -1 : f[4] == EIS ? 0xd8f4ff : 0xa8e020); AudioSystem.playAt(f[4] == EIS ? "treffer_glas" : "aufprall1", v.set(f[0], f[1], f[2]), .7f); var p = w.player; float d = Places.dist2d(p.pos, f[0], f[2]); if (d < RADIUS && Math.abs(p.pos.y - f[1]) < 3 && !p.dead) { if (p.vehicle != null) CombatUtil.applyDamage(w, p.vehicle, 30, null); else { p.damage(arten.length > 1 ? 13 : 18, null); p.vel.y = 4; } } } if (f[3] > DAUER + 1.1f) wurf.removeIndex(i); }
            for (int i = teile.size - 1; i >= 0; i--) { float[] f = teile.get(i); f[6] -= dt; f[4] -= 11 * dt; f[0] += f[3] * dt; f[1] += f[4] * dt; f[2] += f[5] * dt; f[9] += dt * 6; float b = z.y + .06f; if (f[1] < b) { f[1] = b; f[4] *= -.3f; f[3] *= .6f; f[5] *= .6f; } if (f[6] <= 0) teile.removeIndex(i); }
        }
        /** Teilchen: Ort, Tempo, Zeit, Grösse, Farbe, Drehung. Farbe unter null heisst buntes Konfetti. */
        private void staub(float x, float y, float q, int n, int f) { for (int i = 0; i < n && teile.size < 120; i++) { float a = MathUtils.random(MathUtils.PI2), s = MathUtils.random(1.5f, 5); teile.add(new float[]{x, y, q, MathUtils.sin(a) * s, MathUtils.random(3f, 7f), MathUtils.cos(a) * s, MathUtils.random(1.2f, 2.6f), MathUtils.random(.1f, .24f), f < 0 ? BUNT[i % BUNT.length] : f, MathUtils.random(6f), 0}); } }
        private void abfliegen(Gangster g, int stock) { float a = MathUtils.random(MathUtils.PI2); teile.add(new float[]{g.pos.x, g.pos.y + 2.3f + stock * .24f, g.pos.z, MathUtils.sin(a) * 3, 6, MathUtils.cos(a) * 3, 5, 1, stock % 2 == 0 ? TUCH[0] : ZIER[0], 0, 1}); staub(g.pos.x, g.pos.y + 2.6f, g.pos.z, 8, -1); AudioSystem.playAt("schwung", g.pos, .8f); }
        @Override void ende() { m.info = null; m.progress = -1; m.extra.clear(); if (m.state != ch.blockcity.missions.Mission.State.RUNNING || fall < 0) weg(); }
        @Override void probe(Controls c, float dt) { w.player.health = w.player.maxHealth; if (!steht && fall < 0) { if (t > 1) { Schritte.hin(w, z.x + 5, 0, z.z + 11); w.player.yaw = w.camera.yaw = MathUtils.PI + .28f; } return; } if (fall < 0 && t % .8f < dt) { for (Gangster g : garde) if (!g.dead) { CombatUtil.applyDamage(w, g, 60, w.player); return; } for (Gangster g : boss) if (!g.dead) { CombatUtil.applyDamage(w, g, 45, w.player); return; } } }

        // ------------------------------------------------------------ Bild
        @Override void zeichne(RenderContext ctx, MarkerRenderer mr) {
            if (z == null || z.dst2(ctx.cam.position) > 260 * 260) return; if (bilder == null) bauen();
            if (steht) for (int i = 0; i < boss.length; i++) { Gangster g = boss[i]; if (g == null || g.instance == null || g.removed) continue; schmuck(ctx, g, arten[i], hut[i]); }
            for (float[] f : wurf) { if (f[3] < 0) continue; int art = (int) f[4]; float q = Math.min(1, f[3] / DAUER), y = f[1] + .05f;
                if (f[3] < DAUER) { if (art == ECKE) { quadrat.transform.setToTranslation(f[0], y, f[2]).scale(RADIUS, 1, RADIUS); ctx.batch.render(quadrat, ctx.env); quadrat.transform.setToTranslation(f[0], y, f[2]).scale(RADIUS * q, 1, RADIUS * q); ctx.batch.render(quadrat, ctx.env); ctx.batch.flush(); } else { mr.groundRing(ctx, f[0], y, f[2], RADIUS, RAND[art]); mr.groundRing(ctx, f[0], y, f[2], Math.max(.2f, RADIUS * q), RAND[art]); } }
                if (art == EIS) { if (f[3] < DAUER) continue; float h = f[3] - DAUER, s = h < .12f ? h / .12f : Math.max(.01f, 1 - Math.max(0, h - .6f) * 2); wurfding[EIS].transform.setToTranslation(f[0], f[1], f[2]).scale(1, s, 1); }
                else { float h = f[3] - DAUER; if (h > .5f) continue; float s = h < 0 ? 1 : 1 - h * 2; wurfding[art].transform.setToTranslation(f[0], f[1] + (h < 0 ? 18 * (1 - q * q) : 0) + .6f * s, f[2]).rotate(Vector3.Y, uhr * 200).rotate(Vector3.X, h < 0 && art == HUT ? uhr * 260 : 0).scale(s, s, s); }
                ctx.batch.render(wurfding[art], ctx.env); ctx.batch.flush(); }
            for (float[] f : teile) { if (f[10] == 1) { hutteil[(int) f[8] == TUCH[0] ? 0 : 1].transform.setToTranslation(f[0], f[1], f[2]).rotate(Vector3.X, f[9] * 40).rotate(Vector3.Y, f[9] * 30); ctx.batch.render(hutteil[(int) f[8] == TUCH[0] ? 0 : 1], ctx.env); ctx.batch.flush(); } else { int c = (int) f[8]; farbe.set((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, 1); mr.box(ctx, f[0], f[1], f[2], f[9], f[7], f[7] * .5f, f[7], farbe); } }
        }
        private final Color farbe = new Color();
        /** Hut, Krone und Würfel hängen am Kopfknochen, Schultern und Umhang am Rumpf. */
        private void schmuck(RenderContext ctx, Gangster g, int a, int stock) {
            Node kopf = g.instance.getNode("head", true), rumpf = g.instance.getNode("torso", true); if (kopf == null || rumpf == null) return;
            mat.set(g.instance.transform).mul(rumpf.globalTransform); schulter[a].transform.set(mat); ctx.batch.render(schulter[a], ctx.env); umhang[a].transform.set(mat).translate(0, .46f, -.24f).rotate(Vector3.X, 9 + Math.min(34, (float) Math.hypot(g.vel.x, g.vel.z) * 7) + 3 * MathUtils.sin(uhr * 3)); ctx.batch.render(umhang[a], ctx.env); ctx.batch.flush();
            mat.set(g.instance.transform).mul(kopf.globalTransform);
            if (a == HUT) { bilder[HUT].transform.set(mat); ctx.batch.render(bilder[HUT], ctx.env); ctx.batch.flush(); for (int i = 0; i < stock; i++) { ModelInstance h = hutteil[i % 2]; float w0 = MathUtils.sin(uhr * 2.2f - i * .35f) * i * .012f; h.transform.set(mat).translate(w0, .55f + i * .2f, 0).rotate(Vector3.Z, -w0 * 60); ctx.batch.render(h, ctx.env); ctx.batch.flush(); } if (stock > 0 && !g.dead) { float w0 = MathUtils.sin(uhr * 2.2f - stock * .35f) * stock * .012f; feder.transform.set(mat).translate(w0, .55f + stock * .2f - .08f, 0).rotate(Vector3.Z, -w0 * 60 + 8 * MathUtils.sin(uhr * 5)); ctx.batch.render(feder, ctx.env); ctx.batch.flush(); } }
            else { bilder[a].transform.set(mat); ctx.batch.render(bilder[a], ctx.env); ctx.batch.flush(); if (!g.dead) for (int i = 0; i < 4; i++) { float q = (uhr * .35f + i * .25f) % 1; if (a == EIS) { float r = 1.25f, b = q * MathUtils.PI2; v.set(MathUtils.sin(b) * r, 1.2f + .35f * MathUtils.sin(uhr * 2 + i * 1.7f), MathUtils.cos(b) * r); } else { float s = q * 4, k = (s % 1) * 2 - 1; int e = (int) s; float r = 1.2f; v.set(e == 0 ? k * r : e == 1 ? r : e == 2 ? -k * r : -r, 1.3f, e == 0 ? -r : e == 1 ? k * r : e == 2 ? r : -k * r); } trabant[a].transform.setToTranslation(g.pos).translate(v).rotate(Vector3.Y, a == EIS ? uhr * 90 : 0); ctx.batch.render(trabant[a], ctx.env); ctx.batch.flush(); } }
        }
    }
    /** Die Residenz steht vom ersten Schritt an auf ihrem Platz und bleibt bis zum Schluss der Mission. */
    static final class Residenz {
        final Vector3 z; final int[] arten; float fall = -1;
        Residenz(StoryMission m, Vector3 p, int... arten) { this.arten = arten; GameWorld w = m.welt(); z = new Vector3(p); z.y = w.groundHeight(z.x, z.z, w.city.boden(z.x, z.z) + 1); m.kulisse = this::zeichne; }
        private void zeichne(RenderContext ctx) {
            if (z.dst2(ctx.cam.position) > 330 * 330 || !ctx.cam.frustum.sphereInFrustum(z, 26)) return; if (bilder == null) bauen(); int a = arten.length > 1 ? 3 : arten[0];
            platz[a].transform.setToTranslation(z); ctx.batch.render(platz[a], ctx.env); ctx.batch.flush();
            for (int i = 0; i < arten.length; i++) { // Denkmal, am Schluss kippt es nach vorn und federt kurz nach
                float k = fall < 0 ? 0 : fall < 1.1f ? fall * fall / 1.21f : 1 - .06f * Math.abs(MathUtils.sin((fall - 1.1f) * 7)) * Math.max(0, 1 - (fall - 1.1f)); denkmal[arten[i]].transform.setToTranslation(z.x + (i - (arten.length - 1) / 2f) * (arten.length > 1 ? 3.6f : 0), z.y + 1.5f, z.z - 9 + .7f).rotate(Vector3.X, 84 * k).translate(0, 0, -.7f); if (arten.length > 1) denkmal[arten[i]].transform.scale(.75f, .75f, .75f); ctx.batch.render(denkmal[arten[i]], ctx.env); ctx.batch.flush();
            }
        }
    }
    private static final float DAUER = 1.35f, RADIUS = 2.1f;
    private static final int[] BUNT = {0xf04868, 0xffd040, 0x50b0f0, 0x60d070, 0xc060e0};
    private static ModelInstance[] bilder; private static ModelInstance feder, quadrat; private static final ModelInstance[] hutteil = new ModelInstance[2], schulter = new ModelInstance[3], umhang = new ModelInstance[3], trabant = new ModelInstance[3], wurfding = new ModelInstance[3], denkmal = new ModelInstance[3], platz = new ModelInstance[4];
    private static ModelInstance m(Bau b) { return new ModelInstance(b.modell(Bau.matt())); }

    /** Zeichen des Landes: Hut, Schneeflocke, Quadrat. s ist die Richtung, in die es zeigt. */
    private static void zeichen(Bau b, int a, float x, float y, float z, float g, int s) {
        int c = ZIER[a]; if (a == HUT) { b.q(c, x, y - g * .3f, z, g * 1.3f, g * .16f, .05f); for (int i = 0; i < 4; i++) b.q(c, x, y - g * .12f + i * g * .22f, z, g * (.8f - i * .06f), g * .16f, .05f); } else if (a == EIS) { b.q(c, x, y, z, g * .14f, g * 1.3f, .05f).q(c, x, y, z, g * 1.3f, g * .14f, .05f); for (int i = -1; i <= 1; i += 2) for (int j = -1; j <= 1; j += 2) b.q(c, x + i * g * .3f, y + j * g * .3f, z, g * .24f, g * .24f, .05f).q(c, x + i * g * .5f, y, z, g * .1f, g * .4f, .05f).q(c, x, y + i * g * .5f, z, g * .4f, g * .1f, .05f); }
        else b.q(c, x, y, z, g * 1.1f, g * 1.1f, .05f).q(TUCH[a], x, y, z + s * .012f, g * .72f, g * .72f, .05f).q(c, x, y, z + s * .024f, g * .36f, g * .36f, .05f);
    }
    /** Der Kopfschmuck, Nullpunkt ist der Halsansatz wie beim Kopfknochen. */
    private static void kopfschmuck(Bau b, int a, float y0, boolean gold) {
        int g = gold ? 0xe8b830 : -1; if (a == HUT) { b.q(gold ? g : TUCH[0], 0, y0 + .47f, .0f, .62f, .1f, .62f).q(gold ? g : 0x181020, 0, y0 + .44f, .32f, .56f, .05f, .26f).q(ZIER[0], 0, y0 + .5f, .32f, .2f, .16f, .05f); }
        else if (a == EIS) { for (int i = 0; i < 10; i++) { float w = i * MathUtils.PI2 / 10, h = .26f + (i % 2) * .2f + (i == 0 ? .16f : 0); b.rohr(gold ? g : i % 2 == 0 ? 0xc8f0ff : 0x90d8f8, MathUtils.sin(w) * .24f, y0 + .4f, MathUtils.cos(w) * .24f, .075f, y0 + .4f + h, 0, 5); } b.rohr(gold ? g : 0xf4fbff, 0, y0 + .36f, 0, .3f, y0 + .44f, .3f, 12); }
        else { b.q(gold ? g : 0x16181c, 0, y0 + .52f, 0, .66f, .12f, .66f).q(gold ? g : 0xa8e020, 0, y0 + .62f, 0, .5f, .1f, .5f).q(gold ? g : 0x16181c, 0, y0 + .72f, 0, .34f, .12f, .34f).q(gold ? g : 0xa8e020, 0, y0 + .82f, 0, .16f, .1f, .16f); }
    }
    private static void bauen() {
        Bau b = new Bau(); bilder = new ModelInstance[3]; for (int a = 0; a < 3; a++) { kopfschmuck(b, a, 0, false); bilder[a] = m(b); }
        for (int i = 0; i < 2; i++) { int f = i == 0 ? TUCH[0] : ZIER[0]; b.q(f, 0, .1f, 0, .52f, .19f, .52f).q(i == 0 ? 0x8a48c0 : 0xffe070, 0, .1f, 0, .54f, .05f, .54f); hutteil[i] = m(b); }
        b.q(0xf04868, 0, .3f, 0, .1f, .6f, .1f).q(0xffa0b8, .06f, .5f, 0, .16f, .3f, .06f).q(0xffd040, 0, .04f, 0, .24f, .08f, .24f); feder = m(b);
        // Schultern, Orden, Schärpe. Nullpunkt ist der Rumpfknochen
        for (int s = -1; s <= 1; s += 2) { b.q(ZIER[0], s * .37f, .52f, 0, .3f, .09f, .36f); for (int i = 0; i < 4; i++) b.q(0xd8a020, s * .5f, .42f, -.13f + i * .088f, .05f, .16f, .05f); } for (int i = 0; i < 12; i++) b.q(BUNT[i % 5], -.2f + i % 4 * .075f, .34f - i / 4 * .085f, .19f, .055f, .06f, .03f); for (int i = 0; i < 7; i++) b.q(0xd02838, .22f - i * .07f, .46f - i * .1f, .175f, .11f, .12f, .02f); schulter[0] = m(b);
        for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 4; i++) b.rohr(i % 2 == 0 ? 0xc8f0ff : 0x90d8f8, s * (.28f + i * .06f), .48f, -.08f + i % 2 * .14f, .06f, .8f - i * .07f, 0, 5); b.q(0xf4fbff, 0, .47f, 0, .62f, .12f, .4f).q(0x60c8f0, 0, .4f, .2f, .12f, .14f, .05f); schulter[1] = m(b);
        for (int s = -1; s <= 1; s += 2) b.q(0x16181c, s * .42f, .5f, 0, .34f, .3f, .42f).q(0xa8e020, s * .42f, .66f, 0, .36f, .04f, .44f).q(0xa8e020, s * .595f, .5f, 0, .02f, .14f, .18f); zeichen(b, ECKE, 0, .26f, .19f, .2f, 1); schulter[2] = m(b);
        for (int a = 0; a < 3; a++) { int f = a == 0 ? 0xb01830 : a == 1 ? 0xe8f6ff : 0x24282e; for (int i = 0; i < 6; i++) { float br = .56f + i * .06f; b.q(i % 2 == 0 ? f : Bau.heller(f, .88f), 0, -.1f - i * .2f, 0, br, .21f, .05f); } if (a == 1) for (int i = -2; i <= 2; i++) b.rohr(0x90d8f8, i * .18f, -1.5f, 0, 0, -1.18f, .07f, 5); else b.q(ZIER[a], 0, -1.2f, 0, .9f, .06f, .06f); zeichen(b, a, 0, -.55f, -.04f, .34f, -1); umhang[a] = m(b); }
        trabant[1] = m(b.rohr(0xc8f0ff, 0, -.2f, 0, 0, 0, .09f, 5).rohr(0x90d8f8, 0, 0, 0, .09f, .22f, 0, 5)); trabant[2] = m(b.q(0xa8e020, 0, 0, 0, .3f, .3f, .3f).q(0x16181c, 0, 0, 0, .31f, .2f, .2f).q(0x16181c, 0, 0, 0, .2f, .31f, .2f).q(0x16181c, 0, 0, 0, .2f, .2f, .31f));
        // Was sie werfen: Konfettibombe, Eiszapfen, Würfel
        b.kugel((x, y, q) -> MathUtils.sin(x * 9) * MathUtils.sin(q * 9) > 0 ? 0xf04868 : 0xffd040, 0, 0, 0, .62f, 1, 10, 8, -1).q(0x20242a, 0, .66f, 0, .2f, .16f, .2f).q(0xff8020, 0, .8f, 0, .08f, .2f, .08f); wurfding[0] = m(b); java.util.Random r = new java.util.Random(4); for (int i = 0; i < 9; i++) { float w = i * 2.4f, d = i == 0 ? 0 : .5f + r.nextFloat() * 1.2f; b.rohr(i % 2 == 0 ? 0xc8f0ff : 0x90d8f8, MathUtils.sin(w) * d, 0, MathUtils.cos(w) * d, .24f, i == 0 ? 2.6f : 1 + r.nextFloat(), 0, 5); } wurfding[1] = m(b);
        b.q(0x24282e, 0, .5f, 0, 1.9f, 1.9f, 1.9f); for (int s = -1; s <= 1; s += 2) { zeichen(b, ECKE, 0, .5f, s * .96f, 1.2f, s); for (int k = -1; k <= 1; k += 2) b.q(0xa8e020, s * .92f, .5f, k * .92f, .14f, 1.94f, .14f); } wurfding[2] = m(b); for (int s = -1; s <= 1; s += 2) b.q(0xc8ff30, s * .95f, 0, 0, .1f, .03f, 2).q(0xc8ff30, 0, 0, s * .95f, 2, .03f, .1f); quadrat = m(b);
        // Denkmäler aus Gold: Figur mit erhobenem Arm und passendem Kopf
        for (int a = 0; a < 3; a++) { int g = 0xe8b830, d = 0xc89420; for (int s = -1; s <= 1; s += 2) b.q(d, s * .36f, .75f, 0, .56f, 1.5f, .62f).q(g, s * .36f, .16f, .14f, .6f, .32f, .9f); b.q(g, 0, 2.25f, 0, 1.4f, 1.6f, .8f).q(d, 0, 1.52f, 0, 1.44f, .18f, .84f).q(g, -.95f, 2.2f, 0, .44f, 1.5f, .5f).q(g, .95f, 3.3f, 0, .44f, 1.7f, .5f).q(d, .95f, 4.28f, .1f, .46f, .3f, .6f).q(g, 0, 3.5f, 0, .95f, .95f, .95f); for (int s = -1; s <= 1; s += 2) b.q(0x7a5a10, s * .22f, 3.6f, .48f, .16f, .14f, .03f); b.q(0x7a5a10, 0, 3.28f, .48f, a == HUT ? .7f : .4f, .1f, .06f);
            if (a == HUT) for (int i = 0; i < 6; i++) b.q(i % 2 == 0 ? d : g, 0, 4.08f + i * .32f, 0, i == 0 ? 1.4f : 1.1f, .3f, i == 0 ? 1.4f : 1.1f); else if (a == EIS) for (int i = 0; i < 9; i++) b.rohr(i % 2 == 0 ? g : d, MathUtils.sin(i * .698f) * .42f, 3.9f, MathUtils.cos(i * .698f) * .42f, .14f, 4.5f + i % 2 * .3f, 0, 5); else for (int i = 0; i < 4; i++) b.q(i % 2 == 0 ? d : g, 0, 4.1f + i * .22f, 0, 1.3f - i * .32f, .22f, 1.3f - i * .32f); zeichen(b, a, 0, 2.4f, .42f, .6f, 1); denkmal[a] = m(b); }
        // Residenz: Teppich, Sockel, Fahnen, Rednerpult, Absperrung. Beim Gipfel steht der Mond zur Teilung bereit
        for (int a = 0; a < 4; a++) {
            int t = a == 3 ? 0x3a3e48 : TUCH[a], zi = a == 3 ? 0xf0c030 : ZIER[a], mar = 0xe4e0d8; b.q(a == 1 ? 0xb8e4f8 : a == 2 ? 0x2a2e36 : a == 3 ? 0x5a5e68 : 0xb01830, 0, .02f, 4, 4, .06f, 20).q(zi, 2.05f, .025f, 4, .14f, .07f, 20).q(zi, -2.05f, .025f, 4, .14f, .07f, 20);
            float br = a == 3 ? 11.4f : 3.8f; b.q(0xc8c4ba, 0, .25f, -9, br, .5f, 3.8f).q(mar, 0, .75f, -9, br - .6f, .5f, 3.2f).q(0xc8c4ba, 0, 1.25f, -9, br - 1.1f, .5f, 2.7f).q(zi, 0, .75f, -7.38f, Math.min(br - 1.2f, 3), .3f, .04f);
            for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 3; i++) { float x = s * 8.5f, q = -8 + i * 9f; int k = a == 3 ? (i + (s > 0 ? 1 : 0)) % 3 : a; b.rohr(0x9aa2aa, x, 0, q, .1f, 7, .07f, 8).q(zi, x, 7.1f, q, .26f, .26f, .26f).q(TUCH[k], x - s * .85f, 5.4f, q, 1.6f, 2.8f, .06f).q(ZIER[k], x - s * .85f, 3.95f, q, 1.6f, .14f, .08f); zeichen(b, k, x - s * .85f, 5.6f, q + .03f, .9f, 1); zeichen(b, k, x - s * .85f, 5.6f, q - .03f, .9f, -1); b.q(0xc8c4ba, x, .2f, q, .8f, .4f, .8f); }
            for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 5; i++) { b.rohr(0xe0b840, s * 2.7f, 0, 1.5f + i * 2.8f, .07f, 1, .05f, 6).q(0xe0b840, s * 2.7f, 1.04f, 1.5f + i * 2.8f, .16f, .12f, .16f); if (i < 4) b.q(0xa01828, s * 2.7f, .82f, 2.9f + i * 2.8f, .05f, .07f, 2.7f); }
            b.q(0x7a4a28, 5, .6f, -5, 1.1f, 1.2f, .6f).q(0x8a5a34, 5, 1.24f, -4.96f, 1.3f, .1f, .8f).rohr(0x20242a, 5, 1.25f, -4.8f, .02f, 1.7f, .02f, 5).q(0x20242a, 5, 1.74f, -4.76f, .09f, .12f, .09f); if (a < 3) zeichen(b, a, 5, .7f, -4.68f, .5f, 1);
            if (a == 0) { for (int s = -1; s <= 1; s += 2) b.q(0x20242a, s * 6, 1.1f, 4, 1, 2.2f, .9f).rohr(0x4a5058, s * 6, 2.2f, 4, .1f, 2.6f, .1f, 6).q(0x3a4048, s * 6, 1.6f, 4.47f, .6f, .6f, .04f).q(0x3a4048, s * 6, .7f, 4.47f, .8f, .8f, .04f); for (int i = 0; i < 5; i++) b.q(BUNT[i], -5.4f + i * .5f, .25f + (i % 2) * .3f, -5, .5f, .5f + (i % 2) * .3f, .5f).q(0xf4f4f4, -5.4f + i * .5f, .25f + (i % 2) * .3f, -5, .1f, .52f + (i % 2) * .3f, .52f); }
            if (a == 1) { b.rohr(0x6a7078, -5.4f, 0, -4, .9f, .7f, .7f, 10).q(0x4a90c0, -5.4f, 1.1f, -4, .9f, .9f, .9f); for (int i = 0; i < 6; i++) b.q(i % 2 == 0 ? 0x4a90c0 : 0xc8f0ff, -5.4f, 1.4f + i * .3f, -3.6f + i * .28f, .7f, .7f, .5f); for (int i = 0; i < 14; i++) { float w = i * .9f, d = 5.6f + i % 3; b.rohr(i % 2 == 0 ? 0xc8f0ff : 0x90d8f8, MathUtils.sin(w) * d, 0, MathUtils.cos(w) * d + (i % 2) * 3, .3f, .7f + i % 4 * .35f, 0, 5); } }
            if (a == 2) for (int i = 0; i < 4; i++) for (int k = 0; k <= i % 3; k++) b.q((i + k) % 2 == 0 ? 0x2a2e36 : 0xa8e020, -6 + i % 2 * 1.5f, .6f + k * 1.2f, -4 + i / 2 * 9, 1.2f, 1.2f, 1.2f);
            if (a == 3) { b.q(0x8a5a34, -5, .85f, -4, 2.6f, .12f, 2.6f).q(0x6a4224, -5, .42f, -4, .5f, .84f, .5f).kugel((x, y, q) -> MathUtils.sin(x * 7 + y * 5) * MathUtils.cos(q * 6) > .45f ? 0xb8b4a8 : 0xe8e4d4, -5, 1.7f, -4, .8f, 1, 12, 9, -1).q(0xd02838, -5, 1.7f, -4, 1.64f, .03f, .1f).q(0xd02838, -5, 1.7f, -4, .1f, .03f, 1.64f); }
            platz[a] = m(b); }
    }
}
