package ch.blockcity.betrieb;

import ch.blockcity.GameScreen;
import ch.blockcity.GameWorld;
import ch.blockcity.Worlds;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.city.CityMap;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.entity.HumanLook;
import ch.blockcity.missions.Achievements;
import ch.blockcity.missions.MarkerRenderer;
import ch.blockcity.missions.Places;
import ch.blockcity.nav.Navigator;
import ch.blockcity.police.WantedSystem;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.ui.Hud;
import ch.blockcity.world.Statist;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/**
 * Das illegale Geschäft: ein Keller, der fast echte Ware herstellt. Das Lager füllt sich von selber, verkaufen muss ich selber. Wer mehr zahlt, ist gefährlicher.
 * Ein Kurier verkauft auch ohne mich, aber für weniger. Zu viele Verkäufe machen die Polizei neugierig, am Schluss steht sie im Keller.
 */
public final class Hinterzimmer implements GameSystem, Hud.Overlay {
    public static final String PREFS = "blockcity_schwarz"; public static final int KAUF = 12000, STUFEN = 8;
    /** Was die Ware pro Minute wert ist. Billiger im Aufbau als eine Firma und schneller bezahlt, dafür muss ich fahren und oben ist früher Schluss. */
    private static final int[] WERT = {0, 260, 520, 1000, 1900, 3400, 5800, 9200, 14000}, AUSBAU = {0, 0, 9000, 22000, 50000, 110000, 230000, 430000, 800000};
    public static final String[] WARE = {"", "Plastikuhren", "Uhren mit Goldrand", "Fast echte Handtaschen", "Autogramme", "Gemälde, noch feucht", "Vasen von gestern", "Kronjuwelen aus Glas", "Der Mond, in Teilen"};
    /** Wer kauft: Name, Faktor, Risiko, Weg in Metern. */
    public static final String[] KUNDE = {"TOURISTENBUS", "HERR IM REGENMANTEL", "GROSSKUNDE"}; public static final float[] FAKTOR = {1.5f, 2.4f, 3.6f}, RISIKO = {.03f, .1f, .22f}, HITZE = {.08f, .14f, .24f}; private static final int[] WEG = {220, 420, 650};
    private static final float KURIER = .45f, MINUTEN = 4; // so viele Minuten Arbeit passen ins Lager
    private static final Color GOLD = new Color(1, .85f, .3f, 1), GRUEN = new Color(.45f, 1, .6f, 1), ROT = new Color(1, .45f, .4f, 1);
    private final GameWorld w; private final Preferences p; public boolean mein, kurier; public int stufe; public float lager, hitze, zu; private float topf, spar;
    /** Laufender Verkauf: Kunde, Wert, Zeit. */
    public int kunde = -1; private int summe; private float frist, da; private final Vector3 ort = new Vector3(); private Statist figur; private boolean erklaert;

    public static Hinterzimmer get(GameWorld w) { return w.system(Hinterzimmer.class); }
    public Hinterzimmer(GameWorld w) { this.w = w; Preferences q = null; try { q = Gdx.app == null ? null : Gdx.app.getPreferences(Worlds.prefs(PREFS)); } catch (RuntimeException ignored) { } p = q; if (p == null) return; stufe = MathUtils.clamp(p.getInteger("stufe", 0), 0, STUFEN); mein = stufe > 0; kurier = p.getBoolean("kurier", false); lager = p.getFloat("lager", 0); hitze = p.getFloat("hitze", 0); }
    private void merke() { if (p == null) return; p.putInteger("stufe", stufe); p.putBoolean("kurier", kurier); p.putFloat("lager", lager); p.putFloat("hitze", hitze); p.flush(); }

    // ---------------------------------------------------------------- Zahlen
    public int wert() { return WERT[stufe]; }
    /** Wert der Ware, die gerade im Keller liegt. */
    public int ware() { return Math.round(lager * WERT[stufe]); }
    public int voll() { return Math.round(MINUTEN * WERT[stufe]); }
    public int zahlt(int k) { return Math.round(ware() * FAKTOR[k] / 10) * 10; }
    public float risiko(int k) { return Math.min(.75f, RISIKO[k] + hitze * .2f); }
    public int proMinute() { return mein && kurier && zu <= 0 ? Math.round(wert() * KURIER / 10) * 10 : 0; }
    public int kurierPreis() { return Math.max(4000, wert() * 25 / 500 * 500); }
    public int ausbauPreis() { return stufe >= STUFEN ? 0 : AUSBAU[stufe + 1]; }
    public int nachher() { return stufe >= STUFEN ? wert() : WERT[stufe + 1]; }
    /** Volle Hitze kostet so viel, wie der Keller in zwei Minuten herstellt. Selber verkaufen soll sich klar lohnen. */
    public int schmierPreis() { return Math.max(50, Math.round(wert() * 2 * hitze / 10) * 10); }

    // ---------------------------------------------------------------- Knöpfe
    public boolean kaufen() { if (mein || !w.spendMoney(KAUF, "Keller mit Hinterausgang")) return false; mein = true; stufe = 1; lager = 1.5f; hitze = 0; merke(); AudioSystem.play(w, "cash", 1); return true; }
    public boolean ausbauen() { int k = ausbauPreis(); if (k == 0 || !w.spendMoney(k, "Grösserer Keller")) return false; float g = lager * WERT[stufe]; stufe++; lager = g / WERT[stufe]; merke(); AudioSystem.play(w, "erfolg", .8f); w.toast("Neu im Angebot: " + WARE[stufe], 4, GOLD); if (stufe >= 5) Achievements.gib(w, "Fast echt"); return true; }
    public boolean anstellen() { if (kurier || !w.spendMoney(kurierPreis(), "Kurier")) return false; kurier = true; merke(); AudioSystem.play(w, "cash", 1); return true; }
    public boolean schmieren() { if (hitze < .05f || !w.spendMoney(schmierPreis(), "Spende an den Polizeichor")) return false; hitze = 0; merke(); AudioSystem.play(w, "cash", 1); w.toast("Der Polizeichor bedankt sich herzlich und schaut weg.", 4, GRUEN); return true; }
    /** Ware einpacken und zum Kunden fahren. */
    public String verkaufen(int k) {
        if (!mein) return "Zuerst brauchst du den Keller"; if (zu > 0) return "Die Polizei steht im Keller"; if (kunde >= 0) return "Bring zuerst die Ware weg, die du dabei hast"; if (ware() < 100) return "Noch zu wenig Ware"; if (w.wantedLevel > 0) return "Häng zuerst die Polizei ab";
        Vector3 q = w.player.pos; float a = MathUtils.random(MathUtils.PI2); boolean gut = false;
        for (int i = 0; i < 24 && !gut; i++) { float b = a + i * .8f, d = WEG[k] * (1 - i * .025f), x = MathUtils.clamp(q.x + MathUtils.sin(b) * d, 60, CityMap.WORLD_SIZE - 60), z = MathUtils.clamp(q.z + MathUtils.cos(b) * d, 60, CityMap.WORLD_SIZE - 60); Places.nearestWalkable(w.city, x, z, ort); gut = ort.dst2(x, ort.y, z) < 45 * 45 && !w.city.wasser(ort.x, ort.z) && ort.dst2(q) > 120 * 120; }
        if (!gut) return "Hier in der Nähe ist kein Treffpunkt"; ort.y = w.groundHeight(ort.x, ort.z, w.city.boden(ort.x, ort.z) + 1); kunde = k; summe = zahlt(k); lager = 0; frist = 300; da = 0; merke();
        Navigator.get(w).setWaypoint(ort.x, ort.z, KUNDE[k]); AudioSystem.play(w, "auftrag", .8f); w.toast("Koffer gepackt. Der Kunde wartet fünf Minuten auf dich.", 4, GOLD); return null;
    }
    private void schluss() { kunde = -1; if (figur != null) { figur.removed = true; figur = null; } Navigator n = Navigator.get(w); if (n.hasWp && Math.abs(n.wpX - ort.x) + Math.abs(n.wpZ - ort.z) < 2) n.clearWaypoint(); merke(); }

    // ---------------------------------------------------------------- Ablauf
    @Override public void update(GameWorld world, float dt) {
        if (!mein) return; float min = dt / 60; hitze = Math.max(0, hitze - .03f * min);
        if (zu > 0) { zu -= dt; if (zu <= 0) { zu = 0; w.toast("Der Keller läuft wieder. Die Polizei hat alle Uhren für echt gehalten.", 5, GRUEN); } }
        else if (kurier) { topf += wert() * KURIER * min; if (topf >= 50 && (spar += dt) > 4) { spar = 0; int g = (int) topf; topf -= g; w.addMoney(g, null); } }
        if (zu <= 0) lager = Math.min(MINUTEN, lager + min * (kurier ? .6f : 1));
        if ((erinnern -= dt) <= 0) { erinnern = 20; merke(); if (lager >= MINUTEN && !erklaert && kunde < 0) { erklaert = true; w.toast("Dein Keller ist voll. Handy, GESCHÄFTE, SCHWARZMARKT.", 5, GOLD); } if (lager < 1) erklaert = false; }
        if (kunde < 0) return; frist -= dt; var c = w.player; if (c.dead) { w.toast("Der Koffer ist weg. Der Kunde auch.", 4, ROT); schluss(); return; } if (frist <= 0) { w.toast("Der Kunde ist gegangen. Die Ware liegt wieder im Keller.", 4, ROT); lager = Math.min(MINUTEN, summe / FAKTOR[kunde] / wert()); schluss(); return; }
        float d = Vector3.dst(c.pos.x, 0, c.pos.z, ort.x, 0, ort.z); if (d < 90 && figur == null && w.city.fremd == null) aufstellen(); if (figur != null) figur.lauf(w, dt); if (d > 7 || w.city.keller != null) { da = 0; return; }
        if (c.vehicle != null && Math.abs(c.vehicle.speed) > 4) return; if ((da += dt) < 1.1f) return; uebergabe();
    }
    private float erinnern;
    private void aufstellen() {
        figur = kunde == 0 ? new Statist(w, "Reiseleiter Benno", 0xf0a020, 0x3a4a6a, 0xf0c8a0, 0x6a4a2a, HumanLook.SHORT, false, true, false, ort.x, ort.y, ort.z, 0, Statist.REDET) : kunde == 1 ? new Statist(w, "Herr Nebel", 0xb8a878, 0x2a2c30, 0xe8c098, 0x20202a, HumanLook.BALD, true, true, false, ort.x, ort.y, ort.z, 0, Statist.STEHT) : new Statist(w, "Madame Zirkon", 0x20101c, 0x18141c, 0xf0d0b0, 0xe8e8ec, HumanLook.DUTT, false, true, true, ort.x, ort.y, ort.z, 0, Statist.STEHT);
        figur.sagt(kunde == 0 ? new String[]{"Meine Gruppe liebt Andenken!", "Ist das echt? Egal!"} : kunde == 1 ? new String[]{"Psst. Regnet es bei Ihnen auch?", "Ich war nie hier."} : new String[]{"Ich kaufe nur das Beste. Oder das Glitzernde."}); w.npcs.add(figur);
    }
    private void uebergabe() {
        int k = kunde; boolean falle = MathUtils.random() < risiko(k); hitze = Math.min(1, hitze + HITZE[k]);
        if (falle) { lager = Math.min(MINUTEN, lager + summe / FAKTOR[k] / wert() / 2); w.toast("Zivilfahndung! Lauf! Die halbe Ware hast du noch.", 5, ROT); AudioSystem.play(w, "gescheitert", 1); w.wantedLevel = Math.max(w.wantedLevel, k == 2 ? 3 : 2); WantedSystem ws = WantedSystem.get(w); if (ws != null) { ws.heat = Math.max(ws.heat, w.wantedLevel); ws.lastX = ort.x; ws.lastZ = ort.z; } if (figur != null) ch.blockcity.npc.Sprechblasen.sag(w, figur, "Hände hoch! Das ist Plastik!", true); }
        else { w.addMoney(summe, WARE[stufe]); AudioSystem.play(w, "cash", 1); w.toast(new String[]{"Die Reisegruppe ist begeistert.", "Der Herr verschwindet im Nebel. Es ist gar kein Nebel.", "Madame Zirkon nickt. Das ist ein gutes Zeichen."}[k], 4, GRUEN); Achievements.gib(w, "Kofferträger"); }
        Statist f = figur; figur = null; schluss(); if (f != null) weg = f; wegT = 6; if (hitze >= 1) razzia();
    }
    private Statist weg; private float wegT;
    private void razzia() { zu = 150; lager = 0; hitze = .35f; w.toast("Razzia im Keller! Zweieinhalb Minuten steht alles still.", 6, ROT); AudioSystem.play(w, "gong", .9f); merke(); }

    @Override public void render3d(GameWorld world, RenderContext ctx) {
        if (weg != null && (wegT -= Math.min(.05f, Gdx.graphics.getDeltaTime())) <= 0) { weg.removed = true; weg = null; }
        if (kunde >= 0 && w.city.fremd == null && w.city.keller == null && ort.dst2(ctx.cam.position) < 300 * 300) { MarkerRenderer.get().groundRing(ctx, ort.x, ort.y + .1f, ort.z, 5, GOLD); }
    }
    public static void install(GameScreen s) { s.hud.overlays.add(get(s.world)); }
    @Override public void draw(GameWorld world, Hud hud) {
        if (kunde < 0 || w.paused || hud.hideHud || ch.blockcity.activities.PhoneHud.istOffen()) return; float W = hud.W(), H = hud.H(), s = hud.scale; int r = Math.round(risiko(kunde) * 100), sek = (int) frist; String t = "KOFFER FÜR CHF " + summe + "   RISIKO " + r + " %   " + sek / 60 + ":" + (sek % 60 < 10 ? "0" : "") + sek % 60; float b = hud.textWidth(t, .85f) + 18 * s, y = H * .045f; hud.box(W / 2 - b / 2, y, b, 20 * s, .05f, .07f, .1f, .8f); hud.drawText(t, W / 2, y + 10 * s + hud.textHeight(.85f) / 2, .85f, GOLD, 1);
    }
    /** Nur für Tests. */
    public String debug(String a) { switch (a) { case "kauf" -> { w.addMoney(KAUF, null); kaufen(); } case "voll" -> lager = MINUTEN; case "hin" -> { w.player.pos.set(ort.x + 1.5f, ort.y, ort.z + 1); w.camera.snapTo(w); } case "heiss" -> hitze = .9f; case "razzia" -> razzia(); case "kurier" -> kurier = true; case "stufe" -> stufe++; default -> { if (a.length() == 1) System.out.println("[SCHWARZ] " + verkaufen(a.charAt(0) - '0')); } } return "[SCHWARZ] " + a + " stufe " + stufe + " lager " + lager + " ware " + ware() + " hitze " + hitze + " kunde " + kunde + " geld " + w.money + " sterne " + w.wantedLevel + " zu " + zu; }
}
