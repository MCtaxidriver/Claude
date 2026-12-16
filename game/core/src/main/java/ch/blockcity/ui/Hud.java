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

    public void buildMapTexture(GameWorld w) {
        if (mapTexture != null) mapTexture.dispose();
        Pixmap pm = new Pixmap(CityMap.SIZE, CityMap.SIZE, Pixmap.Format.RGBA8888);
        for (int z = 0; z < CityMap.SIZE; z++)
            for (int x = 0; x < CityMap.SIZE; x++) {
                byte t = w.city.tile(x, z);
                int c;
                switch (t) {
                    case CityMap.ROAD: c = 0x3a3a40ff; break;
                    case CityMap.SIDEWALK: c = 0x9a9a96ff; break;
                    case CityMap.BUILDING: c = 0xc8c0b0ff; break;
                    case CityMap.WATER: c = 0x2a6ab0ff; break;
                    case CityMap.BEACH: c = 0xe8d8a0ff; break;
                    case CityMap.PARK: case CityMap.TREE: c = w.city.district[CityMap.idx(x, z)] == CityMap.D_FOREST ? 0x2f6a30ff : w.city.district[CityMap.idx(x, z)] == CityMap.D_DESERT ? 0xc8a060ff : 0x4a9a40ff; break;
                    case CityMap.RUNWAY: c = 0x303034ff; break;
                    case CityMap.PLAZA: c = 0x8a8680ff; break;
                    case CityMap.BRIDGE: c = 0x5a5a62ff; break;
                    case CityMap.LOT: c = 0x7aa062ff; break;
                    default: {
                        byte dd = w.city.district[CityMap.idx(x, z)];
                        c = dd == CityMap.D_DESERT ? 0xd8b070ff : dd == CityMap.D_FOREST ? 0x3a7a3aff : dd == CityMap.D_RESORT ? 0x80b858ff : 0x6a9a58ff;
                    }
                }
                pm.drawPixel(x, z, c);
            }
        // managed=true: Pixmap bleibt erhalten, damit die Textur nach GL-Kontextverlust (Android Pause/Resume) neu geladen wird
        if (mapPixmap != null) mapPixmap.dispose();
        mapPixmap = pm;
        mapTexture = new Texture(new com.badlogic.gdx.graphics.glutils.PixmapTextureData(pm, null, false, false, true));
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
            float bx = 30 * s, by = H - 20 * s, bw = 100 * s, bh = 9 * s;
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
                float sx = W - 0.53f * H - (20 + i * 18) * s, sy = H - 40 * s;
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
            drawText(moneyStr, W - 0.53f * H, H - 8 * s, 1.25f, tmpC.set(0.4f, 1f, 0.45f, 1f), 2);
            for (int i = 0; i < touch.buttons.size; i++) {
                TouchControls.TouchButton b = touch.buttons.get(i);
                if (!touch.active(b)) continue;
                if (b.label == null || b.label.isEmpty()) continue;
                float ls = b.rw > 0 ? 0.85f : (b.label.length() > 7 ? 0.55f : 0.65f);
                float tp = pf.height(PixelFont.px(s, ls));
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
                drawText("KM/H", W / 2 - 1 * s, 10 * s + 40 * s - 6 * s - 4 * s + pf.height(PixelFont.px(s, 0.6f)) * 0.5f, 0.6f, tmpC.set(0.8f, 0.8f, 0.8f, 1), 0);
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
        if (showBigMap && !hideHud) drawBigMap(w);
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

    private void drawMinimap(GameWorld w) {
        float s = scale, size = 95 * s, mx = 10 * s, my = H() - 30 * s - size;
        int cells = 48; // sichtbarer Radius in Zellen
        miniX = mx; miniY = my; miniSize = size; miniCells = cells;
        float px = w.player.pos.x / CityMap.CELL, pz = w.player.pos.z / CityMap.CELL;
        batch.begin();
        batch.setColor(1, 1, 1, 0.85f);
        // Karte: z wächst nach "unten" auf der Karte (Süden), Texturzeile z
        batch.draw(mapTexture, mx, my, size, size,
                (int) (px - cells), (int) (pz - cells), cells * 2, cells * 2, false, false);
        batch.setColor(Color.WHITE);
        batch.end();
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        float k = size / (cells * 2f);
        // POIs
        for (CityMap.PointOfInterest p : w.city.pois) {
            float dx = p.pos.x / CityMap.CELL - px, dz = p.pos.z / CityMap.CELL - pz;
            if (Math.abs(dx) > cells || Math.abs(dz) > cells) continue;
            poiColor(p.type);
            shapes.rect(mx + size / 2 + dx * k - 3 * s, my + size / 2 - dz * k - 3 * s, 6 * s, 6 * s);
        }
        for (float[] m : markers) {
            float dx = m[0] / CityMap.CELL - px, dz = m[1] / CityMap.CELL - pz;
            dx = Math.max(-cells, Math.min(cells, dx)); dz = Math.max(-cells, Math.min(cells, dz));
            shapes.setColor(m[2], m[3], m[4], 1);
            shapes.circle(mx + size / 2 + dx * k, my + size / 2 - dz * k, 4 * s, 12);
        }
        // Spieler-Pfeil (Blickrichtung: yaw, z nach unten)
        float fx = (float) Math.sin(w.player.yaw), fz = (float) Math.cos(w.player.yaw);
        float cx = mx + size / 2, cy = my + size / 2, r = 6 * s;
        shapes.setColor(1, 1, 1, 1);
        shapes.triangle(cx + fx * r, cy - fz * r, cx - fz * r * 0.6f - fx * r * 0.6f, cy - fx * r * 0.6f + fz * r * 0.6f,
                cx + fz * r * 0.6f - fx * r * 0.6f, cy + fx * r * 0.6f + fz * r * 0.6f);
        shapes.end();
        shapes.begin(ShapeRenderer.ShapeType.Line);
        shapes.setColor(0, 0, 0, 0.8f);
        shapes.rect(mx, my, size, size);
        shapes.end();
        drawText("N", mx + size / 2, my + size - 2 * s, 0.7f, tmpC.set(1f, 0.9f, 0.3f, 1f), 1);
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

    private void drawBigMap(GameWorld w) {
        float H = H(), W = W();
        float size = H * 0.92f, mx = (W - size) / 2, my = (H - size) / 2;
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        shapes.setColor(0, 0, 0, 0.7f); shapes.rect(0, 0, W, H);
        shapes.end();
        batch.begin();
        batch.draw(mapTexture, mx, my, size, size, 0, 0, CityMap.SIZE, CityMap.SIZE, false, false);
        batch.end();
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        float k = size / CityMap.SIZE;
        for (CityMap.PointOfInterest p : w.city.pois) {
            poiColor(p.type);
            shapes.circle(mx + p.pos.x / CityMap.CELL * k, my + size - p.pos.z / CityMap.CELL * k, 5 * scale, 12);
        }
        for (float[] m : markers) {
            shapes.setColor(m[2], m[3], m[4], 1);
            shapes.circle(mx + m[0] / CityMap.CELL * k, my + size - m[1] / CityMap.CELL * k, 6 * scale, 12);
        }
        shapes.setColor(1, 1, 1, 1);
        shapes.circle(mx + w.player.pos.x / CityMap.CELL * k, my + size - w.player.pos.z / CityMap.CELL * k, 6 * scale, 12);
        shapes.end();
        batch.begin();
        for (CityMap.PointOfInterest p : w.city.pois) {
            if (p.type.equals("spawn")) continue;
            drawText(p.name, mx + p.pos.x / CityMap.CELL * k + 8 * scale, my + size - p.pos.z / CityMap.CELL * k + 5 * scale,
                    0.6f, tmpC.set(1, 1, 1, 1), 0);
        }
        // Legende
        String[] names = {"Waffenladen", "Autohaus", "Spital", "Polizei", "Flughafen", "Auftrag", "Anderes"};
        String[] types = {"weapon_shop", "car_shop", "hospital", "police", "airport", "mission", "other"};
        float lx = 14 * scale, ly = H - 20 * scale, rowH = pf.height(PixelFont.px(scale, 0.7f)) + 8 * scale;
        batch.end();
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        for (int i = 0; i < types.length; i++) {
            poiColor(types[i]);
            shapes.circle(lx + 5 * scale, ly - i * rowH - rowH / 2 + 4 * scale, 5 * scale, 12);
        }
        shapes.setColor(1, 1, 1, 1);
        shapes.circle(lx + 5 * scale, ly - types.length * rowH - rowH / 2 + 4 * scale, 5 * scale, 12);
        shapes.end();
        batch.begin();
        for (int i = 0; i < names.length; i++)
            drawText(names[i], lx + 16 * scale, ly - i * rowH, 0.7f, tmpC.set(1, 1, 1, 1), 0);
        drawText("DU", lx + 16 * scale, ly - names.length * rowH, 0.7f, tmpC.set(1, 1, 1, 1), 0);
        drawText("KARTE: TIPPE AUF KARTE-KNOPF ZUM SCHLIESSEN", W / 2, 14 * scale + pf.height(PixelFont.px(scale, 0.6f)), 0.6f, tmpC.set(0.8f, 0.8f, 0.8f, 1), 1);
        batch.end();
    }

    @Override
    public void dispose() {
        batch.dispose(); shapes.dispose(); font.dispose(); pf.dispose();
        if (mapTexture != null) mapTexture.dispose();
        if (mapPixmap != null) { mapPixmap.dispose(); mapPixmap = null; }
    }
}
