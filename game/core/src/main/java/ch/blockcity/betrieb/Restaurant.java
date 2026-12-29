package ch.blockcity.betrieb;

import ch.blockcity.GameScreen;
import ch.blockcity.GameWorld;
import ch.blockcity.Worlds;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.city.CityMap;
import ch.blockcity.economy.MenuPanel;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.entity.HumanLook;
import ch.blockcity.entity.Player;
import ch.blockcity.missions.Achievements;
import ch.blockcity.missions.MarkerRenderer;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.weltraum.Bau;
import ch.blockcity.world.Lichter;
import ch.blockcity.world.Statist;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/** Mein Restaurant ZUR GOLDENEN RÖSTI am See: selber kochen, Personal anstellen, Gerichte lernen. Der Kritiker vergibt bis zu fünf Sterne, davon hängt der Umsatz ab. */
public final class Restaurant implements GameSystem {
    public static final float X = 2740, Z = 1968; public static final String PREFS = "blockcity_restaurant"; public static final int PREIS = 120000; private static final Color GOLD = new Color(1, .85f, .3f, 1), GRUEN = new Color(.45f, 1, .6f, 1), ROT = new Color(1, .5f, .4f, 1);
    public static final String[] GERICHT = {"RÖSTI", "FONDUE", "ÄLPLERMAGRONEN", "RACLETTE", "CAPUNS", "MERINGUE"}, PERSONAL = {"KOCH", "SERVICE", "SPÜLHILFE"}; public static final int[] LERNEN = {0, 0, 0, 8000, 18000, 32000}, VERKAUF = {24, 32, 28, 38, 44, 19};
    private final GameWorld w; private final Preferences p; private float Y, takt; public boolean mein; public final int[] stab = new int[3]; public int gerichte = 7, kasse, schichten, besterTag, kaese; public float sterne = 1, ruf = 20; private final Array<Statist> leute = new Array<>(); private ModelInstance bau, glas; private Array<ModelInstance> licht; private ModelInstance rauch; private float uhr;

    public static Restaurant get(GameWorld w) { return w.system(Restaurant.class); }
    public Restaurant(GameWorld w) { this.w = w; Preferences q = null; try { q = Gdx.app == null ? null : Gdx.app.getPreferences(Worlds.prefs(PREFS)); } catch (RuntimeException ignored) { } p = q; if (p == null) return; mein = p.getBoolean("mein", false); for (int i = 0; i < 3; i++) stab[i] = p.getInteger("stab" + i, 0); gerichte = p.getInteger("gerichte", 7); kasse = p.getInteger("kasse", 0); schichten = p.getInteger("schichten", 0); besterTag = p.getInteger("best", 0); sterne = p.getFloat("sterne", 1); ruf = p.getFloat("ruf", 20); kaese = p.getInteger("kaese", 0); }
    public void merke() { if (p == null) return; p.putBoolean("mein", mein); for (int i = 0; i < 3; i++) p.putInteger("stab" + i, stab[i]); p.putInteger("gerichte", gerichte); p.putInteger("kasse", kasse); p.putInteger("schichten", schichten); p.putInteger("best", besterTag); p.putFloat("sterne", sterne); p.putFloat("ruf", ruf); p.putInteger("kaese", kaese); p.flush(); }
    public void aufstellen() { CityMap m = w.city; Y = m.boden(X, Z); m.fest(X - 9, Y, Z - 13, X + 9, Y + 7, Z + 1); for (int i = 0; i < 4; i++) m.fest(X - 13.4f + i * 9 - .8f, Y, Z + 8.2f, X - 13.4f + i * 9 + .8f, Y + .8f, Z + 9.8f); m.pois.add(new CityMap.PointOfInterest("landmark", "Restaurant zur goldenen Rösti", X, Z + 4)); }
    public Vector3 tuer() { return new Vector3(X, 0, Z + 4); }
    public boolean kann(int g) { return (gerichte >> g & 1) == 1; }
    /** Umsatz pro Minute ohne mich. */
    public int umsatz() { return !mein ? 0 : Math.round((stab[0] * 26 + stab[1] * 18 + stab[2] * 9) * (.5f + sterne * .42f) * (1 + Integer.bitCount(gerichte) * .06f) * (kaese > 0 ? 1.4f : 1) * 1.6f); }
    public int lohn(int i) { return new int[]{9000, 5000, 3000}[i] * (stab[i] + 1); }

    @Override public void update(GameWorld world, float dt) {
        uhr += dt; if (mein && (takt += dt) > 20) { takt = 0; int u = umsatz() / 3; if (kaese > 0 && u > 0) kaese--; if (u > 0) { kasse = Math.min(kasse + u, 250000); merke(); } }
        Player q = w.player; if (w.city.fremd != null) return; float d = Vector3.dst2(q.pos.x, 0, q.pos.z, X, 0, Z); belebe(d < 85 * 85, dt); if (d > 30 * 30 || q.vehicle != null || q.dead || MenuUi.isOpen()) return;
        if (Math.abs(q.pos.x - X) < 2.8f && Math.abs(q.pos.z - Z - 2.8f) < 2.6f) { q.claimAction(mein ? "RESTAURANT" : "EINTRETEN"); if (w.controls.actionPressed) { w.controls.actionPressed = false; menu(); } }
    }
    private void menu() {
        if (mein) { ch.blockcity.activities.PhoneHud.openApp("RESTAURANT"); return; } MenuPanel m = new MenuPanel("Zur goldenen Rösti"); m.text = "Die Wirtin Rösli geht in Pension: Drei Generationen Rösti, und keiner will die Pfanne. Du vielleicht?"; m.add("Restaurant kaufen", MenuUi.chf(PREIS), q -> { if (!w.spendMoney(PREIS, "Restaurant")) return; mein = true; stab[0] = stab[1] = 0; merke(); MenuUi.close(); AudioSystem.play(w, "erfolg", 1); Achievements.gib(w, "Wirt"); w.toast("Gehört dir! Geh noch einmal zur Tür: kochen, Personal, Speisekarte.", 6, GOLD); }).sub = "Kochen, Personal, Sterne"; m.add("Rösti essen", MenuUi.chf(24), q -> { if (!w.spendMoney(24, "Rösti")) return; w.player.health = w.player.maxHealth; AudioSystem.play(w, "essen", .9f); MenuUi.close(); w.toast("Knusprig aussen, weich innen. Volle Gesundheit.", 3, GRUEN); }); m.add("Hinaus", null, q -> MenuUi.close()); MenuUi.open(m);
    }
    public void abholen() { if (kasse <= 0) return; w.addMoney(kasse, "Restaurant"); kasse = 0; merke(); }
    /** Eine Schicht ist fertig: Punkte 0 bis 100, Einnahmen kommen direkt. Jede dritte Schicht isst der Kritiker mit. */
    public String schicht(int punkte, int geld) {
        schichten++; besterTag = Math.max(besterTag, geld); w.addMoney(geld, "Küche"); ruf = MathUtils.clamp(ruf + (punkte - 45) * .16f, 0, 100); String t = ""; if (schichten % 3 == 0) { float ziel = MathUtils.clamp(punkte / 20f, 0, 5), alt = sterne; sterne = MathUtils.clamp(sterne + (ziel > sterne ? 1 : -.5f), 0, 5); if (ziel <= alt && ziel > alt - 1) sterne = alt; t = sterne > alt ? "KRITIKER GASTON SALZ: EIN STERN MEHR!" : sterne < alt ? "KRITIKER GASTON SALZ: DIE SUPPE WAR EIN TEICH." : "KRITIKER GASTON SALZ: ORDENTLICH, WIE LETZTES MAL."; if (sterne >= 5) Achievements.gib(w, "Fünf Sterne"); } merke(); return t;
    }

    private void belebe(boolean ja, float dt) {
        if (!ja) { for (Statist s : leute) s.removed = true; leute.clear(); return; } if (leute.size == 0) { int n = mein ? 2 + (int) sterne : 3; String[] sp = {"Die Rösti ist besser als bei meiner Mutter. Nicht weitersagen.", "Wir warten seit zwanzig Minuten. Herrlich, diese Ruhe.", "Ist hier noch frei? Nein? Schade.", "Zahlen bitte! Getrennt. Auch das Brot."}; for (int i = 0; i < Math.min(7, n); i++) { Statist s = new Statist(w, "gast" + i, new int[]{0x3a6a9a, 0xb84a5a, 0x4a8a5a, 0xc8a040, 0x7a5a9a, 0xe0e0d8, 0x9a5a3a}[i], 0x2a3040, i % 3 == 1 ? 0x8a5a3c : 0xf0c8a0, new int[]{0x2a1c14, 0x9a6a3a, 0xd8b060, 0x8a8a88}[i % 4], i % 2 == 0 ? HumanLook.LONG : HumanLook.SHORT, i % 4 == 1, i % 3 == 2, i % 2 == 0, X - 13.4f + i / 2 * 9 + (i % 2 == 0 ? -1.5f : 1.5f), Y + .12f, Z + 9, i % 2 == 0 ? MathUtils.HALF_PI : -MathUtils.HALF_PI, Statist.SITZT); s.sagt(sp[i % 4]); w.npcs.add(s); leute.add(s); } Statist k = new Statist(w, "koch", 0xf4f4f0, 0x30343c, 0xf0c8a0, 0x4a3020, HumanLook.BUZZ, true, false, false, X + 6.4f, Y + .12f, Z + 2.6f, 0, mein && stab[0] > 0 ? Statist.REDET : Statist.STEHT); k.sagt(mein ? "Chef, die Kartoffeln sind schon geraffelt." : "Rösli verkauft. Ich bin im Preis inbegriffen, glaube ich."); w.npcs.add(k); leute.add(k); } for (Statist s : leute) s.lauf(w, dt);
    }
    private void bauen() {
        Bau b = new Bau().scheiben(0x3a6a88), g = new Bau(); Lichter l = new Lichter(); java.util.Random z = new java.util.Random(3); int holz = 0x7a4a2a, holz2 = 0x8f5a34, wand = 0xf2ead8, rot = 0xb83828, gr = 0x4a8a3a; b.q(0xb8b0a4, 0, .06f, 0, 38, .12f, 30).q(0xa89a88, 0, .1f, 9, 34, .1f, 9); for (int i = 0; i < 34; i++) b.q(i % 2 == 0 ? 0xa87848 : 0x9c6c3e, -16.5f + i, .13f, 9, .96f, .06f, 9);
        b.q(wand, 0, 1.8f, -6, 18, 3.6f, 14).q(0x8a8078, 0, .4f, -6, 18.2f, .8f, 14.2f); for (int i = 0; i < 12; i++) b.q(i % 2 == 0 ? holz : holz2, 0, 3.75f + i * .27f, -6, 18.3f, .27f, 14.3f); // Holz oben, Satteldach
        for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 9; i++) { float x0 = s * (10.8f - i * 1.2f), x1 = s * (9.6f - i * 1.2f), y0 = 6.4f + i * .5f; b.farbe(i % 2 == 0 ? 0x6a3a2a : 0x7a4430); if (s > 0) b.viereck(x0, y0, 2.6f, x0, y0, -14.6f, x1, y0 + .5f, -14.6f, x1, y0 + .5f, 2.6f); else b.viereck(x0, y0, -14.6f, x0, y0, 2.6f, x1, y0 + .5f, 2.6f, x1, y0 + .5f, -14.6f); b.q(0x5a3424, (x0 + x1) / 2, y0 + .1f, 2.5f, 1.3f, .4f, .2f); } b.farbe(holz2).dreieck(-9, 6.9f, 1.15f, 9, 6.9f, 1.15f, 0, 10.6f, 1.15f).dreieck(9, 6.9f, -13.15f, -9, 6.9f, -13.15f, 0, 10.6f, -13.15f); b.q(0x9a8a80, 5, 10, -8, 1.4f, 4, 1.4f).q(0x5a5048, 5, 12.1f, -8, 1.7f, .3f, 1.7f);
        for (int e = 0; e < 2; e++) for (int i = 0; i < 4; i++) { if (e == 0 && (i == 1 || i == 2)) { } float x = -6.6f + i * 4.4f, y = e == 0 ? 1.9f : 5.2f; if (e == 0 && Math.abs(x) < 2.5f) { x = x < 0 ? -3.4f : 3.4f; } b.q(0xf4f0e6, x, y, 1.06f, 1.7f, 1.7f, .14f); b.q(0x3a6a88, x, y, 1.12f, 1.4f, 1.4f, .08f); b.q(0xf4f0e6, x, y, 1.18f, .1f, 1.5f, .06f).q(0xf4f0e6, x, y, 1.18f, 1.5f, .1f, .06f).q(rot, x - 1.15f, y, 1.1f, .5f, 1.7f, .1f).q(rot, x + 1.15f, y, 1.1f, .5f, 1.7f, .1f); if (e == 1) { b.q(holz, x, y - 1.05f, 1.35f, 2, .4f, .5f); for (int k = 0; k < 7; k++) b.q(new int[]{0xe04050, 0xf07090, gr}[z.nextInt(3)], x - .85f + k * .28f, y - .75f, 1.35f, .26f, .3f, .4f); } }
        b.q(holz, 0, 1.4f, 1.08f, 2.4f, 2.8f, .16f).q(0xc89038, 0, 1.3f, 1.18f, 1.8f, 2.5f, .08f).q(0x3a6a88, 0, 1.9f, 1.24f, 1.2f, .9f, .06f).q(0xf0d060, .7f, 1.1f, 1.28f, .12f, .12f, .12f).q(rot, 0, 3.05f, 1.9f, 4.4f, .16f, 1.8f).q(0x3a2418, 0, 3.75f, 1.3f, 13, 1.1f, .24f); l.schrift("GOLDENE RÖSTI", 0, 3.4f, 1.38f, .17f, 0xffd850);
        for (int i = 0; i < 4; i++) { float x = -13.4f + i * 9; b.rohr(0x5a4a3a, x, .16f, 9, .1f, .82f, .1f, 8).rohr(0xf0e8d8, x, .82f, 9, .95f, .9f, .95f, 14).q(rot, x, .92f, 9, .9f, .02f, .9f); for (int s = -1; s <= 1; s += 2) b.q(holz2, x + s * 1.5f, .52f, 9, .7f, .1f, .8f).q(holz2, x + s * 1.85f, .95f, 9, .1f, .9f, .8f).q(0x4a4038, x + s * 1.5f, .3f, 9, .5f, .4f, .6f).q(0xf4f4f0, x + s * .5f, .95f, 9, .4f, .03f, .4f).q(0xd8a040, x + s * .5f, 1, 9, .3f, .08f, .3f); b.rohr(0xe8e8e0, x, .9f, 9, .05f, 3, .05f, 6).rohr(i % 2 == 0 ? rot : 0xf4f0e4, x, 2.7f, 9, 1.9f, 3.3f, .1f, 10); }
        for (int i = 0; i < 12; i++) { float x = -16.5f + i * 3; if (Math.abs(x) < 2.4f) continue; b.q(holz, x, .5f, 13.6f, 2.6f, .7f, .7f); for (int k = 0; k < 8; k++) b.q(new int[]{0xe04050, 0xf0c040, gr, gr, 0xf070a0}[z.nextInt(5)], x - 1.1f + k * .32f, 1 + z.nextFloat() * .15f, 13.6f, .3f, .4f, .5f); } for (int i = 0; i < 9; i++) l.q(new int[]{0xffe0a0, 0xffb070}[i % 2], -16 + i * 4, 3.6f - .5f * MathUtils.sin(i * 1.57f), 13.6f, .24f, .24f, .24f); for (int s = -1; s <= 1; s += 2) b.rohr(holz, s * 17, .1f, 13.6f, .1f, 3.8f, .08f, 6); b.q(0x2a2a2a, 0, 3.7f, 13.6f, 34, .04f, .04f); b.q(0x20242a, 3.6f, .8f, 14.6f, 1, 1.4f, .1f).q(holz, 3.6f, .8f, 14.55f, 1.16f, 1.56f, .06f); l.schrift("RÖSTI 24", 3.6f, 1, 14.62f, .026f, 0xffffff);
        ch.blockcity.render.CityRenderer.steht(bau, bau = b.haus()); b.scheiben((int[]) null); licht = l.fertig(); b.q(0xe8e8e8, 0, 0, 0, 1, 1, 1); rauch = new ModelInstance(b.modell(Bau.glas(.45f)));
    }
    @Override public void render3d(GameWorld world, RenderContext ctx) {
        if (w.city.fremd != null || w.city.keller != null) return; Vector3 c = ctx.cam.position; float d = Vector3.dst2(c.x, 0, c.z, X, 0, Z), weit = ctx.viewDistance + 40; if (d > weit * weit) return; if (bau == null) bauen(); bau.transform.setToTranslation(X, Y, Z); ctx.batch.render(bau, ctx.env); for (ModelInstance m : licht) { m.transform.set(bau.transform); ctx.batch.render(m, ctx.env); } ctx.batch.flush(); if (d < 120 * 120) for (int i = 0; i < 4; i++) { float t = (uhr * .2f + i * .25f) % 1, g = .5f + t * 1.4f; rauch.transform.setToTranslation(X + 5 + t * 2, Y + 12.4f + t * 5, Z - 8 + .5f * MathUtils.sin(t * 6 + i)).rotate(Vector3.Y, t * 80).scale(g, g, g); ctx.batch.render(rauch, ctx.env); ctx.batch.flush(); } if (d < 60 * 60) MarkerRenderer.get().groundRing(ctx, X, Y + .2f, Z + 3, 1.6f, GOLD);
    }
    public String debug(String a) { if (a.equals("hin")) { w.player.pos.set(X + 7, w.groundHeight(X + 7, Z + 20, 9), Z + 20); w.player.yaw = w.camera.yaw = 3.5f; w.camera.snapTo(w); } else if (a.equals("kauf")) { mein = true; stab[0] = stab[1] = 1; merke(); } return "[RESTAURANT] " + a + " mein " + mein + " umsatz " + umsatz() + " kasse " + kasse + " sterne " + sterne; }
}
