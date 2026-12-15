package ch.blockcity.ui;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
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
    public boolean showBigMap;
    /** Zusätzliche Kartenmarker (z.B. Missionsziel). Werden von Systemen pro Frame gesetzt und vom HUD geleert. */
    public final Array<float[]> markers = new Array<>(); // {x, z, r, g, b}
    public float scale = 1f;
    private final TouchControls touch;

    public Hud(GameWorld w, TouchControls touch) {
        this.touch = touch;
        font.getRegion().getTexture().setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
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
                    case CityMap.PARK: case CityMap.TREE: c = 0x4a9a40ff; break;
                    case CityMap.RUNWAY: c = 0x303034ff; break;
                    case CityMap.PLAZA: c = 0x8a8680ff; break;
                    default: c = 0x6a9a58ff;
                }
                pm.drawPixel(x, z, c);
            }
        mapTexture = new Texture(pm);
        pm.dispose();
    }

    public void resize(int width, int height) {
        cam.setToOrtho(false, width, height);
        scale = height / 400f;
        font.getData().setScale(Math.max(1f, scale * 1.1f));
        touch.layout();
    }

    public void begin() {
        cam.update();
        batch.setProjectionMatrix(cam.combined);
        shapes.setProjectionMatrix(cam.combined);
    }

    public float W() { return Gdx.graphics.getWidth(); }
    public float H() { return Gdx.graphics.getHeight(); }

    public void render(GameWorld w) {
        begin();
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        float W = W(), H = H(), s = scale;

        // Balken und Touch-Knöpfe
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        float bx = 10 * s, by = H - 18 * s, bw = 110 * s, bh = 8 * s;
        shapes.setColor(0, 0, 0, 0.5f); shapes.rect(bx - 2, by - 2, bw + 4, bh + 4);
        shapes.setColor(0.9f, 0.15f, 0.15f, 0.9f); shapes.rect(bx, by, bw * w.player.health / w.player.maxHealth, bh);
        if (w.player.armor > 0) {
            shapes.setColor(0.3f, 0.6f, 1f, 0.9f); shapes.rect(bx, by - 6 * s, bw * w.player.armor / 100f, 4 * s);
        }
        for (TouchControls.TouchButton b : touch.buttons) {
            if (!touch.active(b)) continue;
            shapes.setColor(1, 1, 1, b.held ? 0.45f : 0.22f);
            shapes.circle(b.x, b.y, b.radius, 28);
        }
        if (touch.joyPointer >= 0) {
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
            float sx = W - (20 + i * 18) * s, sy = H - 40 * s;
            if (i < w.wantedLevel) shapes.setColor(1f, 0.85f, 0.1f, 1f); else shapes.setColor(1, 1, 1, 0.15f);
            star(sx, sy, 7 * s);
        }
        shapes.end();

        drawMinimap(w);

        batch.begin();
        font.setColor(0.4f, 1f, 0.45f, 1f);
        text(String.format("CHF %,d", w.money).replace(',', '\''), W - 10 * s, H - 8 * s, true);
        for (TouchControls.TouchButton b : touch.buttons) {
            if (!touch.active(b)) continue;
            font.setColor(1, 1, 1, 0.9f);
            layout.setText(font, b.label);
            font.draw(batch, b.label, b.x - layout.width / 2, b.y + layout.height / 2);
        }
        float ty = H * 0.78f;
        for (GameWorld.Toast t : w.toasts) {
            font.setColor(t.color.r, t.color.g, t.color.b, Math.min(1f, t.time * 2f));
            layout.setText(font, t.text);
            font.draw(batch, t.text, (W - layout.width) / 2, ty);
            ty -= layout.height * 1.8f;
        }
        if (w.player.vehicle != null) {
            font.setColor(1, 1, 1, 0.9f);
            text(w.player.vehicle.displayName + "  " + Math.round(Math.abs(w.player.vehicle.speed) * 3.6f) + " km/h", 10 * s, 20 * s + font.getLineHeight(), false);
        }
        if (w.player.dead) {
            font.setColor(1, 0.2f, 0.2f, 1);
            layout.setText(font, "AUSGESCHALTET");
            font.draw(batch, "AUSGESCHALTET", (W - layout.width) / 2, H / 2);
        }
        batch.end();

        for (Overlay o : overlays) o.draw(w, this);
        if (showBigMap) drawBigMap(w);
        markers.clear();
    }

    public void text(String s, float x, float y, boolean alignRight) {
        if (alignRight) { layout.setText(font, s); x -= layout.width; }
        font.draw(batch, s, x, y);
    }

    private void star(float x, float y, float r) {
        float[] v = new float[20];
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

    private void drawMinimap(GameWorld w) {
        float s = scale, size = 95 * s, mx = 10 * s, my = H() - 30 * s - size;
        int cells = 48; // sichtbarer Radius in Zellen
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
        font.setColor(Color.WHITE);
        for (CityMap.PointOfInterest p : w.city.pois) {
            if (p.type.equals("spawn")) continue;
            font.draw(batch, p.name, mx + p.pos.x / CityMap.CELL * k + 8 * scale, my + size - p.pos.z / CityMap.CELL * k + 5 * scale);
        }
        batch.end();
    }

    @Override
    public void dispose() {
        batch.dispose(); shapes.dispose(); font.dispose();
        if (mapTexture != null) mapTexture.dispose();
    }
}
