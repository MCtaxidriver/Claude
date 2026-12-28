package ch.blockcity.spass;

import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.city.CityMap;
import ch.blockcity.city.Mobiliar;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Character;
import ch.blockcity.entity.Player;
import ch.blockcity.input.TouchControls;
import ch.blockcity.missions.Achievements;
import ch.blockcity.missions.Places;
import ch.blockcity.netz.Mitspieler;
import ch.blockcity.netz.Netz;
import ch.blockcity.npc.NpcNav;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.ui.Hud;
import ch.blockcity.world.LoseSachen;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/**
 * Versteckis: Wer sich versteckt, wird zur Bank, zum Blumenkübel oder zum Hydranten. Sie sehen genau gleich aus wie die echten.
 * Mit Freunden sucht einer nach dem anderen. Allein suche ich zuerst sechs lebendige Möbel, danach verstecke ich mich vor drei Suchern.
 */
public final class Versteckis implements GameSystem, Hud.Overlay {
    private static final Color GOLD = new Color(1, .85f, .3f, 1), GRUEN = new Color(.45f, 1, .6f, 1), ROT = new Color(1, .5f, .4f, 1), WEISS = Color.WHITE; private static final int[] ARTEN = {Mobiliar.BANK, Mobiliar.KUEBEL, Mobiliar.HYDRANT}; private static final String[] ART = {"BANK", "KÜBEL", "HYDRANT"};
    private static final int AUS = 0, SUCHEN = 1, VERSTECKT = 2, ZU_MEHRT = 3; private static final float KREIS = 46, ANZAHL = 6;
    /** Ein lebendiges Möbel des Computers. */
    static final class Ding { int art, f; final Vector3 p = new Vector3(); float dreh, kicher, huepf; boolean da = true; }
    static final class Sucher extends Character { float warte, zx, zz, blick; final NpcNav nav = new NpcNav(); Sucher(GameWorld w, int i) { initModel(w, new Color(i == 0 ? .9f : .2f, i == 1 ? .75f : .35f, i == 2 ? .9f : .25f, 1), new Color(.2f, .22f, .3f, 1), null); maxHealth = health = 500; } @Override public void damage(float m, Actor q) { } }
    private final GameWorld w; private int phase, art, sucherNr, runde, gefunden, letzteZahl; private float zeit, vorlauf, verdacht, tippPause, netzT, klangT, dreh, ruhig; private final Vector3 mitte = new Vector3(), v = new Vector3(), alt = new Vector3(); private final float[] aus = new float[4]; private final Array<Ding> dinge = new Array<>(); private final Array<Sucher> sucher = new Array<>(); private final com.badlogic.gdx.utils.IntMap<ModelInstance> bild = new com.badlogic.gdx.utils.IntMap<>(); private final Array<Integer> reihe = new Array<>(); private boolean ichWeg, wechsel; private String rest = ""; private TouchControls.TouchButton bWechsel;

    public static Versteckis get(GameWorld w) { return w.system(Versteckis.class); }
    public Versteckis(GameWorld w) { this.w = w; }
    public static void install(ch.blockcity.GameScreen s) { s.hud.overlays.add(get(s.world)); }
    public boolean laeuft() { return phase != AUS; }
    private int ich() { return Netz.inst == null ? 0 : Netz.inst.ich; }
    private boolean binSucher() { return phase == SUCHEN || phase == ZU_MEHRT && (sucherNr == ich() || ichWeg); }
    /** Bin ich gerade ein Möbel? */
    private boolean verwandelt() { return phase == VERSTECKT || phase == ZU_MEHRT && !binSucher(); }
    public static boolean unsichtbar(GameWorld w, Character c) { if (c instanceof Mitspieler m) return m.moebel > 0; if (!(c instanceof Player)) return false; Versteckis s = get(w); return s != null && s.verwandelt(); }

    // ---------------------------------------------------------------- Start und Ende
    public void starten() {
        if (laeuft()) { ende(null, false); return; } Player p = w.player; if (p.dead || w.city.fremd != null || w.city.keller != null || w.wantedLevel > 0) { w.toast(w.wantedLevel > 0 ? "Häng zuerst die Polizei ab." : "Das geht gerade nicht.", 3); return; }
        if (p.vehicle != null) p.exitVehicle(w); if (!platz(p.pos.x, p.pos.z)) { w.toast("Hier hat es zu wenig Möbel. Geh in eine Stadt oder ein Dorf.", 4, ROT); return; }
        if (Netz.zusammen()) { StringBuilder s = new StringBuilder("VK|S|" + Math.round(mitte.x) + "|" + Math.round(mitte.z)); Array<Integer> a = new Array<>(); a.add(ich()); for (Mitspieler m : Netz.inst.leute) if (m.hier(w)) a.add(m.nr); a.shuffle(); for (int i : a) s.append('|').append(i); Netz.inst.sende(s.toString()); lies(null, ("0|" + s).split("\\|", -1)); return; }
        suchen();
    }
    /** Ein Ort mit genug echten Möbeln, sonst ist es zu einfach. */
    private boolean platz(float x, float z) { mitte.set(x, w.city.boden(x, z), z); int n = 0, cx = CityMap.cellOf(x), cz = CityMap.cellOf(z); for (int i = -5; i <= 5; i++) for (int j = -5; j <= 5; j++) { byte t = w.city.tile(cx + i, cz + j); if (t == CityMap.SIDEWALK || t == CityMap.PLAZA) n++; } return n > 14; }
    private void suchen() {
        phase = SUCHEN; zeit = 100; vorlauf = 0; gefunden = 0; dinge.clear(); int versuche = 0; while (dinge.size < ANZAHL && versuche++ < 900) { float g = MathUtils.random(MathUtils.PI2), r = MathUtils.random(9f, KREIS - 5), x = mitte.x + MathUtils.sin(g) * r, z = mitte.z + MathUtils.cos(g) * r; if (!frei(x, z)) continue; boolean nah = false; for (Ding d : dinge) if (d.p.dst2(x, d.p.y, z) < 8 * 8) nah = true; if (nah) continue; Ding d = new Ding(); d.art = MathUtils.random(2); d.f = MathUtils.random(40); d.p.set(x, w.city.boden(x, z), z); d.dreh = MathUtils.random(3) * 90; d.kicher = MathUtils.random(3f, 9f); dinge.add(d); }
        w.toast("Sechs Möbel sind lebendig. Sie kichern. Tippe sie an!", 5, GOLD);
    }
    private boolean frei(float x, float z) { int cx = CityMap.cellOf(x), cz = CityMap.cellOf(z); byte t = w.city.tile(cx, cz); if (t != CityMap.SIDEWALK && t != CityMap.PLAZA && t != CityMap.PARK) return false; if (!Mobiliar.frei(w.city, x, z, 1.1f) || w.city.oben(x, z, 1e6f) > -500) return false; for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) if (Mobiliar.lose(w.city, cx + i, cz + j, aus) != 0 && Vector3.dst2(aus[0], 0, aus[1], x, 0, z) < 3 * 3) return false; return true; }
    private void verstecken() {
        phase = VERSTECKT; zeit = 75; vorlauf = 12; verdacht = 0; dinge.clear(); art = MathUtils.random(2); ruhig = 0; w.toast("Jetzt du! Such dir einen Platz und bleib still stehen. WECHSELN macht aus dir ein anderes Möbel.", 7, GOLD);
        for (int i = 0; i < 3; i++) { Sucher s = new Sucher(w, i); float g = i * 2.1f + 1; Places.nearestWalkable(w.city, mitte.x + MathUtils.sin(g) * KREIS * .9f, mitte.z + MathUtils.cos(g) * KREIS * .9f, v); s.pos.set(v.x, w.groundHeight(v.x, v.z, mitte.y + 2), v.z); s.zx = s.pos.x; s.zz = s.pos.z; w.npcs.add(s); sucher.add(s); }
    }
    private void ende(String text, boolean gut) {
        for (Sucher s : sucher) { s.removed = true; w.npcs.removeValue(s, true); } sucher.clear(); dinge.clear(); if (phase == ZU_MEHRT && Netz.zusammen()) Netz.inst.sende("VK|M|0"); if (Netz.inst != null) for (Mitspieler m : Netz.inst.leute) m.moebel = 0; phase = AUS; ichWeg = false; knopf(false); if (text != null) { w.toast(text, 6, gut ? GRUEN : ROT); AudioSystem.play(gut ? "erfolg" : "gescheitert", .8f, 1); } w.camera.snapTo(w);
    }

    // ---------------------------------------------------------------- Mit Freunden
    /** VK S Start mit Ort und Reihe, M ich bin jetzt Möbel n, F gefunden, X Abbruch. */
    public void lies(Mitspieler m, String[] p) {
        switch (p[2]) {
            case "S" -> { if (phase != AUS) ende(null, false); mitte.set(Float.parseFloat(p[3]), 0, Float.parseFloat(p[4])); mitte.y = w.city.boden(mitte.x, mitte.z); reihe.clear(); for (int i = 5; i < p.length; i++) reihe.add(Integer.parseInt(p[i])); if (!reihe.contains(ich(), false)) return; runde = 0; phase = ZU_MEHRT; naechste(); }
            case "M" -> { if (m != null) m.moebel = Integer.parseInt(p[3]); }
            case "F" -> { if (phase != ZU_MEHRT) return; int n = Integer.parseInt(p[3]); Mitspieler o = Netz.inst.finde(n); if (o != null) o.moebel = 0; w.toast(n == ich() ? "Du bist gefunden! Jetzt hilfst du suchen." : (o == null ? "Jemand" : o.name) + " ist gefunden!", 4, n == ich() ? ROT : GOLD); AudioSystem.play("pfeife", .7f, 1); if (n == ich()) { ichWeg = true; w.camera.snapTo(w); } if (sucherNr == ich()) { gefunden++; w.addMoney(150, null); } }
            case "X" -> { if (phase == ZU_MEHRT) ende("Versteckis abgebrochen", false); }
            default -> { }
        }
    }
    private void naechste() {
        if (runde >= reihe.size) { ende("Alle haben einmal gesucht. Das war Versteckis!", true); return; } sucherNr = reihe.get(runde++); vorlauf = 20; zeit = 120; ichWeg = false; gefunden = 0; art = MathUtils.random(2); ruhig = 0; Player p = w.player; if (p.vehicle != null) p.exitVehicle(w); if (p.pos.dst(mitte) > KREIS || sucherNr == ich()) { Places.nearestWalkable(w.city, mitte.x + MathUtils.random(-6f, 6f), mitte.z + MathUtils.random(-6f, 6f), v); p.pos.set(v.x, w.groundHeight(v.x, v.z, mitte.y + 2), v.z); p.vel.setZero(); w.camera.snapTo(w); }
        String n = sucherNr == ich() ? null : Netz.inst.finde(sucherNr) == null ? "Jemand" : Netz.inst.finde(sucherNr).name; w.toast(n == null ? "DU SUCHST. Augen zu, zwanzig Sekunden!" : n + " sucht. Du hast zwanzig Sekunden zum Verstecken!", 6, GOLD); netzT = 0;
    }

    // ---------------------------------------------------------------- Ablauf
    private void knopf(boolean an) { ch.blockcity.GameScreen g = ch.blockcity.GameScreen.current; if (g == null) return; if (bWechsel == null || g.touch.get("wechselAn") != bWechsel) bWechsel = g.touch.addButton("wechselAn", "WECHSELN", -.2f, .3f, .11f, TouchControls.FOOT); bWechsel.visible = an; g.touch.fahrt = an; if (an && bWechsel.getippt) wechsel = true; }
    @Override public void update(GameWorld world, float dt) {
        if (phase == AUS) return; Player p = w.player; if (p.dead || w.city.fremd != null) { if (phase == ZU_MEHRT) Netz.inst.sende("VK|X"); ende("Versteckis ist vorbei", false); return; } if (phase == ZU_MEHRT && !Netz.zusammen()) { ende("Versteckis abgebrochen", false); return; }
        klangT -= dt; tippPause -= dt; boolean ver = verwandelt(); knopf(ver); if (p.vehicle != null && ver) p.exitVehicle(w); // Möbel fahren nicht Auto
        // Im Kreis bleiben
        float dx = p.pos.x - mitte.x, dz = p.pos.z - mitte.z, d = (float) Math.sqrt(dx * dx + dz * dz); if (d > KREIS && phase != SUCHEN) { p.pos.x = mitte.x + dx / d * KREIS; p.pos.z = mitte.z + dz / d * KREIS; } if (phase == SUCHEN && d > KREIS + 45) { ende("Zu weit weg. Versteckis ist vorbei.", false); return; }
        if (vorlauf > 0) { vorlauf -= dt; int z = MathUtils.ceil(vorlauf); if (z != letzteZahl && z <= 5) AudioSystem.play(w, "klack", .8f); letzteZahl = z; if (phase == ZU_MEHRT && sucherNr == ich()) { p.vel.setZero(); w.controls.moveX = w.controls.moveY = 0; w.controls.actionPressed = false; } } else zeit -= dt;
        if (ver) moebel(p, dt); if (binSucher() && vorlauf <= 0) tippen(p);
        if (phase == SUCHEN) { for (Ding q : dinge) { q.kicher -= dt; q.huepf = Math.max(0, q.huepf - dt); if (q.da && q.kicher < 0) { q.kicher = MathUtils.random(5f, 11f) * (zeit < 40 ? .6f : 1); q.huepf = .7f; if (q.p.dst2(p.pos) < 30 * 30) AudioSystem.playAt("gack", q.p, .8f, 1.5f + q.art * .2f); } } if (gefunden == dinge.size) { int g = 400 + (int) zeit * 5; w.addMoney(g, "Alle gefunden"); Achievements.gib(w, "Spürnase"); verstecken(); } else if (zeit <= 0) { w.toast(gefunden + " von " + dinge.size + " gefunden. Jetzt bist du dran mit Verstecken.", 4, GOLD); verstecken(); } }
        else if (phase == VERSTECKT) { suchlauf(dt); if (phase == VERSTECKT && zeit <= 0) { w.addMoney(900, null); Achievements.gib(w, "Stille Post"); ende("Niemand hat dich gefunden! +900 CHF", true); } }
        else { if ((netzT -= dt) <= 0) { netzT = 1.5f; Netz.inst.sende("VK|M|" + (ver ? art + 1 : 0)); } if (vorlauf <= 0) { int offen = ver ? 1 : 0; for (Mitspieler m : Netz.inst.leute) if (reihe.contains(m.nr, false) && m.nr != sucherNr && m.moebel > 0) offen++; if (zeit <= 0 || offen == 0 && zeit < 116) { if (ver) { w.addMoney(500, "Nicht gefunden"); Achievements.gib(w, "Stille Post"); } else if (offen == 0 && sucherNr == ich()) { w.addMoney(400, "Alle gefunden"); Achievements.gib(w, "Spürnase"); } naechste(); } } }
    }
    /** Als Möbel kann ich langsam rutschen. Wer steht, dreht sich nicht mehr. */
    private void moebel(Player p, float dt) {
        w.controls.fire = false; w.controls.moveX *= .55f; w.controls.moveY *= .55f; w.controls.sprint = false; if (wechsel) { wechsel = false; art = (art + 1) % 3; AudioSystem.play(w, "klack", .8f); netzT = 0; } float t = Vector3.dst(p.pos.x, 0, p.pos.z, alt.x, 0, alt.z) / Math.max(.001f, dt); alt.set(p.pos); if (t > .5f) { ruhig = 0; float ziel = Math.round(p.yaw * MathUtils.radiansToDegrees / 90) * 90; dreh = p.yaw * MathUtils.radiansToDegrees; if (art == 0) dreh = ziel; } else { ruhig += dt; float ziel = Math.round(dreh / 90) * 90; dreh += (ziel - dreh) * Math.min(1, dt * 6); }
    }
    private void tippen(Player p) {
        if (p.vehicle != null) return; Ding best = null; Mitspieler mb = null; float bd = 2.3f * 2.3f; boolean echt = false; for (Ding q : dinge) { float d = q.p.dst2(p.pos.x, q.p.y, p.pos.z); if (q.da && d < bd) { bd = d; best = q; } } if (phase == ZU_MEHRT) for (Mitspieler m : Netz.inst.leute) { float d = m.pos.dst2(p.pos.x, m.pos.y, p.pos.z); if (m.moebel > 0 && d < bd) { bd = d; mb = m; } }
        int cx = CityMap.cellOf(p.pos.x), cz = CityMap.cellOf(p.pos.z); for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) { int a = Mobiliar.lose(w.city, cx + i, cz + j, aus); if (a != Mobiliar.BANK && a != Mobiliar.KUEBEL && a != Mobiliar.HYDRANT) continue; float d = Vector3.dst2(aus[0], 0, aus[1], p.pos.x, 0, p.pos.z); if (d < bd) { bd = d; echt = true; best = null; mb = null; } }
        if (best == null && mb == null && !echt) return; p.claimAction("ANTIPPEN"); if (!w.controls.actionPressed) return; w.controls.actionPressed = false; if (tippPause > 0) return; tippPause = .4f; p.geste = 0; p.gesteT = .35f;
        if (echt) { zeit -= 6; AudioSystem.play(w, "klack", 1); w.toast(new String[]{"Nur ein ganz normales Möbel. Minus 6 Sekunden.", "Das war echt. Peinlich. Minus 6 Sekunden.", "Kein Kichern, kein Freund. Minus 6 Sekunden."}[MathUtils.random(2)], 2, ROT); return; }
        if (best != null) { best.da = false; gefunden++; w.addMoney(80, null); AudioSystem.playAt("gack", best.p, 1, 1.9f); AudioSystem.play("kasse", .7f, 1 + gefunden * .06f); w.toast("Gefunden! Noch " + (dinge.size - gefunden), 2, GRUEN); return; }
        String s = "VK|F|" + mb.nr; Netz.inst.sende(s); lies(null, ("0|" + s).split("\\|", -1));
    }
    /** Drei Sucher laufen von Möbel zu Möbel. Sie werden misstrauisch, wenn sich eines bewegt oder wenn sie direkt davor stehen. */
    private void suchlauf(float dt) {
        Player p = w.player; boolean gesehen = false; for (Sucher s : sucher) {
            if (vorlauf > 0) { s.moveWithVelocity(w, 0, 0, dt); continue; } float d = Vector3.dst(s.pos.x, 0, s.pos.z, s.zx, 0, s.zz); if (d < 1.7f || s.warte > 0) { s.warte -= dt; s.blick += dt; s.yaw += MathUtils.sin(s.blick * 2.4f) * dt * 1.6f; s.moveWithVelocity(w, 0, 0, dt); if (s.warte <= 0) neuesZiel(s); } else { s.nav.moveTo(w, s, s.zx, s.zz, 2.9f + (75 - zeit) * .012f, 1.3f, dt); s.blick += dt; if (d < 2.2f && s.warte <= 0) s.warte = MathUtils.random(1.1f, 2.2f); if (s.blick > 14) neuesZiel(s); }
            float dx = p.pos.x - s.pos.x, dz = p.pos.z - s.pos.z, weit = (float) Math.sqrt(dx * dx + dz * dz), vor = (dx * MathUtils.sin(s.yaw) + dz * MathUtils.cos(s.yaw)) / Math.max(.1f, weit); boolean sieht = vor > .35f && weit < 24 && NpcNav.canSee(w.city, s.pos.x, s.pos.y + 1.6f, s.pos.z, p.pos.x, p.pos.y + .8f, p.pos.z);
            if (ruhig < .15f && (sieht || weit < 5)) { verdacht += dt * (weit < 9 ? 1.5f : .85f); gesehen = true; } else if (weit < 2.6f && sieht) { verdacht += dt * .3f; gesehen = true; }
        } if (!gesehen) verdacht = Math.max(0, verdacht - dt * .22f); if (verdacht > .5f && klangT <= 0) { klangT = 1; AudioSystem.play(w, "klack", .5f); }
        if (verdacht >= 1) { int g = Math.round(Math.max(0, 75 - zeit) * 6); w.addMoney(g, null); ende("Gefunden! Du hast " + Math.round(75 - zeit) + " Sekunden durchgehalten. +" + g + " CHF", false); }
    }
    private void neuesZiel(Sucher s) {
        s.blick = 0; s.warte = 0; float x, z; if (MathUtils.randomBoolean(.3f)) { float un = Math.max(4, zeit * .3f); x = w.player.pos.x + MathUtils.random(-un, un); z = w.player.pos.z + MathUtils.random(-un, un); } else { float g = MathUtils.random(MathUtils.PI2), r = MathUtils.random(4f, KREIS * .9f); x = mitte.x + MathUtils.sin(g) * r; z = mitte.z + MathUtils.cos(g) * r; int cx = CityMap.cellOf(x), cz = CityMap.cellOf(z); for (int q = 0; q < 3; q++) for (int i = -q; i <= q; i++) for (int j = -q; j <= q; j++) if (Mobiliar.lose(w.city, cx + i, cz + j, aus) != 0) { x = aus[0] + aus[2]; z = aus[1] + aus[3]; q = 9; i = 9; break; } } Places.nearestWalkable(w.city, x, z, v); s.zx = v.x; s.zz = v.z; s.nav.reset();
    }

    // ---------------------------------------------------------------- Bild
    private ModelInstance kreis;
    private ModelInstance ding(int art, int f) { int k = art * 100 + f % 40; ModelInstance m = bild.get(k); if (m == null) bild.put(k, m = new ModelInstance(LoseSachen.get(w).modell(ARTEN[art], f, f * 3))); return m; }
    private void zeig(RenderContext ctx, int a, int f, float x, float y, float z, float grad, float kipp, float hoch) { ModelInstance m = ding(a, f); m.transform.setToTranslation(x, y + LoseSachen.mitte(ARTEN[a]) + hoch, z).rotate(0, 1, 0, grad).rotate(0, 0, 1, kipp); ctx.batch.render(m, ctx.env); ctx.batch.flush(); }
    @Override public void render3d(GameWorld world, RenderContext ctx) {
        if (Netz.inst != null) for (Mitspieler m : Netz.inst.leute) if (m.moebel > 0 && m.hier(w)) { float t = (float) Math.sqrt(m.vel.x * m.vel.x + m.vel.z * m.vel.z), g = Math.round(m.yaw * MathUtils.radiansToDegrees / 90) * 90; zeig(ctx, (m.moebel - 1) % 3, m.nr, m.pos.x, w.city.boden(m.pos.x, m.pos.z) > m.pos.y - 1 ? w.city.boden(m.pos.x, m.pos.z) : m.pos.y, m.pos.z, g, t > .5f ? MathUtils.sin(w.time * 14) * 7 : 0, t > .5f ? Math.abs(MathUtils.sin(w.time * 14)) * .12f : 0); }
        if (phase == AUS) return; Player p = w.player; for (Ding q : dinge) { if (!q.da) continue; float k = q.huepf > 0 ? MathUtils.sin(q.huepf * 26) * 6 * q.huepf : 0; zeig(ctx, q.art, q.f, q.p.x, q.p.y, q.p.z, q.dreh, k, q.huepf > 0 ? Math.abs(MathUtils.sin(q.huepf * 13)) * .1f : 0); }
        if (verwandelt()) { boolean geht = ruhig < .15f; zeig(ctx, art, ich(), p.pos.x, p.pos.y, p.pos.z, dreh, geht ? MathUtils.sin(w.time * 14) * 7 : 0, geht ? Math.abs(MathUtils.sin(w.time * 14)) * .12f : 0); }
        if (kreis == null) { ch.blockcity.weltraum.Bau b = new ch.blockcity.weltraum.Bau(); b.farbe(0xffd94c); for (int i = 0; i < 90; i++) { float g = i * MathUtils.PI2 / 90, h = g + MathUtils.PI2 / 150, r0 = KREIS - .22f, r1 = KREIS + .22f; b.viereck(MathUtils.sin(g) * r0, .24f, MathUtils.cos(g) * r0, MathUtils.sin(g) * r1, .24f, MathUtils.cos(g) * r1, MathUtils.sin(h) * r1, .24f, MathUtils.cos(h) * r1, MathUtils.sin(h) * r0, .24f, MathUtils.cos(h) * r0); } kreis = new ModelInstance(b.modell(ch.blockcity.weltraum.Bau.leuchten(.5f, .42f, .1f))); }
        kreis.transform.setToTranslation(mitte); ctx.batch.render(kreis, ctx.env);
    }
    @Override public void draw(GameWorld world, Hud hud) {
        if (phase == AUS || w.paused || hud.hideHud) return; float s = hud.scale, W = hud.W(), H = hud.H(); int t = Math.max(0, MathUtils.ceil(zeit)); String uhr = t / 60 + ":" + (t % 60 < 10 ? "0" : "") + t % 60;
        if (phase == ZU_MEHRT && sucherNr == ich() && vorlauf > 0) { ch.blockcity.activities.PhoneApp.box(hud, 0, 0, W, H, .02f, .03f, .06f, 1); hud.drawText(String.valueOf(MathUtils.ceil(vorlauf)), W / 2, H * .6f, 4, GOLD, 1); hud.drawText("AUGEN ZU! DIE ANDEREN VERSTECKEN SICH.", W / 2, H * .36f, 1, WEISS, 1); return; }
        if (binSucher()) { int n = 0; if (phase == SUCHEN) n = dinge.size - gefunden; else for (Mitspieler m : Netz.inst.leute) if (m.moebel > 0) n++; Spass.tafel(hud, "SUCHEN   " + uhr, "NOCH " + n + " VERSTECKT, FALSCH ANGETIPPT KOSTET 6 SEKUNDEN", GOLD); if (phase == SUCHEN) kichern(hud); return; }
        Spass.tafel(hud, vorlauf > 0 ? "VERSTECK DICH   " + MathUtils.ceil(vorlauf) : "DU BIST EIN" + (art == 0 ? "E " : " ") + ART[art] + "   " + uhr, vorlauf > 0 ? "WECHSELN MACHT AUS DIR EIN ANDERES MÖBEL" : ruhig < .15f ? "DU BEWEGST DICH, DAS SIEHT MAN!" : "GANZ STILL. NIEMAND SCHÖPFT VERDACHT, SOLANGE DU STEHST", ruhig < .15f && vorlauf <= 0 ? ROT : GOLD);
        if (phase == VERSTECKT) { float bw = 190 * s, x = W / 2 - bw / 2, y = 68 * s; ch.blockcity.activities.PhoneApp.box(hud, x, y, bw, 12 * s, .05f, .07f, .1f, .8f); if (verdacht > .02f) ch.blockcity.activities.PhoneApp.box(hud, x + 2 * s, y + 2 * s, (bw - 4 * s) * Math.min(1, verdacht), 8 * s, 1, .75f - verdacht * .5f, .2f, 1); hud.drawText("VERDACHT", W / 2, y + 26 * s, .7f, WEISS, 1); }
    }
    /** Über einem kichernden Möbel steht kurz HIHI, wenn ich in der Nähe bin. */
    private void kichern(Hud hud) { var cam = w.camera.cam; for (Ding q : dinge) { if (!q.da || q.huepf <= 0 || q.p.dst2(w.player.pos) > 15 * 15 || !cam.frustum.pointInFrustum(q.p.x, q.p.y + 1.6f, q.p.z)) continue; v.set(q.p).add(0, 2, 0); cam.project(v, 0, 0, hud.W(), hud.H()); hud.drawText("HIHI", v.x, v.y, .8f, WEISS, 1); } }
    /** Nur für Tests. */
    public String debug(String a) { switch (a) { case "start" -> starten(); case "ding" -> { for (Ding q : dinge) if (q.da) { w.player.pos.set(q.p.x + 1.6f, q.p.y + .05f, q.p.z); w.player.yaw = w.camera.yaw = -1.57f; w.camera.snapTo(w); break; } } case "versteck" -> { if (phase == SUCHEN) verstecken(); } case "kurz" -> { vorlauf = Math.min(vorlauf, 1); zeit = Math.min(zeit, 6); } case "freund" -> { for (Mitspieler m : Netz.inst.leute) if (m.moebel > 0) w.player.pos.set(m.pos.x + 1.5f, m.pos.y + .05f, m.pos.z); } case "wechsel" -> wechsel = true; case "los" -> vorlauf = .1f; default -> { } } int n = 0; if (Netz.inst != null) for (Mitspieler m : Netz.inst.leute) n += m.moebel; return "[VERSTECK] phase " + phase + " zeit " + zeit + " vorlauf " + vorlauf + " gefunden " + gefunden + "/" + dinge.size + " verdacht " + verdacht + " sucher " + sucherNr + " runde " + runde + " fremde Möbel " + n + " ich weg " + ichWeg; }
}
