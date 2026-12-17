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
    private float shownMoney = Float.NaN;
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
    public static final int MAPRES = 2;

    private static int mapColor(GameWorld w, int x, int z) {
        byte t = w.city.tile(x, z);
        switch (t) {
            case CityMap.ROAD: return 0xece6d2ff;
            case CityMap.SIDEWALK: return 0xb4b0a4ff;
            case CityMap.BUILDING: return 0x8f8b86ff;
            case CityMap.WATER: return 0x2a6ab0ff;
            case CityMap.BEACH: return 0xe8d8a0ff;
            case CityMap.PARK: case CityMap.TREE: { byte d = w.city.district[CityMap.idx(x, z)]; return d == CityMap.D_FOREST ? 0x2f6a30ff : d == CityMap.D_DESERT ? 0xc8a060ff : 0x4a9a40ff; }
            case CityMap.RUNWAY: return 0x55555cff;
            case CityMap.PLAZA: return 0xc4bca8ff;
            case CityMap.BRIDGE: return 0xf0b050ff;
            case CityMap.LOT: return 0x7aa062ff;
            default: {
                byte dd = w.city.district[CityMap.idx(x, z)];
                return dd == CityMap.D_DESERT ? 0xd8b070ff : dd == CityMap.D_FOREST ? 0x3a7a3aff : dd == CityMap.D_RESORT ? 0x80b858ff : 0x6a9a58ff;
            }
        }
    }

    public void buildMapTexture(GameWorld w) {
        if (mapTexture != null) mapTexture.dispose();
        int n = CityMap.SIZE * MAPRES;
        Pixmap pm = new Pixmap(n, n, Pixmap.Format.RGBA8888);
        for (int z = 0; z < CityMap.SIZE; z++)
            for (int x = 0; x < CityMap.SIZE; x++) {
                int c = mapColor(w, x, z);
                for (int dz = 0; dz < MAPRES; dz++) for (int dx = 0; dx < MAPRES; dx++) pm.drawPixel(x * MAPRES + dx, z * MAPRES + dz, c);
            }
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
    public float W() { return Gdx.graphics.getWidth(); }
    public float H() { return Gdx.graphics.getHeight(); }

    /**
     * Text in Blockschrift mit dunklem Schatten. x/y: y = Oberkante des Textes. align: 0 = links, 1 = zentriert, 2 = rechts
     * (Align.center/Align.right werden auch akzeptiert). sizeMul 1 = normale Grösse. Darf mit oder ohne laufenden Batch aufgerufen werden.
     */
    public void drawText(String s, float x, float y, float sizeMul, Color c, int align) {
        if (s == null || s.isEmpty()) return;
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

    public float textWidth(String s, float sizeMul) { return pf.width(s, PixelFont.px(scale, sizeMul)); }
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

    private static void fmtMoney(StringBuilder sb, int v) {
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

        if (!hideHud) {
            // Geld zählt hoch/runter
            if (Float.isNaN(shownMoney)) shownMoney = w.money;
            float diff = w.money - shownMoney;
            if (diff != 0) {
                float step = Math.max(Math.abs(diff) * 5f, 40f) * dt;
                if (Math.abs(diff) <= step) shownMoney = w.money; else shownMoney += Math.signum(diff) * step;
            }
            int mi = Math.round(shownMoney);
            if (mi != moneyShownInt) { moneyShownInt = mi; fmtMoney(sb, mi); moneyStr = sb.toString(); }

            // Balken und Touch-Knöpfe
            shapes.begin(ShapeRenderer.ShapeType.Filled);
            float bx = Math.max(30 * s, touch.safeX + 14 * s), by = H - 20 * s, bw = 100 * s, bh = 9 * s;
            shapes.setColor(0, 0, 0, 0.55f); shapes.rect(bx - 2, by - 2, bw + 4, bh + 4);
            float hp = Math.max(0f, Math.min(1f, w.player.health / w.player.maxHealth));
            shapes.setColor(hp < 0.3f ? 1f : 0.9f, 0.15f, 0.15f, 0.95f); shapes.rect(bx, by, bw * hp, bh);
            shapes.setColor(1f, 0.45f, 0.45f, 0.5f); shapes.rect(bx, by + bh * 0.55f, bw * hp, bh * 0.25f);
            heart(bx - 13 * s, by + bh / 2, 6 * s);
            if (w.player.armor > 0) {
                float ay = by - 11 * s;
                shapes.setColor(0, 0, 0, 0.55f); shapes.rect(bx - 2, ay - 2, bw + 4, 7 * s + 4);
                shapes.setColor(0.3f, 0.6f, 1f, 0.95f); shapes.rect(bx, ay, bw * Math.min(1f, w.player.armor / 100f), 7 * s);
                shield(bx - 13 * s, ay + 3.5f * s, 6 * s);
            }
            for (int i = 0; i < touch.buttons.size; i++) {
                TouchControls.TouchButton b = touch.buttons.get(i);
                if (!touch.active(b)) continue;
                drawTouchButton(b, s);
            }
            if (touch.driveMode) {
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
                float sx = W - touch.safeX - 0.53f * H - (20 + i * 18) * s, sy = H - 40 * s;
                if (i < w.wantedLevel) shapes.setColor(1f, 0.85f, 0.1f, 1f); else shapes.setColor(1, 1, 1, 0.15f);
                star(sx, sy, 7 * s);
            }
            // Meldungen: dunkle Kästen hinter dem Text
            float ty = H * 0.78f;
            int tpx = PixelFont.px(s, 0.9f);
            float th = pf.height(tpx);
            for (int i = 0; i < w.toasts.size; i++) {
                GameWorld.Toast t = w.toasts.get(i);
                float tw = pf.width(t.text, tpx), pad = 6 * s;
                shapes.setColor(0f, 0f, 0f, 0.6f * Math.min(1f, t.time * 2f));
                shapes.rect((W - tw) / 2 - pad, ty - th - pad * 0.8f, tw + 2 * pad, th + pad * 1.6f);
                ty -= th + pad * 2.6f;
            }
            // Tacho-Kasten
            Vehicle pv = w.player.vehicle;
            if (pv != null) {
                int kmh = Math.round(Math.abs(pv.speed) * 3.6f);
                if (kmh != lastSpeed) { lastSpeed = kmh; speedStr = Integer.toString(kmh); }
                float bw2 = 96 * s, bh2 = 40 * s;
                shapes.setColor(0, 0, 0, 0.55f); shapes.rect(W / 2 - bw2 / 2, 10 * s, bw2, bh2);
                float fr = Math.min(1f, kmh / 140f);
                shapes.setColor(fr > 0.8f ? 1f : 0.3f, fr > 0.8f ? 0.4f : 0.9f, 0.3f, 0.9f);
                shapes.rect(W / 2 - bw2 / 2 + 3 * s, 12 * s, (bw2 - 6 * s) * fr, 3 * s);
            }
            shapes.end();

            drawMinimap(w);

            batch.begin();
            drawText(moneyStr, W - touch.safeX - 0.53f * H, H - 8 * s, 1.25f, tmpC.set(0.4f, 1f, 0.45f, 1f), 2);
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
            for (int i = 0; i < w.toasts.size; i++) {
                GameWorld.Toast t = w.toasts.get(i);
                tmpC.set(t.color.r, t.color.g, t.color.b, Math.min(1f, t.time * 2f));
                drawText(t.text, W / 2, ty, 0.9f, tmpC, 1);
                ty -= th + 6 * s * 2.6f;
            }
            if (pv != null) {
                drawText(speedStr, W / 2 - 4 * s, 10 * s + 40 * s - 6 * s, 1.1f, tmpC.set(1, 1, 1, 1), 2);
                drawText("KM/H", W / 2 + 2 * s, 10 * s + 40 * s - 6 * s - 4 * s + pf.height(PixelFont.px(s, 0.6f)) * 0.5f, 0.6f, tmpC.set(0.8f, 0.8f, 0.8f, 1), 0);
                drawText(pv.displayName, W / 2, 10 * s + 40 * s + 4 * s + pf.height(PixelFont.px(s, 0.6f)), 0.6f, tmpC.set(1, 1, 1, 0.85f), 1);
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

        for (int i = 0; i < overlays.size; i++) overlays.get(i).draw(w, this);
        markers.clear();
    }

    public void text(String s, float x, float y, boolean alignRight) {
        if (alignRight) { layout.setText(font, s); x -= layout.width; }
        font.draw(batch, s, x, y);
    }

    /** Touch-Knopf als Form: Kreis, Pedal (Rechteck), Pfeil oder Autotuer. */
    private void drawTouchButton(TouchControls.TouchButton b, float s) {
        float a = b.held ? 0.5f : 0.24f;
        if (b.rw > 0) {
            shapes.setColor(0, 0, 0, b.held ? 0.4f : 0.22f);
            shapes.rect(b.x - b.rw - 2 * s, b.y - b.rh - 2 * s, 2 * b.rw + 4 * s, 2 * b.rh + 4 * s);
            shapes.setColor(1, 1, 1, a);
            shapes.rect(b.x - b.rw, b.y - b.rh, 2 * b.rw, 2 * b.rh);
            shapes.setColor(0, 0, 0, 0.2f);
            for (int k = -2; k <= 2; k++) shapes.rect(b.x - b.rw * 0.8f, b.y + k * b.rh * 0.3f + b.rh * 0.1f, b.rw * 1.6f, 3 * s);
            return;
        }
        shapes.setColor(0, 0, 0, b.held ? 0.35f : 0.18f);
        shapes.circle(b.x, b.y, b.radius * 1.04f, 28);
        shapes.setColor(1, 1, 1, a);
        shapes.circle(b.x, b.y, b.radius, 28);
        float r = b.radius;
        if (b.icon == TouchControls.ICON_LEFT || b.icon == TouchControls.ICON_RIGHT) {
            float d = b.icon == TouchControls.ICON_LEFT ? -1f : 1f;
            shapes.setColor(1, 1, 1, b.held ? 1f : 0.8f);
            shapes.triangle(b.x + d * r * 0.55f, b.y, b.x - d * r * 0.4f, b.y + r * 0.55f, b.x - d * r * 0.4f, b.y - r * 0.55f);
        } else if (b.icon == TouchControls.ICON_DOOR) {
            float dw = r * 0.62f, dh = r * 0.95f;
            shapes.setColor(1, 1, 1, 0.9f);
            shapes.rect(b.x - dw * 0.5f, b.y - dh * 0.5f, dw, dh);
            shapes.setColor(0.15f, 0.2f, 0.3f, 0.95f);
            shapes.rect(b.x - dw * 0.36f, b.y + dh * 0.02f, dw * 0.72f, dh * 0.38f); // Fenster
            shapes.setColor(0.15f, 0.2f, 0.3f, 0.95f);
            shapes.rect(b.x + dw * 0.05f, b.y - dh * 0.12f, dw * 0.32f, dh * 0.07f); // Griff
        }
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

    private void drawMinimap(GameWorld w) {
        float s = scale, size = 95 * s, mx = Math.max(10 * s, touch.safeX), my = H() - 30 * s - size;
        int cells = 48; // sichtbarer Radius in Zellen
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
        // POIs
        for (CityMap.PointOfInterest p : w.city.pois) {
            float dx = p.pos.x / CityMap.CELL - px, dz = p.pos.z / CityMap.CELL - pz;
            if (Math.abs(dx) > cells * 1.1f || Math.abs(dz) > cells * 1.1f) continue;
            miniXf.apply(p.pos.x, p.pos.z);
            poiColor(p.type);
            shapes.rect(miniXf.x - 3 * s, miniXf.y - 3 * s, 6 * s, 6 * s);
        }
        float half = size / 2 - 5 * s;
        for (float[] m : markers) {
            miniXf.apply(m[0], m[1]);
            float ox = miniXf.x - cx, oy = miniXf.y - cy;
            float ex = Math.max(-half, Math.min(half, ox)), ey = Math.max(-half, Math.min(half, oy));
            shapes.setColor(m[2], m[3], m[4], 1);
            shapes.circle(cx + ex, cy + ey, 4 * s, 12);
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

    public void poiColor(String type) {
        switch (type) {
            case "weapon_shop": shapes.setColor(1f, 0.3f, 0.2f, 1); break;
            case "car_shop": shapes.setColor(0.2f, 0.6f, 1f, 1); break;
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
