package ch.blockcity.anlass;

import ch.blockcity.GameScreen;
import ch.blockcity.GameWorld;
import ch.blockcity.Worlds;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.city.CityMap;
import ch.blockcity.economy.MenuPanel;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.entity.Character;
import ch.blockcity.entity.HumanLook;
import ch.blockcity.entity.Player;
import ch.blockcity.missions.Achievements;
import ch.blockcity.netz.Mitspieler;
import ch.blockcity.netz.Netz;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.ui.Hud;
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

/**
 * Fasnacht in Block City: Eine Guggenmusik zieht im Kreis durch die Strassen, es regnet Konfetti, an zwei Ständen gibt es Masken. Mit Maske erkennt mich
 * die Polizei nicht. Alle neunzig Minuten beginnt sie von selber und dauert eine Spielwoche, also vierzehn Minuten. Für alle Mitspieler gleichzeitig.
 */
public final class Fasnacht implements GameSystem, Hud.Overlay {
    public static final String PREFS = "blockcity_fasnacht"; public static final String[] MASKE = {"HEXE", "BÖGG", "CLOWN", "GÜGGEL", "UELI", "ROLLI"}; private static final float RAUM = 1.75f; private static final int LEUTE = 16; private static final double RUNDE = 5400, DAUER = 840;
    private static final Color GOLD = new Color(1, .85f, .3f, 1), GRUEN = new Color(.45f, 1, .6f, 1), PINK = new Color(1, .55f, .8f, 1);
    private final GameWorld w; private final Preferences p; private final Vector3 v = new Vector3(), v2 = new Vector3(); public boolean auto = true; private double bis; public int maske = -1, habe; private float[] weg; private float laenge, lauf, tarn, zeit, sendeT; private boolean war;
    private final Array<Narr> zug = new Array<>(); private final java.util.HashMap<Integer, Integer> fremd = new java.util.HashMap<>(); private ModelInstance[] masken, geraet; private ModelInstance konfetti, stand, girlande; private Array<ModelInstance> standL; private final float[][] ort = new float[2][3];
    /** Mitspielen: Schläge 0 bis 15, getroffen, letzter Abstand. */
    private float spiel = -1, zeigen; private int treffer, letzter; private String wort = "";

    /** Läuft in der Guggenmusik mit. */
    private final class Narr extends Statist { final int nr; Narr(int nr, int hemd, int hose) { super(Fasnacht.this.w, "narr" + nr, hemd, hose, 0xf0c8a0, 0x2a1c14, HumanLook.AFRO, false, false, nr % 3 == 0, 0, 0, 0, 0, Statist.TANZT); this.nr = nr; } @Override public void lauf(GameWorld g, float dt) { vel.setZero(); onGround = true; } }

    public static Fasnacht get(GameWorld w) { return w.system(Fasnacht.class); }
    public Fasnacht(GameWorld w) { this.w = w; Preferences q = null; try { q = Gdx.app == null ? null : Gdx.app.getPreferences(Worlds.prefs(PREFS)); } catch (RuntimeException ignored) { } p = q; if (p != null) { auto = p.getBoolean("auto", true); habe = p.getInteger("habe", 0); maske = p.getInteger("maske", -1); } }
    private void merke() { if (p == null) return; p.putBoolean("auto", auto); p.putInteger("habe", habe); p.putInteger("maske", maske); p.flush(); }
    public void auto(boolean b) { auto = b; merke(); }
    private static double jetzt() { return System.currentTimeMillis() / 1000.0; }
    public boolean aktiv() { return jetzt() < bis || auto && jetzt() % RUNDE < DAUER; }
    public int rest() { double a = bis - jetzt(), b = auto && jetzt() % RUNDE < DAUER ? DAUER - jetzt() % RUNDE : 0; return (int) Math.max(a, b); }
    public int bisStart() { return (int) (RUNDE - jetzt() % RUNDE); }
    public void starten() { bis = jetzt() + DAUER; if (Netz.zusammen()) Netz.inst.sende("FS|" + (int) DAUER); }
    public void beenden() { bis = 0; }
    public void vonNetz(Mitspieler m, String[] q) { if (q[1].equals("FS")) { bis = jetzt() + Float.parseFloat(q[2]); w.toast(m.name + " hat die Fasnacht eröffnet!", 4, PINK); } else fremd.put(m.nr, MathUtils.clamp(Integer.parseInt(q[2]), -1, MASKE.length - 1)); }
    public boolean getarnt() { return maske >= 0 && aktiv(); }
    private boolean fuehrt; private float fuehrT;
    /** Der Wegpunkt läuft mit dem Umzug mit, bis ich dort bin. */
    public void fuehren() { strasse(); fuehrt = true; fuehrT = 0; w.toast("Der Wegpunkt folgt der Guggenmusik. Achte auf den rosa Ballon am Himmel.", 5, PINK); }
    /** Mitte des Umzugs für Karte und Ballon, sonst null. */
    public Vector3 mitte() { return war && weg != null && aktiv() ? punkt(lauf - 7, 0, wo) : null; }
    private final Vector3 wo = new Vector3();
    public Vector3 platz() { strasse(); return punkt(20, 0, new Vector3()); }

    // ---------------------------------------------------------------- Weg durch die Stadt
    /** Zwei Strassen längs und zwei quer beim Stadtzentrum ergeben die Runde. */
    private void strasse() {
        if (weg != null) return; CityMap m = w.city; int cx = CityMap.cellOf(2076), cz = CityMap.cellOf(2130), r = 34; int[] sx = paar(m, cx, cz, r, true), sz = paar(m, cx, cz, r, false); float x0 = CityMap.cellCenter(sx[0]), x1 = CityMap.cellCenter(sx[1]), z0 = CityMap.cellCenter(sz[0]), z1 = CityMap.cellCenter(sz[1]); weg = new float[]{x0, z0, x1, z0, x1, z1, x0, z1}; laenge = 2 * (x1 - x0) + 2 * (z1 - z0);
        for (int i = 0; i < 2; i++) { punkt(laenge * (i == 0 ? .06f : .56f), 0, v); float bd = 1e18f; for (int a = -6; a <= 6; a++) for (int b = -6; b <= 6; b++) { int x = CityMap.cellOf(v.x) + a, z = CityMap.cellOf(v.z) + b; byte t = m.tile(x, z); if (CityMap.roadTile(t) || t == CityMap.BUILDING || t == CityMap.WATER) continue; float d = a * a + b * b; if (d < bd && m.oben(CityMap.cellCenter(x), CityMap.cellCenter(z), 40) < m.boden(CityMap.cellCenter(x), CityMap.cellCenter(z)) + .4f) { bd = d; ort[i][0] = CityMap.cellCenter(x); ort[i][1] = CityMap.cellCenter(z); ort[i][2] = MathUtils.atan2(v.x - ort[i][0], v.z - ort[i][1]); } } }
    }
    private static int[] paar(CityMap m, int cx, int cz, int r, boolean laengs) {
        int[] zahl = new int[2 * r + 1]; for (int i = -r; i <= r; i++) for (int k = -r; k <= r; k++) if (CityMap.roadTile(laengs ? m.tile(cx + i, cz + k) : m.tile(cx + k, cz + i))) zahl[i + r]++; int a = 0, b = 0, best = -1; for (int i = 0; i <= 2 * r; i++) for (int k = i + 12; k <= Math.min(2 * r, i + 34); k++) { int s = Math.min(zahl[i], zahl[k]) * 10 + zahl[i] + zahl[k]; if (s > best) { best = s; a = i; b = k; } } int o = laengs ? cx : cz; return new int[]{o + a - r, o + b - r};
    }
    /** Ort auf der Runde, seitlich versetzt. In v2 steht die Richtung. */
    private Vector3 punkt(float s, float quer, Vector3 o) { s = (s % laenge + laenge) % laenge; for (int i = 0; i < 4; i++) { float ax = weg[2 * i], az = weg[2 * i + 1], bx = weg[(2 * i + 2) % 8], bz = weg[(2 * i + 3) % 8], l = Math.abs(bx - ax) + Math.abs(bz - az); if (s <= l) { float dx = (bx - ax) / l, dz = (bz - az) / l; v2.set(dx, 0, dz); return o.set(ax + dx * s + dz * quer, 0, az + dz * s - dx * quer); } s -= l; } return o.set(weg[0], 0, weg[1]); }

    // ---------------------------------------------------------------- Ablauf
    @Override public void update(GameWorld world, float dt) {
        zeit += dt; boolean an = aktiv(); if (an != war) { war = an; if (an) { strasse(); w.toast("Fasnacht in Block City! Das Handy zeigt dir den Weg.", 7, PINK); AudioSystem.play(w, "auftrag", .8f); } else { for (Narr n : zug) n.removed = true; zug.clear(); if (maske >= 0) w.toast("Die Fasnacht ist vorbei. Die Maske riecht nach Mehlsuppe.", 4, PINK); } }
        if (Netz.zusammen() && (sendeT -= dt) <= 0) { sendeT = 5; Netz.inst.sende("FM|" + (an ? maske : -1)); } if (!an) return; Player c = w.player; lauf = (float) (jetzt() * 1.35 % laenge); punkt(lauf - 7, 0, v); float d = Vector3.dst(v.x, 0, v.z, c.pos.x, 0, c.pos.z); if (fuehrt) { ch.blockcity.nav.Navigator nv = ch.blockcity.nav.Navigator.get(w); if (nv.vonHand) { fuehrt = false; } else if (d < 22) { fuehrt = false; nv.clearWaypoint(); w.toast("Da sind sie! Lauf nebenher und tippe MITSPIELEN.", 5, PINK); } else if ((fuehrT -= dt) <= 0) { fuehrT = 3; nv.setWaypoint(v.x, v.z, "Guggenmusik"); } } boolean nah = d < 170 && w.city.fremd == null; if (!nah && zug.size > 0) { for (Narr n : zug) n.removed = true; zug.clear(); }
        if (nah && zug.size == 0) { int[] a = {0xe03838, 0xf0c030, 0x3080e0, 0x30a050, 0xe060b0, 0xf08030, 0x8040c0, 0x20b0b0}; for (int i = 0; i < LEUTE; i++) { Narr n = new Narr(i, a[i * 3 % 8], a[(i * 5 + 2) % 8]); n.sagt("Narri Narro!", "Wir spielen laut. Schön kommt später.", "Seit drei Tagen wach. Es geht mir hervorragend.", "Wer hat den Schellenbaum gesehen?", "Räppli im Mund gehören dazu."); w.npcs.add(n); zug.add(n); } }
        for (int i = 0; i < zug.size; i++) { Narr n = zug.get(i); punkt(lauf - i / 2 * RAUM - (i > 1 ? 1.4f : 0), i < 1 ? 0 : (i % 2 == 0 ? 1 : -1) * 1.1f + .15f * MathUtils.sin(zeit * 1.3f + i), n.pos); n.pos.y = w.groundHeight(n.pos.x, n.pos.z, w.city.boden(n.pos.x, n.pos.z) + 1.5f); n.yaw = MathUtils.atan2(v2.x, v2.z); n.lauf(w, dt); }
        if (nah && d < 110) AudioSystem.gugge(v.set(v.x, 1, v.z)); if (c.dead) return;
        if (getarnt() && w.wantedLevel > 0) { tarn += dt; if (tarn > 7) { tarn = 0; if (--w.wantedLevel == 0) { ch.blockcity.police.WantedSystem.clear(w); w.toast("Die Polizei sucht jetzt " + (maske == 0 ? "eine Hexe" : "jemanden mit Maske") + ". Davon gibt es heute viele.", 4, GRUEN); } } } else tarn = 0;
        if (spiel >= 0) { spielen(dt); return; } if (zeigen > 0) zeigen -= dt; if (c.vehicle != null || MenuUi.isOpen()) return;
        for (float[] o : ort) if (Vector3.dst2(o[0], 0, o[1], c.pos.x, 0, c.pos.z) < 4.2f * 4.2f) { c.claimAction("MASKEN"); if (w.controls.actionPressed) { w.controls.actionPressed = false; laden(); } return; }
        if (d < 14) { c.claimAction("MITSPIELEN"); if (w.controls.actionPressed) { w.controls.actionPressed = false; spiel = 0; treffer = 0; letzter = -1; wort = "TIPPE IM TAKT"; } }
    }
    /** Alle .6 Sekunden ein Schlag, sechzehn Mal. */
    private void spielen(float dt) {
        float takt = .6f, vor = spiel; spiel += dt; w.player.claimAction("SCHLAG"); int n = Math.round((spiel - 1.8f) / takt); float ab = Math.abs(spiel - 1.8f - n * takt); if (w.controls.actionPressed) { w.controls.actionPressed = false; w.player.punchTimer = .2f; AudioSystem.play(w, "stein", .8f); if (n >= 0 && n < 16 && n != letzter) { letzter = n; if (ab < .09f) { treffer += 2; wort = "PERFEKT"; } else if (ab < .18f) { treffer++; wort = "GUT"; } else wort = "DANEBEN"; } }
        if ((int) ((vor - 1.8f) / takt) != (int) ((spiel - 1.8f) / takt) && spiel > .6f) AudioSystem.play(w, "klack", .7f); if (spiel > 1.8f + 16 * takt + .3f) { spiel = -1; zeigen = 4; int g = treffer * 40; w.addMoney(g, "Guggenmusik"); wort = treffer > 26 ? "DU BIST AUFGENOMMEN!" : treffer > 14 ? "GANZ ORDENTLICH LAUT" : "DAS WAR KUNST"; AudioSystem.play(w, treffer > 14 ? "erfolg" : "gescheitert", .8f); if (treffer > 26) Achievements.gib(w, "Tambour"); }
    }
    private void laden() {
        MenuPanel m = new MenuPanel("Maskenstand"); m.text = "Mit Maske erkennt dich die Polizei nicht. Sterne verschwinden von selber, solange Fasnacht ist."; for (int i = 0; i < MASKE.length; i++) { int k = i; boolean da = (habe >> i & 1) == 1; m.add(MASKE[i], maske == i ? "AN" : da ? "DEINE" : MenuUi.chf(60 + i * 30), q -> { if (!da && !w.spendMoney(60 + k * 30, "Maske")) return; habe |= 1 << k; maske = k; merke(); sendeT = 0; MenuUi.close(); w.toast("Schön hässlich. Steht dir.", 3, PINK); if (habe == 63) Achievements.gib(w, "Maskensammler"); }); } if (maske >= 0) m.add("Maske abnehmen", null, q -> { maske = -1; merke(); sendeT = 0; MenuUi.close(); }); m.add("Berliner essen", MenuUi.chf(4), q -> { if (!w.spendMoney(4, "Berliner")) return; w.player.health = Math.min(w.player.maxHealth, w.player.health + 60); AudioSystem.play(w, "essen", .8f); MenuUi.close(); }).sub = "Heilt, klebt"; m.add("Weiter", null, q -> MenuUi.close()); MenuUi.open(m);
    }

    // ---------------------------------------------------------------- Bild
    private ModelInstance m(Bau b) { return new ModelInstance(b.modell(Bau.matt())); }
    private void bauen() {
        Bau b = new Bau(); masken = new ModelInstance[6]; geraet = new ModelInstance[4]; int haut = 0xd8a070, we = 0xf8f4ec, sw = 0x201c20, ro = 0xe03028, ge = 0xf0c830; // Mitte ist der Kopf
        b.q(0x7a9a50, 0, 0, .02f, .44f, .5f, .44f).q(0x8aaa58, 0, -.04f, .3f, .12f, .12f, .24f).q(0x8aaa58, 0, -.1f, .42f, .08f, .1f, .08f).q(we, .11f, .08f, .25f, .1f, .08f, .02f).q(we, -.11f, .08f, .25f, .1f, .08f, .02f).q(ro, .11f, .08f, .265f, .04f, .05f, .02f).q(ro, -.11f, .08f, .265f, .04f, .05f, .02f).q(sw, 0, -.17f, .25f, .22f, .05f, .02f).q(we, .05f, -.15f, .265f, .04f, .05f, .02f).q(0x5a3a78, 0, .28f, 0, .8f, .06f, .8f).q(0x5a3a78, 0, .42f, 0, .42f, .26f, .42f).q(0x5a3a78, .04f, .62f, -.03f, .24f, .2f, .24f).q(0x5a3a78, .1f, .76f, -.08f, .12f, .14f, .12f).q(0xb0a090, .27f, -.08f, -.05f, .1f, .5f, .36f).q(0xb0a090, -.27f, -.08f, -.05f, .1f, .5f, .36f); b.q(0xb0a090, 0, .03f, -.27f, .52f, .6f, .1f); masken[0] = m(b);
        b.q(we, 0, .02f, 0, .56f, .58f, .54f).q(sw, .12f, .1f, .28f, .1f, .12f, .03f).q(sw, -.12f, .1f, .28f, .1f, .12f, .03f).q(0xf08020, 0, 0, .4f, .1f, .1f, .26f); for (int i = -2; i <= 2; i++) b.q(sw, i * .07f, -.14f + Math.abs(i) * .02f, .28f, .05f, .05f, .03f); b.q(sw, 0, .33f, 0, .72f, .06f, .72f).q(sw, 0, .52f, 0, .46f, .34f, .46f).q(ro, 0, .4f, 0, .48f, .08f, .48f); b.q(we, 0, .03f, -.27f, .52f, .6f, .1f); masken[1] = m(b);
        b.q(we, 0, 0, .02f, .46f, .5f, .46f).q(ro, 0, -.02f, .32f, .14f, .14f, .14f).q(0x3070d0, .12f, .11f, .26f, .1f, .16f, .02f).q(0x3070d0, -.12f, .11f, .26f, .1f, .16f, .02f).q(sw, .12f, .1f, .275f, .05f, .06f, .02f).q(sw, -.12f, .1f, .275f, .05f, .06f, .02f).q(ro, 0, -.15f, .26f, .3f, .08f, .02f).q(0xf07820, .32f, .1f, -.04f, .24f, .36f, .36f).q(0xf07820, -.32f, .1f, -.04f, .24f, .36f, .36f).q(0x40b060, 0, .34f, 0, .3f, .2f, .3f).q(ge, 0, .5f, 0, .18f, .16f, .18f).q(ro, 0, .62f, 0, .12f, .12f, .12f); b.q(we, 0, .03f, -.27f, .52f, .6f, .1f); masken[2] = m(b);
        b.q(we, 0, .04f, 0, .46f, .56f, .46f).q(0xf0a020, 0, -.02f, .33f, .16f, .1f, .24f).q(ro, 0, -.16f, .27f, .1f, .16f, .08f).q(sw, .24f, .1f, .12f, .02f, .09f, .09f).q(sw, -.24f, .1f, .12f, .02f, .09f, .09f); for (int i = 0; i < 4; i++) b.q(ro, 0, .38f + (i == 1 || i == 2 ? .06f : 0), .18f - i * .12f, .08f, .22f, .1f); b.q(we, 0, .03f, -.27f, .52f, .6f, .1f); masken[3] = m(b);
        b.q(haut, 0, 0, .02f, .44f, .5f, .44f).q(sw, .1f, .08f, .25f, .08f, .06f, .02f).q(sw, -.1f, .08f, .25f, .08f, .06f, .02f).q(ro, .14f, -.05f, .25f, .1f, .08f, .02f).q(ro, -.14f, -.05f, .25f, .1f, .08f, .02f).q(sw, 0, -.14f, .25f, .24f, .05f, .02f).q(haut, 0, 0, .29f, .09f, .1f, .1f); for (int s = -1; s <= 1; s += 2) b.q(s > 0 ? ro : 0x3060c0, s * .14f, .3f, -.02f, .28f, .2f, .5f).q(s > 0 ? ro : 0x3060c0, s * .3f, .42f, -.02f, .16f, .3f, .2f).q(s > 0 ? ro : 0x3060c0, s * .42f, .36f, -.02f, .14f, .14f, .16f).q(ge, s * .5f, .26f, -.02f, .12f, .12f, .12f); b.q(sw, 0, .03f, -.27f, .52f, .6f, .1f); masken[4] = m(b);
        b.q(0xe0b088, 0, 0, .02f, .44f, .5f, .46f).q(0x5a3418, .1f, .15f, .26f, .13f, .04f, .02f).q(0x5a3418, -.1f, .15f, .26f, .13f, .04f, .02f).q(sw, .1f, .07f, .26f, .07f, .05f, .02f).q(sw, -.1f, .07f, .26f, .07f, .05f, .02f).q(0x5a3418, 0, -.08f, .27f, .28f, .06f, .04f).q(ro, 0, -.15f, .26f, .12f, .04f, .02f).q(0x6a4a28, 0, .32f, -.02f, .54f, .16f, .54f).q(0x3a7a3a, .2f, .5f, 0, .06f, .4f, .06f).q(0x3a7a3a, -.2f, .5f, 0, .06f, .4f, .06f).q(we, 0, .46f, 0, .3f, .14f, .3f); for (int i = 0; i < 6; i++) b.q(ge, MathUtils.sin(i * 1.05f) * .29f, .22f, MathUtils.cos(i * 1.05f) * .29f, .1f, .1f, .1f); b.q(0x5a3418, 0, .03f, -.27f, .52f, .6f, .1f); masken[5] = m(b);
        b.q(ge, .05f, 1.42f, .45f, .07f, .07f, .7f).q(ge, .05f, 1.42f, .84f, .26f, .26f, .1f).q(0xc89820, .05f, 1.42f, .78f, .16f, .16f, .1f).q(ge, .05f, 1.32f, .4f, .1f, .16f, .22f); geraet[0] = m(b); b.rohr(ro, 0, .72f, .48f, .42f, 1.16f, .42f, 12).rohr(we, 0, 1.16f, .48f, .43f, 1.2f, .43f, 12).rohr(we, 0, .69f, .48f, .43f, .73f, .43f, 12).q(ge, .26f, 1.34f, .5f, .04f, .04f, .5f).q(ge, -.26f, 1.34f, .5f, .04f, .04f, .5f); geraet[1] = m(b); b.rohr(ge, -.34f, 1.1f, -.1f, .16f, 1.85f, .2f, 8).rohr(ge, -.34f, 1.85f, -.1f, .2f, 2.2f, .52f, 10).q(ge, -.1f, 1.15f, .3f, .5f, .16f, .16f).q(ge, .1f, 1.36f, .34f, .1f, .4f, .1f); geraet[2] = m(b); b.rohr(0x3a4048, 0, .6f, .56f, .62f, 1.5f, .62f, 12); b.q(we, 0, 1.05f, .56f, .9f, .5f, 1.26f).q(0x3080e0, 0, 1.05f, .56f, 1.26f, .3f, .5f); geraet[3] = m(b);
        java.util.Random z = new java.util.Random(3); int[] bunt = {ro, ge, 0x3080e0, 0x40b050, 0xe060b0, we}; for (int i = 0; i < 260; i++) { float x = z.nextFloat() * 30 - 15, y = z.nextFloat() * 10, q = z.nextFloat() * 30 - 15, g = .05f + z.nextFloat() * .06f; b.q(bunt[z.nextInt(6)], x, y, q, g, .02f, g); } konfetti = m(b);
        Lichter l = new Lichter(); b.q(0x8a5a34, 0, .5f, .4f, 3.6f, 1, .9f).q(0xa87048, 0, 1.03f, .4f, 3.8f, .08f, 1.1f); for (int s = -1; s <= 1; s += 2) b.q(0x6a4428, s * 1.75f, 1.4f, .8f, .12f, 2.8f, .12f).q(0x6a4428, s * 1.75f, 1.4f, -1, .12f, 2.8f, .12f); for (int i = 0; i < 8; i++) b.q(i % 2 == 0 ? 0xe060b0 : we, -1.75f + i * .5f, 2.85f, -.05f, .5f, .1f, 2.5f).q(i % 2 == 0 ? 0xe060b0 : we, -1.75f + i * .5f, 2.68f, 1.2f, .5f, .3f, .06f); b.q(0x4a2a50, 0, 3.3f, 1.1f, 3.4f, .8f, .1f); l.schrift("MASKEN", 0, 3.05f, 1.1f, .1f, 0xffe060); stand = m(b); standL = l.fertig();
        for (int i = 0; i < 24; i++) { float x = -12 + i, y = 6.4f - 1.4f * (1 - (x / 12) * (x / 12)); b.farbe(bunt[i % 6]).dreieck(x - .35f, y, 0, x, y - .8f, 0, x + .35f, y, 0).dreieck(x + .35f, y, 0, x, y - .8f, 0, x - .35f, y, 0).q(0xe8e8e8, x, y + .02f, 0, 1, .03f, .03f); } for (int s = -1; s <= 1; s += 2) b.rohr(0x5a6068, s * 12, 0, 0, .1f, 6.6f, .08f, 6); girlande = m(b);
    }
    /** Die Maske hängt am Kopfknochen. So nickt, kippt und fällt sie mit der Figur. */
    private void kopf(Character c, int i, RenderContext ctx) {
        if (i < 0 || c.vehicle != null || c.instance == null) return; com.badlogic.gdx.graphics.g3d.model.Node k = c.instance.getNode("head", true);
        if (k != null) masken[i].transform.set(c.instance.transform).mul(k.globalTransform).translate(0, KOPF, 0); else masken[i].transform.setToTranslation(c.pos.x, c.pos.y + 1.62f, c.pos.z).rotateRad(Vector3.Y, c.yaw);
        ctx.batch.render(masken[i], ctx.env); ctx.batch.flush();
    }
    private static final float KOPF = .22f; private ModelInstance ballon; private Array<ModelInstance> ballonL;
    @Override public void render3d(GameWorld world, RenderContext ctx) {
        if (!war || w.city.fremd != null || w.city.keller != null || weg == null) return; if (masken == null) bauen(); Vector3 c = ctx.cam.position; if (maske >= 0 && !w.camera.firstPerson(w) && !w.player.verreist && !w.player.dead) kopf(w.player, maske, ctx); if (Netz.inst != null) for (var e : fremd.entrySet()) { Mitspieler m = Netz.inst.finde(e.getKey()); if (m != null && m.hier(w) && m.pos.dst2(c) < 80 * 80) kopf(m, e.getValue(), ctx); }
        for (Narr n : zug) if (n.pos.dst2(c) < 90 * 90) { float hub = .05f * Math.abs(MathUtils.sin(zeit * 6.2f + n.nr)); kopf(n, n.nr % 6, ctx); ModelInstance g = geraet[n.nr == 0 ? 3 : n.nr % 5 == 0 ? 2 : n.nr % 2 == 0 ? 0 : 1]; g.transform.setToTranslation(n.pos.x, n.pos.y + hub, n.pos.z).rotateRad(Vector3.Y, n.yaw).rotate(Vector3.X, 4 * MathUtils.sin(zeit * 6.2f)); ctx.batch.render(g, ctx.env); ctx.batch.flush(); }
        for (float[] o : ort) if (Vector3.dst2(o[0], 0, o[1], c.x, 0, c.z) < 150 * 150) { stand.transform.setToTranslation(o[0], w.city.boden(o[0], o[1]), o[1]).rotateRad(Vector3.Y, o[2]); ctx.batch.render(stand, ctx.env); for (ModelInstance m : standL) { m.transform.set(stand.transform); ctx.batch.render(m, ctx.env); } ctx.batch.flush(); }
        for (float s = 14; s < laenge; s += 42) { punkt(s, 0, v); if (v.dst2(c.x, 0, c.z) > 160 * 160) continue; girlande.transform.setToTranslation(v.x, w.city.boden(v.x, v.z), v.z).rotateRad(Vector3.Y, MathUtils.atan2(v2.x, v2.z)); ctx.batch.render(girlande, ctx.env); ctx.batch.flush(); }
        punkt(lauf - 7, 0, v); if (ballon == null) { Bau b = new Bau(); b.kugel((x, y, q) -> (int) Math.floor(Math.atan2(x, q) * 8 / Math.PI + 8) % 2 == 0 ? 0xff70b0 : 0xffffff, 0, 0, 0, 3.4f, 1.1f, 16, 12, -1).q(0x8a5a34, 0, -5.4f, 0, 1.4f, 1, 1.4f).q(0xe8e8e8, .6f, -4.2f, .6f, .06f, 1.8f, .06f).q(0xe8e8e8, -.6f, -4.2f, -.6f, .06f, 1.8f, .06f).q(0xe8e8e8, 0, -14, 0, .05f, 17, .05f); for (int s = -1; s <= 1; s += 2) b.q(0x4a2a50, 0, 0, s * 3.62f, 5.4f, 1.4f, .1f); ballon = new ModelInstance(b.modell(Bau.leuchten(.12f, .08f, .1f))); Lichter l = new Lichter(); l.schrift("GUGGE", 0, -.45f, 3.7f, .17f, 0xffe060); ballonL = l.fertig(); }
        if (v.dst2(c.x, 0, c.z) < 420 * 420) { float gier = MathUtils.atan2(c.x - v.x, c.z - v.z) * MathUtils.radiansToDegrees; ballon.transform.setToTranslation(v.x, w.city.boden(v.x, v.z) + 24 + .5f * MathUtils.sin(zeit), v.z).rotate(Vector3.Y, gier); ctx.batch.render(ballon, ctx.env); for (ModelInstance q : ballonL) { q.transform.set(ballon.transform); ctx.batch.render(q, ctx.env); } ctx.batch.flush(); }
        if (v.dst2(c.x, 0, c.z) < 90 * 90) for (int i = 0; i < 2; i++) { float y = 10 - (zeit * 1.6f + i * 10) % 20; konfetti.transform.setToTranslation(v.x + .8f * MathUtils.sin(zeit + i), y, v.z + .8f * MathUtils.cos(zeit * .8f + i)).rotate(Vector3.Y, i * 90 + zeit * 6); ctx.batch.render(konfetti, ctx.env); ctx.batch.flush(); }
    }
    public static void install(GameScreen s) { s.hud.overlays.add(get(s.world)); }
    @Override public void draw(GameWorld world, Hud hud) {
        if (w.paused || hud.hideHud) return; float W = hud.W(), H = hud.H(), s = hud.scale; if (spiel >= 0) { float takt = .6f, x0 = W * .3f, x1 = W * .7f, y = H * .66f; hud.box(x0 - 10 * s, y - 20 * s, x1 - x0 + 20 * s, 54 * s, .1f, .04f, .12f, .86f); hud.box(x0 + 24 * s, y - 12 * s, 5 * s, 24 * s, 1, .9f, .3f, 1); for (int i = 0; i < 16; i++) { float t = 1.8f + i * takt - spiel, x = x0 + 26 * s + t * W * .16f; if (x < x0 || x > x1) continue; boolean weg2 = i <= letzter; hud.box(x - 7 * s, y - 7 * s, 14 * s, 14 * s, weg2 ? .4f : i % 4 == 0 ? 1 : .9f, weg2 ? .4f : i % 4 == 0 ? .4f : .7f, weg2 ? .4f : .9f, 1); } hud.drawText(wort + "   " + treffer, W / 2, y + 28 * s, .8f, GOLD, 1); } else if (zeigen > 0) { hud.drawText(wort, W / 2, H * .68f, 1.2f, PINK, 1); hud.drawText(treffer + " VON 32 PUNKTEN", W / 2, H * .62f, .8f, Color.WHITE, 1); }
    }
    /** Nur für Tests. */
    public String debug(String a) { switch (a) { case "an" -> starten(); case "fern" -> { fuehren(); punkt(lauf + 9, 0, v); w.player.pos.set(v.x - v2.x * 90, 30, v.z - v2.z * 90); w.player.pos.y = w.groundHeight(w.player.pos.x, w.player.pos.z, 60); w.player.yaw = w.camera.yaw = MathUtils.atan2(v2.x, v2.z); w.camera.snapTo(w); } case "hin" -> { strasse(); punkt(lauf + 9, 0, v); w.player.pos.set(v.x, w.groundHeight(v.x, v.z, 9), v.z); w.player.yaw = w.camera.yaw = MathUtils.atan2(-v2.x, -v2.z); w.camera.snapTo(w); } case "stand" -> { w.player.pos.set(ort[0][0] + MathUtils.sin(ort[0][2]) * 5, w.groundHeight(ort[0][0], ort[0][1], 9), ort[0][1] + MathUtils.cos(ort[0][2]) * 5); w.player.yaw = w.camera.yaw = ort[0][2] + MathUtils.PI; w.camera.snapTo(w); } case "spiel" -> { spiel = 0; treffer = 0; letzter = -1; } default -> maske = 0; } return "[FASNACHT] " + a + " aktiv " + aktiv() + " rest " + rest() + " weg " + (weg == null ? "-" : java.util.Arrays.toString(weg)) + " treffer " + treffer + " stern " + w.wantedLevel; }
}
