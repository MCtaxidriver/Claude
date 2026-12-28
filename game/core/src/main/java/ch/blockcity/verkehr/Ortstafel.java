package ch.blockcity.verkehr;

import ch.blockcity.GameScreen;
import ch.blockcity.GameWorld;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;

/** Grosser Ortsname, sobald ich in einen Ort komme. So merke ich, dass ich gereist bin. */
public final class Ortstafel implements GameSystem, Hud.Overlay {
    /** Name, Mitte, Radius und ein Satz. */
    static final Object[][] ORTE = {{"BLOCK CITY", 2090f, 2080f, 900f, "DIE HAUPTSTADT. HIER IST IMMER STAU"}, {"WALDINSEL", 790f, 820f, 430f, "MEHR BÄUME ALS EINWOHNER"}, {"WÜSTENINSEL", 3630f, 1690f, 380f, "SAND BIS IN DIE SOCKEN"}, {"PALMENHAIN", 3210f, 3310f, 400f, "STRAND, SONNE, GLACE"}, {"FLUGHAFEN", 3130f, 640f, 420f, "BITTE NICHT WINKEN"}, {"SEEBURG", 5080f, 1530f, 760f, "STADT AM SEE, MIT CASINO"}, {"VILLENHÜGEL", 5100f, 560f, 560f, "HIER KLINGELT MAN NICHT, MAN WIRD ANGEKÜNDIGT"}, {"HOCHWIL", 6620f, 1360f, 620f, "HOCHHÄUSER AM MEER"}, {"FELSENBLICK", 5880f, 2830f, 330f, "TIEF DURCHATMEN"}, {"SCHNEEHORN", 6520f, 3560f, 620f, "BERGDORF AUF 1700 METERN"}, {"TANNFELS", 4780f, 3440f, 480f, "TANNEN, FELSEN, FERTIG"}, {"EISENAU", 3560f, 4930f, 640f, "HIER WIRD GEARBEITET"}, {"KORNRIED", 5120f, 5200f, 620f, "ÄCKER, SO WEIT DU SCHAUST"}, {"WESTFELD", 1380f, 5300f, 720f, "FLUGPLATZ UND WEITES LAND"}, {"WINDPARK", 480f, 4600f, 420f, "ES ZIEHT EIN WENIG"}, {"WEHRAU", 3520f, 6440f, 520f, "SPERRGEBIET. FOTOS NUR VON HINTEN"}, {"KURVENTAL", 5080f, 6600f, 620f, "RENNSTRECKE UND REIFENGERUCH"}, {"RAKETENKAP", 6420f, 6420f, 420f, "NÄCHSTER HALT: MOND"}};
    private static final Color GOLD = new Color(1, .85f, .3f, 1), GRAU = new Color(.9f, .92f, .96f, 1); private final GameWorld w; private int ort = -1, zeigt = -1; private float zeit, takt; private final float[] zuletzt = new float[ORTE.length];
    public Ortstafel(GameWorld w) { this.w = w; java.util.Arrays.fill(zuletzt, -999); }
    public static Ortstafel get(GameWorld w) { return w.system(Ortstafel.class); }
    /** Steht gerade gross ein Ortsname oben im Bild? */
    public boolean zeigtTitel() { return zeit > 0 && zeigt >= 0; }
    /** Der Ort, der dieser Stelle am nächsten liegt. */
    public static String name(GameWorld w, float x, float z) { int b = 0; float bd = 1e18f; for (int i = 0; i < ORTE.length; i++) { float dx = (Float) ORTE[i][1] - x, dz = (Float) ORTE[i][2] - z, d = (float) Math.sqrt(dx * dx + dz * dz) - (Float) ORTE[i][3]; if (d < bd) { bd = d; b = i; } } return (String) ORTE[b][0]; }
    private static int bei(float x, float z) { int b = -1; float bd = 1; for (int i = 0; i < ORTE.length; i++) { float r = (Float) ORTE[i][3], d = ((Float) ORTE[i][1] - x) * ((Float) ORTE[i][1] - x) + ((Float) ORTE[i][2] - z) * ((Float) ORTE[i][2] - z); d /= r * r; if (d < bd) { bd = d; b = i; } } return b; }
    @Override public void update(GameWorld world, float dt) {
        if (zeit > 0) zeit -= dt; if ((takt -= dt) > 0) return; takt = .4f; var p = w.player; if (p.dead || w.city.fremd != null || w.city.keller != null || p.pos.y > 260 || Netzplan.get(w).karte.laeuft()) return; int b = bei(p.pos.x, p.pos.z); if (b < 0 || b == ort) return; ort = b; if (w.time < 6 || w.time - zuletzt[b] < 150) { zuletzt[b] = w.time; return; } zuletzt[b] = w.time; zeigt = b; zeit = 4.6f;
    }
    public static void install(GameScreen s) { s.hud.overlays.add(get(s.world)); }
    @Override public void draw(GameWorld world, Hud hud) {
        if (zeit <= 0 || zeigt < 0 || w.paused || hud.hideHud || ch.blockcity.activities.PhoneHud.istOffen() || w.city.fremd != null || Netzplan.get(w).karte.laeuft()) return; float W = hud.W(), H = hud.H(), s = hud.scale, a = Math.min(1, Math.min(zeit * 1.6f, (4.6f - zeit) * 2.5f)), g = 1.45f; boolean faehrt = w.player.vehicle != null; String n = (String) ORTE[zeigt][0], t = (String) ORTE[zeigt][4]; float b = Math.max(hud.textWidth(n, g), faehrt ? 0 : hud.textWidth(t, .6f)) + 26 * s, th = hud.textHeight(g), y = H - hud.textHeight(1.4f) - 20 * s + 14 * s * (1 - a); // oben im Himmel, die Strasse bleibt frei
        if (!faehrt) hud.box(W / 2 - b / 2, y - th - 22 * s, b, th + 28 * s, .03f, .05f, .09f, .4f * a); hud.box(W / 2 - b * .3f, y - th - (faehrt ? 7 : 21) * s, b * .6f, 2 * s, 1, .85f, .3f, a); GOLD.a = a; GRAU.a = a; hud.drawText(n, W / 2, y, g, GOLD, 1); if (!faehrt) hud.drawText(t, W / 2, y - th - 6 * s, .6f, GRAU, 1); GOLD.a = GRAU.a = 1;
    }
}
