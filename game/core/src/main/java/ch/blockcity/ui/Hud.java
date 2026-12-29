package ch.blockcity.ui;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.input.TouchControls;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;

/**
 * 2D-Oberfläche: Geld, Gesundheit, Fahndungssterne, Meldungen, Minimap, Touch-Knöpfe, grosse Karte.
 * Andere Module können über overlays eigene HUD-Elemente zeichnen (z.B. Missionstext, Shop-Menü).
 */
public class Hud implements Disposable {
    public interface Overlay {
        /** Wird zwischen batch.begin/end NICHT aufgerufen: selbst begin/end machen. */
        void draw(GameWorld w, Hud hud);
        /** Zeige ich das auch auf dem Mond und in der Raumstation? */
        default boolean zeigtImAll() { return false; }
    }

    public final SpriteBatch batch = new SpriteBatch();
    public final ShapeRenderer shapes = new ShapeRenderer();
    public final BitmapFont font = new BitmapFont();
    public final GlyphLayout layout = new GlyphLayout();
    public final OrthographicCamera cam = new OrthographicCamera();
    public final Array<Overlay> overlays = new Array<>();
    public Texture mapTexture;
    private Pixmap mapPixmap;
    public boolean showBigMap;
    /** Zusätzliche Kartenmarker (z.B. Missionsziel). Werden von Systemen pro Frame gesetzt und vom HUD geleert. */
    public final Array<float[]> markers = new Array<>(); // {x, z, r, g, b}
    public float scale = 1f;
    /** Blockschrift (nur Grossbuchstaben + Umlaute), siehe drawText. */
    public final PixelFont pf = new PixelFont();
    /** Menüs setzen das, um Spiel-HUD (Balken, Knöpfe, Minimap) auszublenden. */
    public boolean hideHud;
    private final TouchControls touch;
    private final Color tmpC = new Color();
    /** Wiederverwendbare Farbe fuer Overlays (kein Allokieren pro Frame). */
    public final Color tmpColor = new Color();
    private static final Color SHADOW = new Color(0f, 0f, 0f, 0.75f);
    private final StringBuilder sb = new StringBuilder(32);
    private double shownMoney = Float.NaN;
    private int moneyShownInt = Integer.MIN_VALUE;
    private String moneyStr = "";
    private int lastSpeed = -1; private String speedStr = "0";
    private int lastFps = -1; private String fpsStr = "";
    private final float[] starV = new float[20];

    public Hud(GameWorld w, TouchControls touch) {
        this.touch = touch;
        // Nearest + ganzzahlige Skalierung: scharf statt verwaschen
        font.getRegion().getTexture().setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        buildMapTexture(w);
    }

    /** Texturaufloesung relativ zur Zellenkarte (2 = 1024x1024). */
    public static final int MAPRES = 1;

    /** Hänge bekommen Licht von links oben, hohe Gipfel werden hell. */
    private static int mapColor(GameWorld w, int x, int z) {
        int c = grundfarbe(w, x, z);
        ch.blockcity.city.Gelaende g = w.city.gelaende;
        if (g == null || !CityMap.inside(x, z) || g.flach(x, z) || w.city.isRoad(x, z)) return c;
        if (g.wegzellen.get(CityMap.idx(x, z))) return 0xe0b878ff;
        float h = g.mitte(x, z), s = Math.max(-.5f, Math.min(.5f, (g.gx(x, z) + g.gz(x, z)) * .55f));
        if (h > 50) c = tint(c, h > 86 ? 0xf4f6fa : 0x8c8c88, Math.min(.85f, (h - 50) / 40));
        return s > 0 ? tint(c, 0xffffff, s) : tint(c, 0x101820, -s);
    }

    private static int grundfarbe(GameWorld w, int x, int z) {
        byte t = w.city.tile(x, z);
        switch (t) {
            case CityMap.ROAD: return 0xece6d2ff;
            case CityMap.SIDEWALK: return 0xb4b0a4ff;
            case CityMap.BUILDING:
                if (x>520 && z>270 && z<510 && "Rock".equals(w.city.buildings.get(w.city.buildingId[CityMap.idx(x,z)]).name))
                    return w.city.heightAt(x,z)>60 ? 0xdddde3ff : 0x667673ff;
                return 0x8f8b86ff;
            case CityMap.WATER: return 0x2a6ab0ff;
            case CityMap.BEACH: return 0xe8d8a0ff;
            case CityMap.PARK: case CityMap.TREE: { byte d = w.city.district[CityMap.idx(x, z)]; return d == CityMap.D_FOREST ? 0x2f6a30ff : d == CityMap.D_DESERT ? 0xc8a060ff : 0x4a9a40ff; }
            case CityMap.FELDWEG: case CityMap.SCHLEPPER: return 0xcfb283ff;
            case CityMap.HECKE: return 0x42642dff;
            case CityMap.BADESTRAND: return 0xedd599ff;
            case CityMap.AUSSICHT: return 0xbd936bff;
            case CityMap.GLEIS: return 0x685b52ff;
            case CityMap.WERKHOF: return 0x908982ff;
            case CityMap.RUNWAY: return 0x282d39ff;
            case CityMap.ROLLWEG: case CityMap.VORFELD: return 0x768696ff;
            case CityMap.PARKPLATZ: return 0x9a9eacff;
            case CityMap.HOF: case CityMap.EINFAHRT: return 0x767989ff;
            case CityMap.PLAZA: return 0xc4bca8ff;
            case CityMap.BRIDGE: return 0xf0b050ff;
            case CityMap.LOT: return 0x7aa062ff;
            default: {
                byte dd = w.city.district[CityMap.idx(x, z)];
                if (dd >= CityMap.D_ACKER && dd<=CityMap.D_BRACHE) return CityMap.ackerfarbe(dd);
                return dd == CityMap.D_DESERT ? 0xd8b070ff : dd == CityMap.D_FOREST ? 0x3a7a3aff : dd == CityMap.D_RESORT ? 0x80b858ff : 0x6a9a58ff;
            }
        }
    }

    /** RGBA8888 c Richtung rgb mischen (Anteil f). */
    private static int tint(int c, int rgb, float f) {
        int r = (c >>> 24) & 255, g = (c >>> 16) & 255, b = (c >>> 8) & 255;
        r += (int) ((((rgb >> 16) & 255) - r) * f); g += (int) ((((rgb >> 8) & 255) - g) * f); b += (int) (((rgb & 255) - b) * f);
        return (r << 24) | (g << 16) | (b << 8) | (c & 255);
    }

    public void buildMapTexture(GameWorld w) {
        if (mapTexture != null) mapTexture.dispose();
        int n = CityMap.SIZE * MAPRES;
        Pixmap pm = new Pixmap(n, n, Pixmap.Format.RGBA8888);
        // Alles in einen Puffer und erst dann ins Bild, einzelne Pixel sind im Browser quälend langsam
        java.nio.ByteBuffer farben = com.badlogic.gdx.utils.BufferUtils.newByteBuffer(n * n * 4);
        farben.order(java.nio.ByteOrder.BIG_ENDIAN);
        for (int z = 0; z < CityMap.SIZE; z++)
            for (int x = 0; x < CityMap.SIZE; x++) {
                int c = mapColor(w, x, z);
                byte tt = w.city.tile(x, z);
                if (tt != CityMap.WATER && tt != CityMap.BRIDGE) { // Bandenrevier: Karte leicht in Bandenfarbe tönen
                    int g = ch.blockcity.activities.Gangs.gangOfDistrict(w.city.district[CityMap.idx(x, z)]);
                    if (g >= 0) c = tint(c, ch.blockcity.activities.Gangs.MAP_COLORS[g], 0.28f);
                }
                for (int dz = 0; dz < MAPRES; dz++) for (int dx = 0; dx < MAPRES; dx++) farben.putInt(((z * MAPRES + dz) * n + x * MAPRES + dx) * 4, c);
            }
        pm.setPixels(farben);
        // managed=true: Pixmap bleibt erhalten, damit die Textur nach GL-Kontextverlust (Android Pause/Resume) neu geladen wird
        if (mapPixmap != null) mapPixmap.dispose();
        mapPixmap = pm;
        mapTexture = new Texture(new com.badlogic.gdx.graphics.glutils.PixmapTextureData(pm, null, true, false, true));
        mapTexture.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear);
    }

    public void resize(int width, int height) {
        cam.setToOrtho(false, width, height);
        scale = height / 400f;
        font.getData().setScale(Math.max(1, Math.round(scale * 1.1f)));
        touch.layout();
    }

    public void begin() {
        cam.update();
        batch.setProjectionMatrix(cam.combined);
        shapes.setProjectionMatrix(cam.combined);
    }

    /** Hinweis mittig unten (Laeden/Garage), in Blockschrift mit Kasten; darf mit oder ohne laufenden Batch aufgerufen werden. */
    public void drawHint(String text, float r, float g, float b) {
        if (text == null || text.isEmpty()) return;
        float s = scale, size = 0.8f, th = textHeight(size), pad = 6 * s;
        float tw = textWidth(text, size), cx = W() / 2f, top = H() * 0.2f;
        box(cx - tw / 2 - pad, top - th - pad, tw + 2 * pad, th + 2 * pad, 0, 0, 0, 0.55f);
        drawText(text, cx, top, size, tmpColor.set(r, g, b, 1f), 1);
    }

    public float safeX() { return touch.safeX; }
    /** Rechte Kante von Geld und Sternen: zu Fuss links vom Waffenfeld, im Fahrzeug neben Pause. */
    public float moneyX() { return W() - touch.safeX - (touch.inVehicle && !touch.mitfahrt ? 0.15f : 0.56f) * H(); }
    public float W() { return Gdx.graphics.getWidth(); }
    public float H() { return Gdx.graphics.getHeight(); }

    /**
     * Text in Blockschrift mit dunklem Schatten. x/y: y = Oberkante des Textes. align: 0 = links, 1 = zentriert, 2 = rechts
     * (Align.center/Align.right werden auch akzeptiert). sizeMul 1 = normale Grösse. Darf mit oder ohne laufenden Batch aufgerufen werden.
     */
    private static final java.util.HashMap<String, String> GELD = new java.util.HashMap<>();
    private static final java.util.regex.Pattern HINTEN = java.util.regex.Pattern.compile("(?<![\\w'\\-.])([+-]?)(\\d[\\d']*) CHF\\b"), GROSS = java.util.regex.Pattern.compile("CHF (-?)(\\d{4,})(?![\\d'])");
    /** Geld steht überall gleich da: CHF 1'500. Egal wie es im Text geschrieben ist. */
    public static String geld(String s) {
        if (s == null || s.length() < 5 || !s.contains("CHF")) return s; String g = GELD.get(s); if (g != null) return g; g = HINTEN.matcher(s).replaceAll("$1CHF $2"); java.util.regex.Matcher m = GROSS.matcher(g); StringBuffer b = new StringBuffer(); while (m.find()) { String z = m.group(2); StringBuilder q = new StringBuilder(z); for (int i = z.length() - 3; i > 0; i -= 3) q.insert(i, '\''); m.appendReplacement(b, "CHF " + m.group(1) + q); } m.appendTail(b); g = b.toString(); if (GELD.size() > 600) GELD.clear(); GELD.put(s, g); return g;
    }
    public void drawText(String s, float x, float y, float sizeMul, Color c, int align) {
        if (s == null || s.isEmpty()) return; s = geld(Sprache.t(s));
        int px = PixelFont.px(scale, sizeMul);
        float wd = pf.width(s, px);
        if (align == 1 || align == Align.center) x -= wd / 2; else if (align == 2 || align == Align.right) x -= wd;
        x = Math.round(x); y = Math.round(y);
        boolean was = batch.isDrawing();
        if (!was) batch.begin();
        float so = Math.max(1, px / 2);
        pf.draw(batch, s, x + so, y - so, px, SHADOW, c.a);
        pf.draw(batch, s, x, y, px, c, 1f);
        batch.setColor(1, 1, 1, 1);
        if (!was) batch.end();
    }

    public float textWidth(String s, float sizeMul) { return pf.width(geld(Sprache.t(s)), PixelFont.px(scale, sizeMul)); }
    /** Für Text, der schon übersetzt ist und gerade umgebrochen wird. */
    public float rohBreite(String s, float sizeMul) { return pf.width(geld(s), PixelFont.px(scale, sizeMul)); }
    public float textHeight(float sizeMul) { return pf.height(PixelFont.px(scale, sizeMul)); }

    /** Halbtransparenter dunkler Kasten (Shapes laufen nicht -> selbst begin/end). */
    public void box(float x, float y, float w, float h, float r, float g, float b, float a) {
        boolean wasB = batch.isDrawing();
        if (wasB) batch.end();
        Gdx.gl.glEnable(GL20.GL_BLEND);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        shapes.setColor(r, g, b, a);
        float c = Math.min(3 * scale, Math.min(w, h) / 4);
        shapes.rect(x + c, y, w - 2 * c, h); shapes.rect(x, y + c, w, h - 2 * c);
        shapes.end();
        if (wasB) batch.begin();
    }

    public static void fmtMoney(StringBuilder sb, int v) {
        sb.setLength(0);
        sb.append("CHF ");
        if (v < 0) { sb.append('-'); v = -v; }
        int start = sb.length();
        sb.append(v);
        for (int i = sb.length() - 3; i > start; i -= 3) sb.insert(i, '\'');
    }

    public void render(GameWorld w) {
        begin();
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        float W = W(), H = H(), s = scale;
        float dt = Math.min(Gdx.graphics.getDeltaTime(), 0.1f);

        ch.blockcity.weltraum.Weltraum all = ch.blockcity.weltraum.Weltraum.get(w);
        boolean imAll = w.city.fremd != null, kino = all != null && all.kino();
        if (!hideHud && !kino) {
            // Geld zählt hoch/runter
            if (Double.isNaN(shownMoney)) shownMoney = w.money;
            float diff = (float) (w.money - shownMoney);
            if (diff != 0) {
                float step = Math.max(Math.abs(diff) * 5f, 40f) * dt;
                if (Math.abs(diff) <= step) shownMoney = w.money; else shownMoney += Math.signum(diff) * step;
            }
            int mi = (int) Math.round(shownMoney);
            if (mi != moneyShownInt) { moneyShownInt = mi; fmtMoney(sb, mi); moneyStr = sb.toString(); }

            // Balken und Touch-Knöpfe
            shapes.begin(ShapeRenderer.ShapeType.Filled);
            ch.blockcity.combat.CombatHud.fernrohr(w, shapes, W, H, s); // zuerst, damit alle Knöpfe darüber liegen
            // Balken unter der Minimap: Leben (rot) + Weste (blau) nebeneinander, darunter Fahrzeug-Leben (orange)
            float msz = 95 * s, bx = Math.max(10 * s, touch.safeX), by = H - 30 * s - msz - 36 * s, bh = 8 * s;
            boolean arm = w.player.armor > 0;
            float bw = arm ? 60 * s : msz;
            shapes.setColor(0, 0, 0, 0.55f); shapes.rect(bx - 2, by - 2, bw + 4, bh + 4);
            float hp = Math.max(0f, Math.min(1f, w.player.health / w.player.maxHealth));
            shapes.setColor(hp < 0.3f ? 1f : 0.9f, 0.15f, 0.15f, 0.95f); shapes.rect(bx, by, bw * hp, bh);
            shapes.setColor(1f, 0.45f, 0.45f, 0.5f); shapes.rect(bx, by + bh * 0.55f, bw * hp, bh * 0.25f);
            if (arm) {
                float ax = bx + bw + 6 * s, aw = msz - bw - 6 * s;
                shapes.setColor(0, 0, 0, 0.55f); shapes.rect(ax - 2, by - 2, aw + 4, bh + 4);
                shapes.setColor(0.3f, 0.6f, 1f, 0.95f); shapes.rect(ax, by, aw * Math.min(1f, w.player.armor / 100f), bh);
            }
            Vehicle cv = w.player.vehicle;
            if (cv != null && !cv.isAircraft()) {
                float cy2 = by - bh - 6 * s;
                float chp = cv.maxHealth > 0 ? Math.max(0f, Math.min(1f, cv.health / cv.maxHealth)) : 1f;
                shapes.setColor(0, 0, 0, 0.55f); shapes.rect(bx - 2, cy2 - 2, msz + 4, bh + 4);
                shapes.setColor(1f, chp < 0.3f ? 0.35f : 0.6f, 0.1f, 0.95f); shapes.rect(bx, cy2, msz * chp, bh);
                shapes.setColor(1f, 0.85f, 0.5f, 0.45f); shapes.rect(bx, cy2 + bh * 0.55f, msz * chp, bh * 0.25f);
            }
            for (int i = 0; i < touch.buttons.size; i++) {
                TouchControls.TouchButton b = touch.buttons.get(i);
                if (!touch.active(b) || b.icon == TouchControls.ICON_PANEL) continue;
                drawTouchButton(b, s);
            }
            if (touch.driveMode || touch.mitfahrt) {
                // keine Joystick-Markierung im Fahrzeug
            } else if (touch.joyPointer >= 0) {
                shapes.setColor(1, 1, 1, 0.18f); shapes.circle(touch.joyOriginX, touch.joyOriginY, touch.joyRadius, 32);
                shapes.setColor(1, 1, 1, 0.45f);
                float dx = touch.joyX - touch.joyOriginX, dy = touch.joyY - touch.joyOriginY;
                float l = (float) Math.sqrt(dx * dx + dy * dy);
                if (l > touch.joyRadius) { dx *= touch.joyRadius / l; dy *= touch.joyRadius / l; }
                shapes.circle(touch.joyOriginX + dx, touch.joyOriginY + dy, touch.joyRadius * 0.4f, 24);
            } else {
                shapes.setColor(1, 1, 1, 0.08f); shapes.circle(0.2f * H, 0.25f * H, touch.joyRadius, 32);
            }
            // Fahndungssterne
            for (int i = 0; i < 5; i++) {
                float sx = moneyX() - (20 + i * 18) * s, sy = H - 40 * s;
                if (i < w.wantedLevel) shapes.setColor(1f, 0.85f, 0.1f, 1f); else shapes.setColor(1, 1, 1, 0.15f);
                star(sx, sy, 7 * s);
            }
            // Meldungen: dunkle Kästen hinter dem Text
            float ty = H * 0.78f;
            int tpx = PixelFont.px(s, 0.9f);
            float th = pf.height(tpx);
            for (int i = 0; i < Math.min(GameWorld.MELDUNGEN, w.toasts.size); i++) {
                GameWorld.Toast t = w.toasts.get(i);
                float pad = 6 * s; String[] z = zeilen(t.text); float gr = meldungGroesse(z), tw = 0, zh = textHeight(gr), hoch = z.length * zh * 1.35f - zh * .35f; for (String q : z) tw = Math.max(tw, textWidth(q, gr));
                shapes.setColor(.05f, .07f, .1f, 0.8f * Math.min(1f, t.time * 2f)); float ec = 3 * s, kx = (W - tw) / 2 - pad * 1.4f, ky = ty - hoch - pad * .8f, kb = tw + 2.8f * pad, kh = hoch + pad * 1.6f;
                shapes.rect(kx + ec, ky, kb - 2 * ec, kh); shapes.rect(kx, ky + ec, ec, kh - 2 * ec); shapes.rect(kx + kb - ec, ky + ec, ec, kh - 2 * ec);
                ty -= hoch + pad * 2.6f;
            }
            // Tacho (Rundinstrument)
            Vehicle pv = w.player.vehicle;
            if (pv != null) {
                int kmh = Math.round(Math.abs(pv.speed) * 3.6f);
                if (kmh != lastSpeed) { lastSpeed = kmh; speedStr = Integer.toString(kmh); }
                drawSpeedo(pv, kmh, touch.driveMode, s);
            }
            shapes.end();

            if (!imAll) drawMinimap(w); else { float g = 95 * s; touch.mapHitS = 0; if (!all.imFlug()) all.radar(this, Math.max(10 * s, touch.safeX), H - 30 * s - g, g); }

            batch.begin();
            { // Balken beschriften, damit klar ist, was was ist
                float th2 = textHeight(.5f), my = by + bh / 2 + th2 / 2; drawText("LEBEN", bx + 3 * s, my, .5f, tmpC.set(1, 1, 1, .95f), 0); if (arm) drawText("WESTE", bx + 68 * s, my, .5f, tmpC.set(1, 1, 1, .95f), 0); Vehicle v = w.player.vehicle; if (v != null && !v.isAircraft()) drawText("FAHRZEUG", bx + 3 * s, my - bh - 6 * s, .5f, tmpC.set(1, 1, 1, .95f), 0);
            }
            drawText(moneyStr, moneyX(), H - 8 * s, 1.25f, tmpC.set(0.4f, 1f, 0.45f, 1f), 2);
            for (int i = 0; i < touch.buttons.size; i++) {
                TouchControls.TouchButton b = touch.buttons.get(i);
                if (!touch.active(b)) continue;
                if (b.label == null || b.label.isEmpty()) continue;
                float ls = b.rw > 0 ? 0.85f : (b.label.length() > 7 ? 0.55f : 0.65f);
                float tp = pf.height(PixelFont.px(s, ls));
                if (b.icon == TouchControls.ICON_DOOR && b.rw <= 0) {
                    drawText(b.label, b.x, b.y - b.radius - 4 * s, 0.6f, tmpC.set(1, 1, 1, 0.95f), 1);
                    continue;
                }
                drawText(b.label, b.x, b.rw > 0 ? b.y - b.rh * 0.45f + tp / 2 : b.y + tp / 2, ls, tmpC.set(1, 1, 1, 0.95f), 1);
            }
            ty = H * 0.78f;
            for (int i = 0; i < Math.min(GameWorld.MELDUNGEN, w.toasts.size); i++) {
                GameWorld.Toast t = w.toasts.get(i);
                tmpC.set(t.color.r, t.color.g, t.color.b, Math.min(1f, t.time * 2f));
                String[] z = zeilen(t.text); float gr = meldungGroesse(z), zh = textHeight(gr); for (int k = 0; k < z.length; k++) drawText(z[k], W / 2, ty - k * zh * 1.35f, gr, tmpC, 1);
                ty -= z.length * zh * 1.35f - zh * .35f + 6 * s * 2.6f;
            }
            if (pv != null && (touch.driveMode || touch.mitfahrt)) {
                if (radioW > 0) drawText(ch.blockcity.audio.AudioSystem.radioName(), radioX + radioW / 2, radioY + radioH * 0.8f, 0.6f, ch.blockcity.audio.AudioSystem.radioAn() ? tmpC.set(0.6f, 1f, 0.85f, 1) : tmpC.set(0.6f, 0.65f, 0.7f, 1), 1);
            }
            if (pv != null && touch.driveMode) {
                drawText(speedStr, spX, spY - 0.22f * 0.1f * H() * 1.0f, 1.2f, tmpC.set(1, 1, 1, 1), 1);
                drawText("KM/H", spX, spY - 0.1f * H() * 0.62f, 0.5f, tmpC.set(0.75f, 0.8f, 0.85f, 1), 1);
            }
            if (Settings.showFps) {
                int fps = Gdx.graphics.getFramesPerSecond();
                if (fps != lastFps) { lastFps = fps; fpsStr = "FPS " + fps; }
                drawText(fpsStr, 6 * s, 6 * s + pf.height(PixelFont.px(s, 0.7f)), 0.7f, tmpC.set(1, 1, 0.5f, 1), 0);
            }
            if (w.player.dead) {
                drawText("AUSGESCHALTET", W / 2, H / 2 + 20 * s, 2.2f, tmpC.set(1, 0.2f, 0.2f, 1), 1);
            }
            batch.end();
        }

        for (int i = 0; i < overlays.size; i++) if (!imAll && !kino || overlays.get(i).zeigtImAll()) overlays.get(i).draw(w, this);
        markers.clear();
    }

    public void text(String s, float x, float y, boolean alignRight) {
        if (alignRight) { layout.setText(font, s); x -= layout.width; }
        font.draw(batch, s, x, y);
    }

    public boolean isDriveMode() { return touch.driveMode; }
    /** Im Auto steht rechts das Radio, dann bleiben die Meldungen dazwischen. */
    /** Lange Meldungen stehen auf zwei Zeilen und nicht winzig auf einer. */
    /** Text in Zeilen teilen, die in die Breite passen. */
    public String[] umbrechen(String t, float gross, float breit) {
        java.util.ArrayList<String> l = new java.util.ArrayList<>(); t = Sprache.t(t);
        for (String absatz : t.split("\n", -1)) { String z = ""; for (String q : absatz.split(" ")) { String n = z.isEmpty() ? q : z + " " + q; if (!z.isEmpty() && rohBreite(n, gross) > breit) { l.add(z); z = q; } else z = n; } l.add(z); }
        return Sprache.fertig(l.toArray(new String[0]));
    }
    private String[] zeilen(String t) { t = Sprache.t(t); return Sprache.fertig(teile(t)); }
    private String[] teile(String t) { if (rohBreite(t, .9f) <= meldungBreit()) return new String[]{t}; int m = t.length() / 2, b = -1; for (int i = 0; i < t.length(); i++) if (t.charAt(i) == ' ' && (b < 0 || Math.abs(i - m) < Math.abs(b - m))) b = i; return b < 0 ? new String[]{t} : new String[]{t.substring(0, b), t.substring(b + 1)}; }
    private float meldungGroesse(String[] z) { float g = .9f; while (g > .4f) { boolean gut = true; for (String q : z) if (textWidth(q, g) > meldungBreit()) gut = false; if (gut) break; g -= .05f; } return g; }
    private float meldungBreit() { return touch.driveMode && radioW > 0 ? Math.max(W() * .3f, Math.min(W() * .62f, 2 * (radioX - W() / 2) - 24 * scale)) : W() * .62f; }
    private float spX, spY, radioX, radioY, radioW, radioH, radioUhr;
    private int speedMax = 0, speedMaxFor = -1;

    private void rrect(float x, float y, float w, float h, float r) {
        shapes.rect(x + r, y, w - 2 * r, h); shapes.rect(x, y + r, w, h - 2 * r);
        shapes.circle(x + r, y + r, r, 10); shapes.circle(x + w - r, y + r, r, 10);
        shapes.circle(x + r, y + h - r, r, 10); shapes.circle(x + w - r, y + h - r, r, 10);
    }

    /** Autoradio: links zurück, rechts weiter. Beifahrer haben es unten in der Mitte. */
    private void radioBild(float x, float y) {
        float H = H();
        radioW = 0;
        if (ch.blockcity.audio.AudioSystem.radioDa()) {
            radioW = 0.27f * H; radioH = 0.085f * H; radioX = x; radioY = y;
            boolean an = ch.blockcity.audio.AudioSystem.radioAn();
            shapes.setColor(0.05f, 0.06f, 0.08f, 0.8f); rrect(radioX, radioY, radioW, radioH, radioH * 0.2f);
            shapes.setColor(an ? 0.1f : 0.09f, an ? 0.2f : 0.1f, an ? 0.24f : 0.12f, 0.95f); shapes.rect(radioX + radioW * 0.15f, radioY + radioH * 0.14f, radioW * 0.7f, radioH * 0.72f);
            shapes.setColor(1, 1, 1, 0.9f);
            float py = radioY + radioH / 2, pg = radioH * 0.2f, pl = radioX + radioW * 0.075f, pr = radioX + radioW * 0.925f;
            shapes.triangle(pl - pg * 0.7f, py, pl + pg * 0.6f, py + pg, pl + pg * 0.6f, py - pg);
            shapes.triangle(pr + pg * 0.7f, py, pr - pg * 0.6f, py + pg, pr - pg * 0.6f, py - pg);
            radioUhr += Math.min(0.05f, Gdx.graphics.getDeltaTime());
            if (an) for (int i = 0; i < 12; i++) { // Aussteuerung
                float h = radioH * (0.05f + 0.2f * Math.abs((float) Math.sin(radioUhr * (3.1f + i * 0.83f) + i * 1.7f)));
                shapes.setColor(0.3f + i * 0.05f, 0.9f - i * 0.03f, 0.6f, 0.85f); shapes.rect(radioX + radioW * (0.2f + i * 0.05f), radioY + radioH * 0.2f, radioW * 0.034f, h);
            }
        }
        ch.blockcity.audio.AudioSystem.radioPlatz(radioX, radioY, radioW, radioH);
    }

    /** Rundtacho oben rechts (nur Bodenfahrzeuge) + Fahrzeug-Lebensbalken; sonst kleiner Balken unten mitte. */
    private void drawSpeedo(Vehicle pv, int kmh, boolean round, float s) {
        float H = H(), W = W();
        if (!round) {
            if (touch.mitfahrt) { ch.blockcity.audio.AudioSystem.tacho(0, 0, 0); radioBild(W / 2 - 0.135f * H, 0.03f * H); }
            if (true) return; // Flugmodus: kein altes Tempo-Plättchen mehr
            float bw2 = 96 * s, bh2 = 24 * s;
            shapes.setColor(0, 0, 0, 0.55f); shapes.rect(W / 2 - bw2 / 2, 10 * s, bw2, bh2);
            float fr = Math.min(1f, kmh / 140f);
            shapes.setColor(fr > 0.8f ? 1f : 0.3f, fr > 0.8f ? 0.4f : 0.9f, 0.3f, 0.9f);
            shapes.rect(W / 2 - bw2 / 2 + 3 * s, 12 * s, (bw2 - 6 * s) * fr, 3 * s);
            return;
        }
        float r = 0.1f * H;
        float cx = W - touch.safeX - 0.13f * H, cy = 0.745f * H;
        spX = cx; spY = cy;
        ch.blockcity.audio.AudioSystem.tacho(cx, cy, r); // Antippen wechselt den Radiosender
        float ms = pv instanceof ch.blockcity.entity.Car ? ((ch.blockcity.entity.Car) pv).maxSpeed : pv instanceof ch.blockcity.boats.Boat ? ((ch.blockcity.boats.Boat) pv).maxSpeed : 38f;
        int mx = Math.round(ms * 3.6f);
        if (mx != speedMaxFor) { speedMaxFor = mx; speedMax = Math.max(80, (int) Math.ceil(mx * 1.3f / 40f) * 40); }
        float frac = Math.min(1f, kmh / (float) speedMax);
        float startA = 225f, sweep = 270f;
        shapes.setColor(0, 0, 0, 0.45f); shapes.circle(cx, cy, r, 40);
        shapes.setColor(1, 1, 1, 0.16f); shapes.circle(cx, cy, r * 0.97f, 40);
        radioBild(cx - r - 0.025f * H - 0.27f * H, cy - 0.017f * H); // links vom Tacho
        // Bogen: Hintergrund und Füllung
        shapes.setColor(0.12f, 0.14f, 0.18f, 0.9f); shapes.arc(cx, cy, r * 0.9f, startA - sweep, sweep, 40);
        shapes.setColor(frac > 0.85f ? 1f : 0.3f, frac > 0.85f ? 0.35f : 0.8f, frac > 0.85f ? 0.2f : 1f, 0.95f);
        shapes.arc(cx, cy, r * 0.9f, startA - sweep * frac, sweep * frac, 40);
        shapes.setColor(0.07f, 0.09f, 0.12f, 0.95f); shapes.circle(cx, cy, r * 0.72f, 40);
        // Skalenstriche
        int ticks = speedMax / 20;
        for (int i = 0; i <= ticks; i++) {
            float ang = (startA - sweep * i / ticks) * 0.0174533f;
            float c = (float) Math.cos(ang), sn = (float) Math.sin(ang);
            boolean major = (i % 2) == 0;
            shapes.setColor(1, 1, 1, major ? 0.9f : 0.5f);
            shapes.rectLine(cx + c * r * (major ? 0.58f : 0.63f), cy + sn * r * (major ? 0.58f : 0.63f), cx + c * r * 0.71f, cy + sn * r * 0.71f, Math.max(1.5f, 1.6f * s));
        }
        // Nadel
        float na = (startA - sweep * frac) * 0.0174533f;
        shapes.setColor(1f, 0.3f, 0.25f, 1f);
        shapes.rectLine(cx, cy, cx + (float) Math.cos(na) * r * 0.68f, cy + (float) Math.sin(na) * r * 0.68f, Math.max(2f, 2.4f * s));
        shapes.setColor(0.9f, 0.9f, 0.95f, 1f); shapes.circle(cx, cy, r * 0.09f, 12);
    }

    /** Touch-Knopf als Form: Kreis, Pedal (abgerundet), Pfeil, Autotür, Flamme, Handbremse, Fadenkreuz. */
    private void drawTouchButton(TouchControls.TouchButton b, float s) {
        float a = b.held ? 0.5f : 0.24f;
        if (b.rw > 0 && b.icon == TouchControls.ICON_PHONE) { drawPhone(b, s); return; }
        if (b.rw > 0) {
            float off = b.held ? 0.012f * H() : 0f;
            float x = b.x - b.rw, y = b.y - b.rh - off, w2 = 2 * b.rw, h2 = 2 * b.rh, cr = Math.min(w2, h2) * 0.18f;
            shapes.setColor(0.08f, 0.09f, 0.11f, 1f);
            rrect(x - 2 * s, y - 2 * s, w2 + 4 * s, h2 + 4 * s, cr + 2 * s);
            shapes.setColor(b.held ? 0.3f : 0.5f, b.held ? 0.32f : 0.53f, b.held ? 0.36f : 0.58f, 1f);
            rrect(x, y, w2, h2, cr);
            shapes.setColor(0, 0, 0, 0.28f);
            for (int k = 0; k < 5; k++) shapes.rect(x + w2 * 0.16f, y + h2 * (0.46f + k * 0.1f), w2 * 0.68f, Math.max(2f, 2.5f * s));
            return;
        }
        float r = b.radius;
        if (b.progress >= 0f) { // Ring: Aufladung
            shapes.setColor(1, 1, 1, 0.18f); shapes.circle(b.x, b.y, r * 1.14f, 32);
            if (b.progress > 0f) {
                if (b.progress >= 1f) shapes.setColor(1f, 0.6f, 0.1f, 0.95f); else shapes.setColor(1f, 0.5f, 0.1f, 0.7f);
                shapes.arc(b.x, b.y, r * 1.14f, 90f - 360f * b.progress, 360f * b.progress, 36);
            }
        }
        shapes.setColor(0, 0, 0, b.held ? 0.5f : 0.4f);
        shapes.circle(b.x, b.y, r * 1.04f, 28);
        shapes.setColor(1, 1, 1, a);
        shapes.circle(b.x, b.y, r, 28);
        float ia = b.held ? 1f : 0.88f;
        if (b.icon == TouchControls.ICON_LEFT || b.icon == TouchControls.ICON_RIGHT) {
            float d = b.icon == TouchControls.ICON_LEFT ? -1f : 1f;
            shapes.setColor(1, 1, 1, ia);
            float hx = b.x + d * r * 0.5f, bx = b.x + d * r * 0.05f, tx = b.x - d * r * 0.5f;
            shapes.triangle(hx, b.y, bx, b.y + r * 0.5f, bx, b.y - r * 0.5f);
            shapes.rect(Math.min(tx, bx), b.y - r * 0.17f, Math.abs(bx - tx), r * 0.34f);
        } else if (b.icon == TouchControls.ICON_DOOR) {
            shapes.setColor(0.2f, 0.4f, 0.85f, b.held ? 0.9f : 0.7f); shapes.circle(b.x, b.y, r * 0.92f, 28);
            Icons.draw(shapes, Icons.CARDOOR, b.x, b.y, r * 1.2f);
        } else if (b.icon == TouchControls.ICON_BULLET) {
            shapes.setColor(0.85f, 0.2f, 0.15f, b.held ? 0.85f : 0.55f); shapes.circle(b.x, b.y, r * 0.9f, 32);
            Icons.draw(shapes, Icons.BULLET, b.x, b.y, r * 1.25f);
        } else if (b.icon == TouchControls.ICON_AIM) {
            Icons.draw(shapes, Icons.AIM, b.x, b.y, r * 1.2f);
        } else if (b.icon == TouchControls.ICON_JUMP) {
            shapes.setColor(0.1f, 0.6f, 0.7f, b.held ? 0.7f : 0.4f); shapes.circle(b.x, b.y, r * 0.9f, 28);
            Icons.draw(shapes, Icons.JUMP, b.x, b.y, r * 1.3f);
        } else if (b.icon == TouchControls.ICON_HOPP) { // Auto über dem Boden, darunter ein Pfeil nach oben
            shapes.setColor(0.1f, 0.6f, 0.7f, b.held ? 0.7f : 0.4f); shapes.circle(b.x, b.y, r * 0.9f, 28); shapes.setColor(1, 1, 1, 0.95f);
            shapes.rect(b.x - r * .5f, b.y + r * .1f, r, r * .2f); shapes.rect(b.x - r * .27f, b.y + r * .28f, r * .54f, r * .2f); shapes.circle(b.x - r * .28f, b.y + r * .08f, r * .12f, 12); shapes.circle(b.x + r * .28f, b.y + r * .08f, r * .12f, 12);
            shapes.triangle(b.x - r * .22f, b.y - r * .38f, b.x + r * .22f, b.y - r * .38f, b.x, b.y - r * .12f); shapes.rect(b.x - r * .07f, b.y - r * .62f, r * .14f, r * .26f);
        } else if (b.icon == TouchControls.ICON_FLAME) {
            boolean rdy = b.progress >= 1f;
            float pul = rdy ? 1f + 0.06f * (float) Math.sin(System.nanoTime() * 1e-9 * 7.0) : 0.9f;
            float k = r * pul, fa = rdy ? 1f : 0.6f;
            shapes.setColor(0.1f, 0.08f, 0.08f, 0.8f); shapes.circle(b.x, b.y, r * 0.96f, 28);
            shapes.setColor(1f, 0.45f, 0.05f, fa);
            shapes.circle(b.x, b.y - k * 0.2f, k * 0.34f, 16);
            shapes.triangle(b.x - k * 0.34f, b.y - k * 0.12f, b.x + k * 0.34f, b.y - k * 0.12f, b.x, b.y + k * 0.7f);
            shapes.setColor(1f, 0.75f, 0.1f, fa);
            shapes.circle(b.x, b.y - k * 0.24f, k * 0.22f, 14);
            shapes.triangle(b.x - k * 0.2f, b.y - k * 0.14f, b.x + k * 0.2f, b.y - k * 0.14f, b.x, b.y + k * 0.42f);
            shapes.setColor(1f, 0.97f, 0.7f, fa);
            shapes.circle(b.x, b.y - k * 0.28f, k * 0.1f, 10);
        } else if (b.icon == TouchControls.ICON_HAND) {
            shapes.setColor(0.85f, 0.5f, 0.1f, b.held ? 0.85f : 0.5f); shapes.circle(b.x, b.y, r * 0.92f, 28);
            Icons.draw(shapes, Icons.BRAKEDISC, b.x, b.y, r * 1.3f);
        } else if (b.icon == TouchControls.ICON_CROSS) {
            shapes.setColor(1, 1, 1, ia);
            shapes.circle(b.x, b.y, r * 0.46f, 20);
            shapes.setColor(0.12f, 0.14f, 0.18f, 0.95f);
            shapes.circle(b.x, b.y, r * 0.34f, 20);
            shapes.setColor(1, 1, 1, ia);
            float t = Math.max(2f, r * 0.09f);
            shapes.rect(b.x - t / 2, b.y - r * 0.68f, t, r * 1.36f);
            shapes.rect(b.x - r * 0.68f, b.y - t / 2, r * 1.36f, t);
            shapes.setColor(1f, 0.3f, 0.25f, ia); shapes.circle(b.x, b.y, r * 0.08f, 8);
        }
    }

    /** Handy-Knopf als kleines Smartphone: heller Rand, dunkler Bildschirm, 4 farbige App-Quadrate. */
    private void drawPhone(TouchControls.TouchButton b, float s) {
        float x = b.x - b.rw, y = b.y - b.rh, w2 = 2 * b.rw, h2 = 2 * b.rh, cr = w2 * 0.2f;
        float lift = b.held ? 0.8f : 1f;
        shapes.setColor(0, 0, 0, 0.5f); rrect(x - 2 * s, y - 2 * s, w2 + 4 * s, h2 + 4 * s, cr + 2 * s);
        shapes.setColor(0.72f * lift, 0.74f * lift, 0.82f * lift, 1f); rrect(x, y, w2, h2, cr);
        float m = w2 * 0.09f;
        shapes.setColor(0.08f, 0.1f, 0.16f, 1f); rrect(x + m, y + h2 * 0.1f, w2 - 2 * m, h2 * 0.8f, cr * 0.6f);
        float q = w2 * 0.3f, gx = x + w2 / 2 - q - m * 0.4f, gy = y + h2 * 0.5f;
        shapes.setColor(0.3f, 0.7f, 1f, 1f); shapes.rect(gx, gy + q * 1.25f, q, q);
        shapes.setColor(0.4f, 0.9f, 0.45f, 1f); shapes.rect(gx + q + m * 0.8f, gy + q * 1.25f, q, q);
        shapes.setColor(1f, 0.75f, 0.2f, 1f); shapes.rect(gx, gy, q, q);
        shapes.setColor(1f, 0.4f, 0.4f, 1f); shapes.rect(gx + q + m * 0.8f, gy, q, q);
        shapes.setColor(0.7f, 0.72f, 0.8f, 1f); shapes.circle(x + w2 / 2, y + h2 * 0.05f, w2 * 0.05f, 8);
    }

    private void heart(float x, float y, float r) {
        shapes.setColor(1f, 0.2f, 0.25f, 1f);
        shapes.circle(x - r * 0.5f, y + r * 0.3f, r * 0.55f, 10);
        shapes.circle(x + r * 0.5f, y + r * 0.3f, r * 0.55f, 10);
        shapes.triangle(x - r * 1.02f, y + r * 0.1f, x + r * 1.02f, y + r * 0.1f, x, y - r * 0.95f);
    }

    private void shield(float x, float y, float r) {
        shapes.setColor(0.45f, 0.7f, 1f, 1f);
        shapes.rect(x - r * 0.8f, y - r * 0.1f, r * 1.6f, r * 1.0f);
        shapes.triangle(x - r * 0.8f, y - r * 0.1f, x + r * 0.8f, y - r * 0.1f, x, y - r * 1.0f);
    }

    private void star(float x, float y, float r) {
        float[] v = starV;
        for (int i = 0; i < 10; i++) {
            float a = (float) (Math.PI / 2 + i * Math.PI / 5);
            float rr = (i % 2 == 0) ? r : r * 0.45f;
            v[i * 2] = x + (float) Math.cos(a) * rr; v[i * 2 + 1] = y + (float) Math.sin(a) * rr;
        }
        for (int i = 0; i < 10; i++) {
            int j = (i + 1) % 10;
            shapes.triangle(x, y, v[i * 2], v[i * 2 + 1], v[j * 2], v[j * 2 + 1]);
        }
    }

    /** Geometrie der Minimap (Pixel), von drawMinimap gesetzt; Overlays (Fahndungskreis) nutzen sie. */
    public float miniX, miniY, miniSize, miniCells;

    private final ch.blockcity.nav.MapXf miniXf = new ch.blockcity.nav.MapXf();
    private final com.badlogic.gdx.graphics.g2d.TextureRegion miniReg = new com.badlogic.gdx.graphics.g2d.TextureRegion();
    /** Aktuelle Drehung der Minimap (Radiant, 0 = Norden oben); Overlays mit eigenen Minimap-Zeichnungen muessen sie beachten. */
    public float miniRot;

    private final float[] miniLx = new float[96], miniLy = new float[96];
    private final int[] miniLt = new int[96];
    private int miniLn;

    private void drawMinimap(GameWorld w) {
        float s = scale, size = 95 * s, mx = Math.max(10 * s, touch.safeX), my = H() - 30 * s - size;
        int cells = 36; // sichtbarer Radius in Zellen
        miniX = mx; miniY = my; miniSize = size; miniCells = cells;
        touch.mapHitX = mx; touch.mapHitY = my; touch.mapHitS = size;
        float px = w.player.pos.x / CityMap.CELL, pz = w.player.pos.z / CityMap.CELL;
        float k = size / (cells * 2f);
        float cx = mx + size / 2, cy = my + size / 2;
        float rot = 0f;
        if (Settings.rotateMinimap) {
            float cyaw = w.camera.yaw;
            rot = (float) (Math.PI / 2 - Math.atan2(-Math.cos(cyaw), Math.sin(cyaw)));
        }
        miniRot = rot;
        miniXf.set(w.player.pos.x, w.player.pos.z, cx, cy, k / CityMap.CELL, rot);
        Gdx.gl.glEnable(GL20.GL_SCISSOR_TEST);
        Gdx.gl.glScissor((int) mx, (int) my, (int) size, (int) size);
        // Karte: ueberdimensioniertes Quadrat (deckt gedrehte Ecken ab), um die Mitte gedreht
        float ext = cells * 1.5f, inv = 1f / CityMap.SIZE;
        miniReg.setRegion(mapTexture);
        miniReg.setRegion((px - ext) * inv, (pz - ext) * inv, (px + ext) * inv, (pz + ext) * inv);
        float qs = size * 1.5f;
        batch.begin();
        batch.setColor(1, 1, 1, 0.9f);
        batch.draw(miniReg, cx - qs / 2, cy - qs / 2, qs / 2, qs / 2, qs, qs, 1f, 1f, rot * 57.29578f);
        batch.setColor(Color.WHITE);
        batch.end();
        Gdx.gl.glEnable(GL20.GL_BLEND);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        ch.blockcity.nav.Navigator nav = ch.blockcity.nav.Navigator.get(w);
        if (nav != null) nav.drawRoute(shapes, miniXf, Math.max(2.5f, 1.8f * s));
        // POIs: kleine Symbole, ferne Nebenorte ausgeblendet
        miniLn = 0;
        int[] nIdx = new int[8]; float[] nD = new float[8]; int nN = 0;
        for (int pi = 0; pi < w.city.pois.size; pi++) {
            CityMap.PointOfInterest p = w.city.pois.get(pi);
            int ti = ch.blockcity.nav.MapScreen.typeIdx(p.type);
            if (ti < 0) continue;
            float dx = p.pos.x / CityMap.CELL - px, dz = p.pos.z / CityMap.CELL - pz;
            float lim = ch.blockcity.nav.MapScreen.minor(ti) ? cells * 0.55f : cells * 0.95f;
            if (Math.abs(dx) > lim || Math.abs(dz) > lim) continue;
            float d2 = dx * dx + dz * dz;
            int at = nN;
            while (at > 0 && nD[at - 1] > d2) at--;
            if (at >= 8) continue;
            int last = Math.min(nN, 7);
            for (int q = last; q > at; q--) { nD[q] = nD[q - 1]; nIdx[q] = nIdx[q - 1]; }
            nD[at] = d2; nIdx[at] = pi; if (nN < 8) nN++;
        }
        for (int ni = 0; ni < nN; ni++) {
            CityMap.PointOfInterest p = w.city.pois.get(nIdx[ni]);
            int ti = ch.blockcity.nav.MapScreen.typeIdx(p.type);
            miniXf.apply(p.pos.x, p.pos.z);
            boolean clash = false;
            for (int q = 0; q < miniLn && !clash; q++) { float ex = miniLx[q] - miniXf.x, ey = miniLy[q] - miniXf.y; if (ex * ex + ey * ey < 90f * s * s) clash = true; }
            if (clash) continue;
            ch.blockcity.nav.MapScreen.drawIcon(shapes, miniXf.x, miniXf.y, 4.4f * s, ti);
            Icons.draw(shapes, Icons.MAP + ti, miniXf.x, miniXf.y, 4.4f * s * 1.45f);
            if (miniLn < miniLx.length) { miniLx[miniLn] = miniXf.x; miniLy[miniLn] = miniXf.y; miniLt[miniLn] = ti; miniLn++; }
        }
        var geheim = ch.blockcity.world.Geheim.get(w); if (geheim != null) for (int i = 0; i < ch.blockcity.world.Geheim.N; i++) if (geheim.aufKarte(i)) { miniXf.apply(geheim.ort(i).x, geheim.ort(i).z); if (Math.abs(geheim.ort(i).x / CityMap.CELL - px) < cells * .92f && Math.abs(geheim.ort(i).z / CityMap.CELL - pz) < cells * .92f) geheim.zeichen(shapes, i, miniXf.x, miniXf.y, 5.5f * s); }
        // Leute: Polizei rot (auch Streifenwagen), Banden gelb, Zombies grün
        for (int i = 0; i < w.npcs.size; i++) {
            ch.blockcity.entity.Character c = w.npcs.get(i);
            if (c.dead || c.removed) continue;
            if (c instanceof ch.blockcity.police.Officer) dotColor.set(1f, 0.15f, 0.15f, 1f);
            else if (c instanceof ch.blockcity.activities.Gangster) dotColor.set(1f, 0.85f, 0.1f, 1f);
            else if (c instanceof ch.blockcity.minigames.Zombie) dotColor.set(0.3f, 0.95f, 0.3f, 1f);
            else continue;
            npcDot(w, c.pos.x, c.pos.z, px, pz, cells, 2.3f * s);
        }
        dotColor.set(1f, 0.15f, 0.15f, 1f);
        com.badlogic.gdx.math.Vector3 gugge = ch.blockcity.anlass.Fasnacht.get(w) == null ? null : ch.blockcity.anlass.Fasnacht.get(w).mitte(); if (gugge != null) { dotColor.set(1, .45f, .75f, 1); npcDot(w, gugge.x, gugge.z, px, pz, cells, 6 * s); }
        if (ch.blockcity.netz.Netz.inst != null) for (ch.blockcity.netz.Mitspieler m : ch.blockcity.netz.Netz.inst.leute) { if (m.moebel > 0) continue; dotColor.set(m.farbe); npcDot(w, m.pos.x, m.pos.z, px, pz, cells, 4f * s); }
        dotColor.set(1f, 0.15f, 0.15f, 1f);
        for (int i = 0; i < w.vehicles.size; i++) {
            Vehicle v = w.vehicles.get(i);
            if (v.police && !v.removed && !v.exploded) npcDot(w, v.pos.x, v.pos.z, px, pz, cells, 3.2f * s);
        }
        float half = size / 2 - 5 * s;
        // Ziele: nur im sichtbaren Ausschnitt und als Stecknadel. Orte mit eigenem Symbol bekommen keinen
        // zusätzlichen Marker, und am Rand klebt nichts mehr (den Weg zu Zielen zeigt die GPS-Route).
        for (int i = 0; i < markers.size; i++) {
            float[] m = markers.get(i);
            miniXf.apply(m[0], m[1]);
            float ox = miniXf.x - cx, oy = miniXf.y - cy;
            if (Math.abs(ox) > half || Math.abs(oy) > half) continue;
            if (ch.blockcity.nav.MapScreen.nearPoi(w, m[0], m[1])) continue;
            ch.blockcity.nav.Navigator.drawPin(shapes, miniXf.x, miniXf.y, 3.2f * s, m[2], m[3], m[4]);
        }
        // Wegpunkt: Pin, am Rand als Kreis
        if (nav != null && nav.hasWp) {
            miniXf.apply(nav.wpX, nav.wpZ);
            float ox = miniXf.x - cx, oy = miniXf.y - cy;
            if (Math.abs(ox) <= half && Math.abs(oy) <= half) ch.blockcity.nav.Navigator.drawPin(shapes, miniXf.x, miniXf.y, 3.6f * s);
            else {
                float t = Math.min(half / Math.max(1f, Math.abs(ox)), half / Math.max(1f, Math.abs(oy)));
                shapes.setColor(0f, 0f, 0f, 0.8f); shapes.circle(cx + ox * t, cy + oy * t, 5.5f * s, 14);
                shapes.setColor(1f, 0.25f, 0.2f, 1f); shapes.circle(cx + ox * t, cy + oy * t, 4.2f * s, 14);
            }
        }
        // Spieler-Pfeil (Blickrichtung: yaw, z nach unten), mit Rotation der Karte
        float fx = (float) Math.sin(w.player.yaw), fz = (float) Math.cos(w.player.yaw);
        miniXf.dir(fx, fz);
        float dxs = miniXf.x, dys = miniXf.y, r = 6.5f * s;
        float nxs = -dys, nys = dxs;
        shapes.setColor(0f, 0f, 0f, 0.9f);
        shapes.triangle(cx + dxs * (r + 1.5f * s), cy + dys * (r + 1.5f * s), cx - dxs * r * 0.7f + nxs * (r * 0.75f), cy - dys * r * 0.7f + nys * (r * 0.75f), cx - dxs * r * 0.7f - nxs * (r * 0.75f), cy - dys * r * 0.7f - nys * (r * 0.75f));
        shapes.setColor(1, 1, 1, 1);
        shapes.triangle(cx + dxs * r, cy + dys * r, cx - dxs * r * 0.6f + nxs * (r * 0.6f), cy - dys * r * 0.6f + nys * (r * 0.6f), cx - dxs * r * 0.6f - nxs * (r * 0.6f), cy - dys * r * 0.6f - nys * (r * 0.6f));
        shapes.setColor(0.2f, 0.5f, 1f, 1f);
        shapes.circle(cx, cy, 2.2f * s, 10);
        shapes.end();
        Gdx.gl.glDisable(GL20.GL_SCISSOR_TEST);
        shapes.begin(ShapeRenderer.ShapeType.Line);
        shapes.setColor(0, 0, 0, 0.8f);
        shapes.rect(mx, my, size, size);
        shapes.end();
        // Norden: bei Drehung wandert das N
        float nxp = cx - (float) Math.sin(rot) * (size / 2 - 5 * s), nyp = cy + (float) Math.cos(rot) * (size / 2 - 5 * s);
        drawText("N", nxp, nyp + pf.height(PixelFont.px(s, 0.7f)) / 2, 0.7f, tmpC.set(1f, 0.9f, 0.3f, 1f), 1);
    }

    private final Color dotColor = new Color();

    /** Punkt auf der Minimap mit dunklem Rand (nur im sichtbaren Bereich). */
    private void npcDot(GameWorld w, float x, float z, float px, float pz, int cells, float r) {
        float dx = x / CityMap.CELL - px, dz = z / CityMap.CELL - pz;
        if (Math.abs(dx) > cells || Math.abs(dz) > cells) return;
        miniXf.apply(x, z);
        shapes.setColor(0f, 0f, 0f, 0.85f); shapes.circle(miniXf.x, miniXf.y, r + 1f * scale, 10);
        shapes.setColor(dotColor); shapes.circle(miniXf.x, miniXf.y, r, 10);
    }

    public void poiColor(String type) {
        switch (type) {
            case "weapon_shop": shapes.setColor(1f, 0.3f, 0.2f, 1); break;
            case "car_shop": shapes.setColor(0.2f, 0.6f, 1f, 1); break;
            case "luxury_shop": shapes.setColor(0.75f, 0.35f, 1f, 1); break;
            case "bike_shop": shapes.setColor(0.95f, 0.6f, 0.2f, 1); break;
            case "boat_shop": shapes.setColor(0.2f, 0.45f, 0.95f, 1); break;
            case "plane_shop": shapes.setColor(0.4f, 0.85f, 0.95f, 1); break;
            case "hospital": shapes.setColor(1f, 1f, 1f, 1); break;
            case "police": shapes.setColor(0.1f, 0.2f, 0.9f, 1); break;
            case "airport": shapes.setColor(0.9f, 0.9f, 0.2f, 1); break;
            case "mission": shapes.setColor(1f, 0.6f, 0f, 1); break;
            default: shapes.setColor(0.8f, 0.4f, 1f, 1);
        }
    }

    @Override
    public void dispose() {
        batch.dispose(); shapes.dispose(); font.dispose(); pf.dispose();
        if (mapTexture != null) mapTexture.dispose();
        if (mapPixmap != null) { mapPixmap.dispose(); mapPixmap = null; }
    }
}
