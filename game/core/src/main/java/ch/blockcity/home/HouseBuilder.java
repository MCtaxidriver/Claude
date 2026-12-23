package ch.blockcity.home;

import ch.blockcity.city.CityMap;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.BoxShapeBuilder;

/**
 * Betretbare Häuser mit Garage (Klötzchen). Ursprung = Mitte des Grundstücks, Eingang bei -Z.
 * Haus links, Garage rechts daneben. Je teurer, desto grösser und schöner.
 */
final class HouseBuilder {
    private HouseBuilder() {}

    static final float H = 3.6f;

    /** Masse eines Haustyps (Meter) und Farben. */
    static final class Spec {
        final int cells; final float w, d, gw; final int wall, trim, roof, floor; final boolean upper, pool;
        Spec(int cells, float w, float d, float gw, int wall, int trim, int roof, int floor, boolean upper, boolean pool) {
            this.cells = cells; this.w = w; this.d = d; this.gw = gw; this.wall = wall; this.trim = trim; this.roof = roof; this.floor = floor; this.upper = upper; this.pool = pool;
        }
        float lot() { return cells * CityMap.CELL; }
        float x0() { return -lot() / 2f + 1f; }
        float zf() { return -lot() / 2f + 5f; }
        float doorX() { return x0() + w / 2f; }
        float garX() { return x0() + w + 1f + gw / 2f; }
        float bedX() { return x0() + 1.5f; }
        float bedZ() { return zf() + d - 1.8f; }
        float wardX() { return x0() + w - 0.9f; }
        float wardZ() { return zf() + d - 1.6f; }
    }

    static Spec spec(String id) {
        switch (id) {
            case "beach": return new Spec(2, 8f, 8f, 5f, 0xb07a48, 0xf0e6d0, 0x6a4a30, 0xd8c09a, false, false);
            case "penthouse": return new Spec(2, 8.5f, 9f, 5f, 0xeeeeee, 0x30363e, 0x2a2e36, 0xc8ccd2, true, false);
            case "villa": return new Spec(3, 12.5f, 11f, 8f, 0xf2e2c0, 0xffffff, 0xb2452e, 0xb88a5a, false, true);
            case "estate": return new Spec(3, 13f, 13f, 8f, 0xfafafa, 0xd8b040, 0x30343c, 0x8a6a4a, true, true);
            case "seeburg": return new Spec(2, 8f, 9f, 5f, 0xf6efe0, 0x3a78a8, 0xc46a3e, 0xc8a070, true, false);
            case "tannfels": return new Spec(2, 8.5f, 8.5f, 5f, 0x8a5a34, 0xe8d8b0, 0x5a3a28, 0xb07a48, true, false);
            case "eisenau": return new Spec(2, 8.5f, 8f, 5f, 0x9c4f3a, 0xd8d0c0, 0x4a4a50, 0x8a7460, false, false);
            case "kornried": return new Spec(3, 12f, 10f, 9f, 0xe8dcc0, 0x7a3a28, 0x8a3a2a, 0xa8784a, true, false);
            case "westfeld": return new Spec(2, 8f, 8.5f, 5f, 0xb8d0dc, 0xffffff, 0x3a4a5a, 0xb09070, false, false);
            case "hochwil": return new Spec(3, 13f, 12f, 8f, 0x2c3038, 0xd8dce2, 0x1c2026, 0xd0d0d0, true, true);
            case "schneehorn": return new Spec(2, 8.5f, 9f, 5f, 0x6a4a30, 0xf4f4f0, 0xe8ecf0, 0xa07040, true, false);
            case "kurvental": return new Spec(3, 13f, 13f, 8f, 0xf4f4f4, 0xd22a22, 0x202228, 0x3a3a40, true, true);
            case "palmenhain": return new Spec(3, 12.5f, 10f, 8f, 0xfff4dc, 0x38b0a8, 0xe0a060, 0xe0c8a0, false, true);
            default: return new Spec(2, 8f, 7.5f, 5f, 0xd8c8a8, 0x8a7a64, 0x7a4a3a, 0xa08060, false, false);
        }
    }

    private static final long ATTR = Usage.Position | Usage.Normal;
    private static MeshPartBuilder b;
    private static ModelBuilder mb;
    private static int part;

    private static void col(int rgb) { col(rgb, 0f); }
    private static void col(int rgb, float glow) {
        Color c = new Color(((rgb >> 16) & 255) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f, 1f);
        Material m = glow > 0 ? new Material(ColorAttribute.createDiffuse(c), ColorAttribute.createEmissive(new Color(c.r * glow, c.g * glow, c.b * glow, 1f)))
                : new Material(ColorAttribute.createDiffuse(c));
        b = mb.part("p" + (part++), GL20.GL_TRIANGLES, ATTR, m);
    }
    /** Haustür mit der Angel im Ursprung, das Blatt läuft nach +X. */
    static Model tuerblatt() {
        mb = new ModelBuilder(); mb.begin(); part = 0;
        col(0x7a4a2c); box(0.88f, 0.02f, 0, 1.76f, 2.36f, 0.08f);
        col(0x5e3820); box(0.88f, 0.25f, 0, 1.3f, 0.8f, 0.1f); box(0.88f, 1.25f, 0, 1.3f, 0.8f, 0.1f);
        col(0xe0c060); box(1.62f, 0.95f, 0, 0.07f, 0.22f, 0.18f);
        return mb.end();
    }
    /** Box mit Unterkante y0 (statt Mitte). */
    private static void box(float x, float y0, float z, float w, float h, float d) { BoxShapeBuilder.build(b, x, y0 + h / 2f, z, w, h, d); }

    static Model build(Spec s) {
        mb = new ModelBuilder(); part = 0;
        mb.begin();
        float L = s.lot(), x0 = s.x0(), zf = s.zf(), W = s.w, D = s.d, cx = x0 + W / 2f, cz = zf + D / 2f;
        // Grundstück: Rasen, Weg, Einfahrt
        col(0x5a9a48); box(0, 0f, 0, L - 0.2f, 0.04f, L - 0.2f);
        col(0xb8b0a0); box(s.doorX(), 0f, (zf - L / 2f) / 2f, 1.6f, 0.07f, zf + L / 2f);
        col(0x6a6a6e); box(s.garX(), 0f, (zf + 7f - L / 2f) / 2f, s.gw, 0.06f, zf + 7f + L / 2f);
        // Boden innen
        col(s.floor); box(cx, 0.04f, cz, W - 0.4f, 0.06f, D - 0.4f);
        col(0x8a2a3a); box(cx + W * 0.1f, 0.1f, zf + D * 0.38f, W * 0.4f, 0.02f, D * 0.3f); // Teppich
        // Wände (Tür in der Mitte vorne)
        col(s.wall);
        float dl = s.doorX() - 0.9f, dr = s.doorX() + 0.9f;
        box((x0 + dl) / 2f, 0f, zf + 0.15f, dl - x0, H, 0.3f);
        box((dr + x0 + W) / 2f, 0f, zf + 0.15f, x0 + W - dr, H, 0.3f);
        box(s.doorX(), 2.4f, zf + 0.15f, 1.8f, H - 2.4f, 0.3f);
        box(x0 + 0.15f, 0f, cz, 0.3f, H, D); box(x0 + W - 0.15f, 0f, cz, 0.3f, H, D);
        box(cx, 0f, zf + D - 0.15f, W, H, 0.3f);
        // Fenster (vorne und seitlich, leuchten nachts leicht)
        col(0x9ac8e8, 0.25f);
        for (int i = 0; i < 2; i++) { float fx = i == 0 ? (x0 + dl) / 2f : (dr + x0 + W) / 2f; box(fx, 1.1f, zf - 0.02f, Math.min(2f, (dl - x0) * 0.6f), 1.2f, 0.06f); }
        box(x0 - 0.02f, 1.1f, cz, 0.06f, 1.2f, D * 0.4f); box(x0 + W + 0.02f, 1.1f, cz, 0.06f, 1.2f, D * 0.4f);
        // Zierleisten und Türrahmen (Dach: buildRoof)
        col(s.trim);
        box(cx, H - 0.15f, zf, W + 0.2f, 0.3f, 0.4f);
        box(s.doorX() - 1f, 0f, zf - 0.05f, 0.2f, 2.6f, 0.16f); box(s.doorX() + 1f, 0f, zf - 0.05f, 0.2f, 2.6f, 0.16f); // Türrahmen
        box(s.doorX(), 2.4f, zf - 0.05f, 2.2f, 0.2f, 0.16f);
        // Möbel: Bett, Schrank, Sofa, TV, Tisch, Lampe, Pflanze
        float bx = s.bedX() + 0.6f, bz = s.bedZ();
        col(0x5a3a24); box(bx, 0.1f, bz, 2f, 0.45f, 2.6f); box(bx, 0.1f, bz + 1.25f, 2f, 1.1f, 0.15f);
        col(0xf4f4f0); box(bx, 0.55f, bz, 1.8f, 0.2f, 2.4f);
        col(0x3a6ab0); box(bx, 0.6f, bz - 0.4f, 1.85f, 0.2f, 1.5f);
        col(0xffffff); box(bx, 0.75f, bz + 0.9f, 1.4f, 0.18f, 0.4f);
        col(0x6a4a30); box(s.wardX(), 0.1f, s.wardZ(), 1.2f, 2.3f, 0.8f);
        col(0xc8a070); box(s.wardX() - 0.31f, 1.1f, s.wardZ() - 0.41f, 0.05f, 0.25f, 0.05f); box(s.wardX() + 0.31f, 1.1f, s.wardZ() - 0.41f, 0.05f, 0.25f, 0.05f);
        float sx = x0 + W * 0.68f, sz = zf + D * 0.32f;
        col(0x4a4a58); box(sx, 0.1f, sz, 2.4f, 0.45f, 0.9f); box(sx, 0.1f, sz + 0.4f, 2.4f, 0.9f, 0.2f); box(sx - 1.15f, 0.1f, sz, 0.2f, 0.7f, 0.9f); box(sx + 1.15f, 0.1f, sz, 0.2f, 0.7f, 0.9f);
        col(0x6a4a30); box(sx, 0.1f, sz - 1.3f, 1.2f, 0.4f, 0.7f);
        col(0x15151a); box(sx, 0.1f, zf + 0.6f, 1.6f, 0.5f, 0.45f); box(sx, 0.75f, zf + 0.55f, 1.9f, 1.05f, 0.1f);
        col(0x5ab0ff, 0.6f); box(sx, 0.8f, zf + 0.62f, 1.75f, 0.95f, 0.02f);
        col(0x3a8a3a); box(x0 + 0.7f, 0.1f, zf + 0.8f, 0.6f, 1.1f, 0.6f);
        col(0xfff0c0, 0.8f); box(x0 + W - 0.6f, 0.1f, zf + D * 0.5f, 0.35f, 1.6f, 0.35f);
        if (s.cells >= 3) { // Küche
            col(0xdcdcdc); box(x0 + 0.65f, 0.1f, zf + D * 0.45f, 0.9f, 0.9f, 3f);
            col(0x303030); box(x0 + 0.65f, 1f, zf + D * 0.45f, 0.92f, 0.05f, 3.02f);
        }
        // Garage: Seiten, Rückwand, Dach, offenes Tor vorne
        float gx = s.garX(), gd = 7f, gz = zf + gd / 2f;
        col(s.wall);
        box(gx - s.gw / 2f + 0.15f, 0f, gz, 0.3f, 3f, gd); box(gx + s.gw / 2f - 0.15f, 0f, gz, 0.3f, 3f, gd);
        box(gx, 0f, zf + gd - 0.15f, s.gw, 3f, 0.3f);
        col(s.roof); box(gx, 3f, gz, s.gw + 0.4f, 0.25f, gd + 0.3f);
        col(s.trim); box(gx, 2.6f, zf + 0.1f, s.gw, 0.4f, 0.2f);
        col(0xffe070, 0.7f); box(gx, 2.3f, zf + 0.25f, 0.8f, 0.12f, 0.12f);
        if (s.pool) {
            float px = cx, pz = -L / 2f + 2.4f;
            col(0xe8e4d8); box(px + 2.5f, 0f, pz, 6.4f, 0.12f, 3.2f);
            col(0x2a9ae0, 0.35f); box(px + 2.5f, 0.05f, pz, 5.6f, 0.1f, 2.4f);
        }
        return mb.end();
    }

    /** Dach (ganz geschlossen) und Obergeschoss: eigenes Modell, wird ausgeblendet, wenn der Spieler drin ist. */
    static Model buildRoof(Spec s) {
        mb = new ModelBuilder(); part = 0;
        mb.begin();
        float zf = s.zf(), W = s.w, D = s.d, cx = s.x0() + W / 2f, cz = zf + D / 2f;
        col(s.roof);
        box(cx, H, cz + 0.1f, W + 0.6f, 0.3f, D + 0.6f);
        box(cx, H, zf - 0.3f, W + 0.6f, 0.25f, 1.2f); // Vordach
        if (s.upper) { // Obergeschoss über dem hinteren Teil
            float rz0 = zf + D * 0.45f;
            col(s.wall); box(cx, H + 0.3f, (rz0 + zf + D) / 2f, W - 0.4f, 2.8f, zf + D - rz0 - 0.4f);
            col(0x9ac8e8, 0.3f); box(cx, H + 1.2f, rz0 + 0.18f, W * 0.7f, 1.3f, 0.06f);
            col(s.roof); box(cx, H + 3.1f, (rz0 + zf + D) / 2f, W + 0.3f, 0.3f, zf + D - rz0 + 0.3f);
        }
        return mb.end();
    }

    private static void dach(CityMap m, float x, float y, float z0, float z1, float breite, float dick) {
        m.fest(x - breite / 2, y, z0, x + breite / 2, y + dick, z1);
    }

    /** Wände von Haus und Garage als Kollision (Welt-Ursprung ox, oz). Tür und Garagentor bleiben offen. */
    static void colliders(CityMap m, Spec s, float ox, float oy, float oz) {
        float mx = ox + s.x0() + s.w / 2f, vz = oz + s.zf(), hz = vz + s.d;
        dach(m, mx, oy + H, vz - .2f, hz + .4f, s.w + .6f, .3f);
        dach(m, mx, oy + H, vz - .9f, vz + .3f, s.w + .6f, .25f); // Vordach
        dach(m, ox + s.garX(), oy + 3f, vz - .15f, vz + 7.15f, s.gw + .4f, .25f);
        if (s.upper) {
            float rz = vz + s.d * .45f;
            dach(m, mx, oy + H + .3f, rz + .2f, hz - .2f, s.w - .4f, 2.8f);
            dach(m, mx, oy + H + 3.1f, rz - .15f, hz + .15f, s.w + .3f, .3f);
        }
        float x0 = ox + s.x0(), zf = oz + s.zf(), W = s.w, D = s.d, top = oy + H;
        float dl = ox + s.doorX() - 0.9f, dr = ox + s.doorX() + 0.9f;
        m.addBox(x0, zf, dl, zf + 0.3f, top);
        m.addBox(dr, zf, x0 + W, zf + 0.3f, top);
        m.addBox(x0, zf, x0 + 0.3f, zf + D, top);
        m.addBox(x0 + W - 0.3f, zf, x0 + W, zf + D, top);
        m.addBox(x0, zf + D - 0.3f, x0 + W, zf + D, top);
        m.addBox(ox + s.wardX() - 0.6f, oz + s.wardZ() - 0.4f, ox + s.wardX() + 0.6f, oz + s.wardZ() + 0.4f, oy + 2.4f);
        float gx = ox + s.garX(), gw = s.gw;
        m.addBox(gx - gw / 2f, zf, gx - gw / 2f + 0.3f, zf + 7f, oy + 3f);
        m.addBox(gx + gw / 2f - 0.3f, zf, gx + gw / 2f, zf + 7f, oy + 3f);
        m.addBox(gx - gw / 2f, zf + 6.7f, gx + gw / 2f, zf + 7f, oy + 3f);
        // NPCs (Passanten, Banden, Polizei, Zombies) dürfen weder ins Haus noch in die Garage
        m.addNpcBox(x0 - 0.2f, zf - 0.6f, x0 + W + 0.2f, zf + D + 0.2f);
        m.addNpcBox(gx - gw / 2f - 0.2f, zf - 0.6f, gx + gw / 2f + 0.2f, zf + 7.2f);
    }
}
