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
        /** 0 = einfaches Haus, sonst die Bauform aus {@link Villen}. */
        int form;
        /** Abstand des Hauses vom linken Rand und Garagenplätze. Bis drei Autos stehen sie sichtbar vor dem Haus, darüber gibt es eine Tiefgarage. */
        float links = 1, vorn = 5;
        int plaetze = 1;
        Etagen.Etage[] etagen;
        Spec form(int f, float links, float vorn) { form = f; this.links = links; this.vorn = vorn; return this; }
        boolean tief() { return plaetze > 3; }
        Spec(int cells, float w, float d, float gw, int wall, int trim, int roof, int floor, boolean upper, boolean pool) {
            this.cells = cells; this.w = w; this.d = d; this.gw = gw; this.wall = wall; this.trim = trim; this.roof = roof; this.floor = floor; this.upper = upper; this.pool = pool;
        }
        float lot() { return cells * CityMap.CELL; }
        float x0() { return -lot() / 2f + links; }
        float zf() { return -lot() / 2f + vorn; }
        float doorX() { return x0() + w / 2f; }
        float garX() { return x0() + w + 1f + gw / 2f; }
        /** Stellplatz k im Freien: x, z in Metern ab der Mitte des Grundstücks. */
        float platzX(int k) {
            if (plaetze == 1) return garX();
            if (k == 2) return x0() + (w / 2 - .9f) / 2;
            float a = x0() + w + .5f, b = lot() / 2 - .2f;
            return a + (b - a) * (k == 0 ? .25f : .75f);
        }
        float platzZ(int k) { return k == 2 && plaetze > 2 ? zf() - 2.6f : zf() + 1.2f; }
        float platzB(int k) { return k == 2 && plaetze > 2 || plaetze == 1 ? 2.9f : Math.min(2.9f, (lot() / 2 - .7f - x0() - w) / 2); }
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
            case "nord": return new Spec(2, 7.5f, 7f, 5f, 0xd86a4a, 0xf4ece0, 0x3a4048, 0xc09a6a, false, false);
            case "hafen": return new Spec(2, 8.5f, 8f, 5f, 0x8a9aa4, 0xe8b040, 0x3a4650, 0x9a8a78, true, false);
            case "rebhaus": return new Spec(3, 12.5f, 10f, 8f, 0xead6b4, 0x6a8a4a, 0x9a5a3a, 0xa8784a, true, true);
            case "seeblick": return new Spec(4, 15f, 12f, 7f, 0xf4f4f2, 0x8a5c36, 0xe4e4e0, 0xc8b496, false, true).form(1, 4, 9);
            case "residenz": return new Spec(5, 18f, 13f, 7f, 0xf0dfc0, 0xffffff, 0xa84a30, 0xc8a070, false, true).form(2, 8, 15);
            case "turm": return new Spec(4, 15f, 12f, 7f, 0xb8b0a4, 0x5a4030, 0x3c4a5c, 0x8a5a34, false, false).form(3, 5, 9);
            case "terrassen": return new Spec(5, 20f, 14f, 7f, 0xfafafa, 0x3a4048, 0xdcdcd8, 0xb8b8b4, false, true).form(4, 4, 10);
            case "rund": return new Spec(5, 17f, 14f, 7f, 0xfff6e4, 0x30a8a0, 0xf4f4f0, 0xe0c8a0, false, true).form(5, 7, 12);
            case "schloss": return new Spec(6, 22f, 16f, 7f, 0xe4d8c4, 0x6a5a4a, 0x2e4468, 0x7a4a2c, false, false).form(6, 10, 16);
            case "klippe": return new Spec(8, 24f, 17f, 8f, 0x3c444e, 0xc87a44, 0x2a3038, 0x8a8f96, false, true).form(7, 18, 18);
            default: return new Spec(2, 8f, 7.5f, 5f, 0xd8c8a8, 0x8a7a64, 0x7a4a3a, 0xa08060, false, false);
        }
    }

    private static final long ATTR = Usage.Position | Usage.Normal;
    static MeshPartBuilder b;
    private static ModelBuilder mb;
    private static int part;

    static void col(int rgb) { col(rgb, 0f); }
    static void col(int rgb, float glow) {
        Color c = new Color(((rgb >> 16) & 255) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f, 1f);
        Material m = glow > 0 ? new Material(ColorAttribute.createDiffuse(c), ColorAttribute.createEmissive(new Color(c.r * glow, c.g * glow, c.b * glow, 1f)))
                : ch.blockcity.render.Glanz.koernig(new Material(ColorAttribute.createDiffuse(c)));
        if (rgb == 0x8cc4e0 || rgb == 0x9ac8e8) m.id = "villenglas"; // bekommt später die Scheiben der Stadt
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
    static void box(float x, float y0, float z, float w, float h, float d) { BoxShapeBuilder.build(b, x, y0 + h / 2f, z, w, h, d); }

    static Model build(Spec s) {
        mb = new ModelBuilder(); part = 0;
        mb.begin();
        float L = s.lot(), x0 = s.x0(), zf = s.zf(), W = s.w, D = s.d, cx = x0 + W / 2f, cz = zf + D / 2f;
        // Grundstück: Rasen, Weg, Einfahrt
        col(0x5a9a48); box(0, 0f, 0, L - 0.2f, 0.04f, L - 0.2f);
        col(0xb8b0a0); box(s.doorX(), 0f, (zf - L / 2f) / 2f, 1.6f, 0.07f, zf + L / 2f);
        if (s.tief()) { col(0x6a6a6e); box(s.garX(), 0f, (zf - L / 2f) / 2f, s.gw, 0.06f, zf + L / 2f); }
        // Boden innen
        col(s.floor); box(cx, 0.04f, cz, W - 0.4f, 0.06f, D - 0.4f);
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
        if (s.tief()) Villen.einfahrt(s); else Villen.parkplaetze(s);
        if (s.form > 0) { Villen.unten(s); return mb.end(); }
        garten(s, x0, zf, W, D, dl, dr, L);
        if (s.pool) {
            float px = cx, pz = -L / 2f + 2.4f;
            col(0xe8e4d8); box(px + 2.5f, 0f, pz, 6.4f, 0.12f, 3.2f);
            col(0x2a9ae0, 0.08f); box(px + 2.5f, 0.05f, pz, 5.6f, 0.1f, 2.4f);
        }
        return mb.end();
    }

    /** Läden, Blumenkisten, Beete, Bank und Briefkasten: Mein Haus soll nach Zuhause aussehen. Alles an der Wand, nichts steht im Weg. */
    private static void garten(Spec s, float x0, float zf, float W, float D, float dl, float dr, float L) {
        int laden = s.trim == s.wall ? 0x4a7a5a : s.wall % 3 == 0 ? 0x3f6b4a : s.wall % 3 == 1 ? 0x9a4a3a : 0x3d5877; int[] bl = {0xe04a4a, 0xf4c542, 0xf08ab0, 0xffffff};
        for (int i = 0; i < 2; i++) {
            float fx = i == 0 ? (x0 + dl) / 2f : (dr + x0 + W) / 2f, fb = Math.min(2f, (dl - x0) * .6f); col(0xf2ecdf); box(fx, 1f, zf - .02f, fb + .24f, .1f, .16f); box(fx, 2.3f, zf - .02f, fb + .24f, .1f, .14f); box(fx, 1.1f, zf - .05f, .07f, 1.2f, .06f); col(laden); for (int q = -1; q <= 1; q += 2) box(fx + q * (fb / 2 + .28f), 1f, zf - .03f, .42f, 1.4f, .08f);
            col(0x8a5636); box(fx, .74f, zf - .2f, fb, .24f, .34f); col(0x4a9440); box(fx, .98f, zf - .2f, fb - .1f, .14f, .28f); for (int k = 0; k < 5; k++) { col(bl[(k + i) % 4]); box(fx + (k - 2) * fb * .19f, 1.08f, zf - .22f, .18f, .16f, .2f); }
            col(0x6b4a32); float bb = dl - x0 - .5f; box(fx, .03f, zf - .45f, bb, .12f, .8f); for (int k = 0; k < 6; k++) { float bx = fx + (k - 2.5f) * bb / 6.3f; col(k % 2 == 0 ? 0x3f8a3a : 0x57a048); box(bx, .15f, zf - .42f, .42f, .3f + .08f * (k % 3), .42f); col(bl[k % 4]); box(bx, .45f + .08f * (k % 3), zf - .46f, .22f, .16f, .22f); }
        }
        for (int q = -1; q <= 1; q += 2) { col(0xb06a44); box(s.doorX() + q * 1.35f, .04f, zf - .4f, .42f, .42f, .42f); col(0x3f8a3a); box(s.doorX() + q * 1.35f, .46f, zf - .4f, .5f, .8f, .5f); } // Töpfe neben der Tür
        col(0xffe0a0, .7f); for (int q = -1; q <= 1; q += 2) box(s.doorX() + q * 1.35f, 1.9f, zf - .1f, .16f, .3f, .2f); col(0x8a3a34); box(s.doorX(), .07f, zf - .55f, 1.1f, .04f, .6f);
        col(0xd8482e); box(x0 + W - .5f, .7f, zf - 1.2f, .4f, .35f, .5f); col(0x6a5a48); box(x0 + W - .5f, 0, zf - 1.2f, .1f, .7f, .1f); // Briefkasten
        for (int i = 0; i < 6; i++) { float z = zf + D * (i + .5f) / 6; col(i % 2 == 0 ? 0x4a9440 : 0x3f8038); box(x0 - .35f, .04f, z, .6f, .6f + .2f * (i % 3), D / 6.4f); } // Hecke an der Seite
    }

    /** Dach (ganz geschlossen) und Obergeschoss: eigenes Modell, wird ausgeblendet, wenn der Spieler drin ist. */
    static Model buildRoof(Spec s) {
        mb = new ModelBuilder(); part = 0;
        mb.begin();
        float zf = s.zf(), W = s.w, D = s.d, cx = s.x0() + W / 2f, cz = zf + D / 2f;
        if (s.form > 0) { Villen.oben(s); Etagen.aussen(s); return mb.end(); }
        Etagen.aussen(s);
        if (giebel(s)) { // Landhäuser bekommen ein richtiges Satteldach statt eines Deckels
            col(s.roof); box(cx, H, cz, W + .1f, .12f, D + .1f);
            float y = H + .1f;
            if (s.upper) { col(s.wall); box(cx, y, cz, W, 2.7f, D); col(0x9ac8e8, .3f); for (int i = -1; i <= 1; i += 2) { box(cx + i * W * .24f, y + .8f, zf - .02f, 1.3f, 1.2f, .06f); box(cx + i * (W / 2 + .02f), y + .8f, cz, .06f, 1.2f, 1.6f); } y += 2.7f; }
            Villen.giebel(cx, y, cz, W + 1, W * .36f, D + 1.2f, false, s.roof, s.wall);
            col(0x8a5040); box(cx + W * .25f, y + W * .1f, cz + D * .2f, .8f, W * .36f, .8f);
            return mb.end();
        }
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

    /** Welche einfachen Häuser ein Satteldach tragen. */
    static boolean giebel(Spec s) { return s.form == 0 && s.w < 12.6f && s.wall != 0xeeeeee && s.wall != 0x8a9aa4; }

    static void dach(CityMap m, float x, float y, float z0, float z1, float breite, float dick) {
        m.fest(x - breite / 2, y, z0, x + breite / 2, y + dick, z1);
    }

    /** Wände von Haus und Garage als Kollision (Welt-Ursprung ox, oz). Tür und Garagentor bleiben offen. */
    static void colliders(CityMap m, Spec s, float ox, float oy, float oz) {
        Etagen.koerper(m, s, ox, oy, oz);
        if (s.form > 0) { Villen.koerper(m, s, ox, oy, oz); return; }
        float mx = ox + s.x0() + s.w / 2f, vz = oz + s.zf(), hz = vz + s.d;
        dach(m, mx, oy + H, vz - .2f, hz + .4f, s.w + .6f, .3f);
        dach(m, mx, oy + H, vz - .9f, vz + .3f, s.w + .6f, .25f); // Vordach
        if (giebel(s)) { float y = oy + H + .1f, h = s.w * .36f; if (s.upper) { dach(m, mx, y, vz, hz, s.w, 2.7f); y += 2.7f; } for (int i = 0; i < 6; i++) dach(m, mx, y + h * i / 6, vz - .5f, hz + .5f, (s.w + 1) * (1 - i / 6f), h / 6); }
        else if (s.upper) {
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
        Einrichtung.koerper(m, s, ox, oy, oz);
        if (s.tief()) Villen.einfahrtKoerper(m, s, ox, oy, oz);
        // NPCs (Passanten, Banden, Polizei, Zombies) dürfen weder ins Haus noch in die Garage
        m.addNpcBox(x0 - 0.2f, zf - 0.6f, x0 + W + 0.2f, zf + D + 0.2f);
    }
}
