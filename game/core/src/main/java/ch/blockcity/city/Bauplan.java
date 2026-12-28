package ch.blockcity.city;

import ch.blockcity.innen.Stockwerke;
import com.badlogic.gdx.graphics.Color;
import static ch.blockcity.city.CityMap.*;

/**
 * Baukörper und Dachaufbauten aller Häuser. Ich beschreibe hier einmal, was wo steht. Der Renderer zeichnet es,
 * {@link Koerper} macht es fest.
 */
public final class Bauplan {
    private final Stift s;
    private final InselBauten inseln;
    private final Color c = new Color();

    public Bauplan(Stift s) { this.s = s; inseln = new InselBauten(s); }

    private static float hash(int a, int b, int s) { return Mobiliar.hash(a, b, s); }
    private void farbe(float r, float g, float b, float a) { s.farbe(r, g, b); }
    private void farbe(Color c) { s.farbe(c.r, c.g, c.b); }
    private void box(float cx, float cy, float cz, float w, float h, float d) { s.box(cx, cy, cz, w, h, d); }
    private void box(float cx, float cy, float cz, float w, float h, float d, float r, float g, float b) { s.farbe(r, g, b); s.box(cx, cy, cz, w, h, d); }
    private void roh(float cx, float cy, float cz, float w, float h, float d) { s.roh(cx, cy, cz, w, h, d); }
    private void flat(float x0, float z0, float x1, float z1, float y) { s.flat(x0, z0, x1, z1, y); }
    private void giebel(float cx, float y, float cz, float w, float h, float d, boolean laengs) { s.giebel(cx, y, cz, w, h, d, laengs); }
    /** Hat das Haus eine eigene Form? Dann zeichnet {@link InselBauten} alles. */
    public boolean eigen(Building b) { return inseln.eigen(b); }

    /** Klimaanlagen, Wassertank, Antenne und Kamine. */
    public void dach(Building bd) {
        String nm = bd.name;
        float w = (bd.x1 - bd.x0) * CELL, d = (bd.z1 - bd.z0) * CELL;
        float cx = bd.x0 * CELL + w / 2, cz = bd.z0 * CELL + d / 2;
        if (inseln.eigen(bd)) return;
        if ("Stadion".equals(nm)) { // Lichtmasten
            for (int a = -1; a <= 1; a += 2) for (int b = -1; b <= 1; b += 2)
                box(cx + a * (w / 2 + 1.2f), 11f, cz + b * (d / 2 + 1.2f), 1.1f, 22f, 1.1f, 0.5f, 0.5f, 0.55f);
            return;
        }
        if (nm != null && (nm.equals("Fernsehturm") || nm.equals("Crane") || nm.equals("Ship") || nm.equals("Container") || nm.equals("Rock") || nm.equals("Silo"))) return;
        if (altstadt(bd) || bd.kind == D_FOREST && bd.x0 > 520) return;
        float h = bd.height;
        float[][] stufen = Stockwerke.stufen(bd);
        float ein = stufen[stufen.length - 1][0], tw = w - 2 * ein, td = d - 2 * ein;
        if (bd.kind != D_SUBURB && bd.kind != D_FOREST) {
            int n = 1 + (int) (hash(bd.x0, bd.z0, 31) * 3);
            float sx = hash(bd.x0, bd.z0, 32) < 0.5f ? -1 : 1, sz = hash(bd.x0, bd.z0, 40) < 0.5f ? -1 : 1, ab = 0.3f;
            if (tw < 14) { sx = sz = -1; ab = 0.28f; n = Math.min(n, 2); } // auf kleinen Dächern kommt der Lift auf der anderen Seite an
            for (int k = 0; k < n; k++) {
                float fx = k == 2 ? -sx : sx, fz = k == 1 ? -sz : sz;
                float hoch = k == 1 ? 1f : 1.8f; // der zweite Kasten ist niedrig genug zum Hinaufspringen
                box(cx + fx * ab * tw, h + 0.6f + hoch / 2, cz + fz * ab * td, 2.4f, hoch, 2.4f, 0.7f, 0.72f, 0.74f);
            }
            if (bd.kind == D_DOWNTOWN && h >= 33 && tw >= 14) {
                box(cx + tw * 0.38f, h + 4f, cz - td * 0.38f, 0.3f, 7f, 0.3f, 0.3f, 0.3f, 0.32f);
                box(cx + tw * 0.38f, h + 6.5f, cz - td * 0.38f, 2f, 0.2f, 0.2f, 0.3f, 0.3f, 0.32f);
            }
            if (bd.kind == D_RESIDENTIAL && hash(bd.x0, bd.z0, 50) < 0.45f) { // Wassertank
                box(cx, h + 2.4f, cz - td * 0.3f, 2.6f, 2.8f, 2.6f, 0.5f, 0.35f, 0.25f);
                box(cx, h + 4.1f, cz - td * 0.3f, 3f, 0.5f, 3f, 0.35f, 0.25f, 0.2f);
            }
            if ((bd.kind == D_RESIDENTIAL || bd.kind == D_BEACH || bd.kind == D_DOWNTOWN && h < 27) && tw >= 14 && td >= 14 && hash(bd.x0, bd.z0, 52) < .6f) dachgarten(cx - sx * ab * tw, cz - sz * ab * td, h + .6f, sx, sz, bd);
        }
        if (bd.kind == D_INDUSTRIAL && h >= 11 && hash(bd.x0, bd.z0, 51) < 0.7f) {
            float chx = cx + w * 0.3f, chz = cz - d * 0.25f;
            box(chx, h + 7f, chz, 2.6f, 14f, 2.6f, 0.62f, 0.3f, 0.25f);
            box(chx, h + 13.2f, chz, 3f, 1.2f, 3f, 0.25f, 0.25f, 0.27f);
            box(chx, h + 11f, chz, 2.8f, 0.8f, 2.8f, 0.9f, 0.9f, 0.9f);
        }
        if (bd.kind == D_SUBURB) box(cx + w * 0.25f, h + 3.6f, cz, 1.2f, 2.4f, 1.2f, 0.5f, 0.3f, 0.25f);
    }

    /** Dachterrasse in der Ecke, die immer frei ist: Holzboden, Tisch, Bank, Schirm und Kästen mit Büschen. */
    private void dachgarten(float x, float z, float y, float sx, float sz, Building b) {
        int f = PUTZ[(int) (hash(b.x0, b.z0, 53) * PUTZ.length) % PUTZ.length]; box(x, y + .05f, z, 5, .1f, 5, .62f, .44f, .28f); box(x, y + .55f, z, 1.3f, .9f, 1.3f, .5f, .33f, .2f); final float ux = x, uy = y, uz = z; Moebel.baue((q, px, py, pz, w, h, d) -> box(ux + px, uy + py, uz + pz, w, h, d, (q >> 16 & 255) / 255f, (q >> 8 & 255) / 255f, (q & 255) / 255f), Mobiliar.SCHIRM, f % 4);
        for (int s = -1; s <= 1; s += 2) box(x + s * 1.4f, y + .35f, z, .6f, .5f, 1.4f, .55f, .38f, .24f);
        box(x - sx * 2.2f, y + .4f, z, .6f, .7f, 4.4f, .5f, .47f, .43f); box(x - sx * 2.2f, y + 1.1f, z, .7f, .75f, 4.3f, .24f, .52f, .24f); box(x, y + .4f, z - sz * 2.2f, 3.4f, .7f, .6f, .5f, .47f, .43f); box(x, y + 1.05f, z - sz * 2.2f, 3.3f, .65f, .7f, .3f, .58f, .26f);
    }

    /** Dieses Haus trägt eine Werbetafel (nicht auf der Grafikstufe Niedrig). */
    public void tafel(Building bd) { if (!inseln.eigen(bd)) werbetafel(bd); }

    /** Der Baukörper, auch aus der Ferne sichtbar. */
    public void koerper(CityMap.Building bd) {
        if (inseln.eigen(bd)) { inseln.bau(bd); return; }
        wandfarbe(bd);
        float w = (bd.x1 - bd.x0) * CELL, d = (bd.z1 - bd.z0) * CELL;
        float cx = bd.x0 * CELL + w / 2, cz = bd.z0 * CELL + d / 2;
        String nm = bd.name;
        if (nm != null) {
            switch (nm) {
                case "Silo":
                    for (int k=0;k<3;k++) {
                        float f=k/3f;
                        box(cx,bd.height*.5f,cz,w*(1-f*.53f),bd.height,d*(.64f+.18f*k),.79f,.76f,.65f);
                    }
                    box(cx,bd.height+.6f,cz,w*.8f,1.2f,d*.82f,.28f,.42f,.48f);
                    box(cx,bd.height+1.65f,cz,w*.5f,.9f,d*.55f,.7f,.29f,.2f);
                    return;
                case "Stadion": stadium(bd, cx, cz, w, d); return;
                case "Fernsehturm": tvTower(cx, cz); return;
                case "Crane": crane(cx, cz); return;
                case "Ship": ship(bd, cx, cz, w, d); return;
                case "Container": containers(bd, cx, cz, w, d); return;
                case "Rock": rock(bd, cx, cz, w, d); return;
                default: break;
            }
        }
        float[][] tiers = ch.blockcity.innen.Stockwerke.stufen(bd);
        float cr = c.r, cg = c.g, cb = c.b;
        for (int k = 0; k < tiers.length; k++) {
            float inset = tiers[k][0], y0 = tiers[k][1], y1 = tiers[k][2];
            float tw = w - 2 * inset, td = d - 2 * inset;
            float shade = 1f - 0.05f * k;
            if (nm == null || bd.sign != 0) s.hauswand(cr * shade, cg * shade, cb * shade); else farbe(cr * shade, cg * shade, cb * shade, 1);
            s.huelle(cx, (y0 + y1) / 2, cz, tw, y1 - y0, td);
            farbe(cr * 0.7f, cg * 0.7f, cb * 0.7f, 1);
            s.platte(cx, y1 + 0.3f, cz, tw - 0.6f, 0.6f, td - 0.6f);
        }
        if (altstadt(bd)) {
            float rot=.47f+hash(bd.x0,bd.z0,27)*.3f;
            if (hash(bd.x0,bd.z0,28)<.55f) {
                farbe(rot,.23f+rot*.1f,.17f,1);
                giebel(cx,bd.height+.1f,cz,w+1.2f,4.6f,d+1.2f,true);
            } else for (int i=0;i<4;i++) {
                float dach=d+1-i*(d*.23f);
                box(cx,bd.height+.65f+i*1.1f,cz,w+.6f,1.1f,dach,rot,.23f,.16f);
            }
            box(cx+w*.29f,bd.height+4,cz,1.3f,4,1.3f,.44f,.31f,.24f);
        } else if (bd.kind == D_SUBURB || bd.kind == D_FOREST) { // Satteldach aus Stufen
            float h = bd.height;
            float r = 0.55f + hash(bd.x0, bd.z0, 7) * 0.2f;
            int[] q = ZIEGEL[(int) (hash(bd.x0, bd.z0, 8) * ZIEGEL.length) % ZIEGEL.length];
            farbe(r * q[0] / 100f, r * q[1] / 100f, r * q[2] / 100f, 1);
            float form = hash(bd.x0, bd.z0, 29);
            if (h < 12 && form < .5f) giebel(cx, h + .1f, cz, w + 1.6f, 3.6f, d + 1.6f, w >= d);
            else if (h < 12 && form < .72f) {
                boolean q2 = w >= d;
                for (int k = 0; k < 3; k++) { float f = 1 - k * .33f; roh(cx, h + .8f + k, cz, q2 ? w + 1.2f : (w + 1.2f) * f, 1, q2 ? (d + 1.2f) * f : d + 1.2f); }
            } else {
            roh(cx, h + 0.9f, cz, w + 1.2f, 1.2f, d + 1.2f);
            roh(cx, h + 1.9f, cz, w - 2f, 1.0f, d - 2f);
            roh(cx, h + 2.8f, cz, w - 5f, 0.9f, d - 5f);
            }
        }
    }

    /** Dachziegel als Anteile von Rot, Grün und Blau. */
    private static final int[][] ZIEGEL = {{100, 45, 35}, {100, 45, 35}, {78, 52, 40}, {58, 60, 66}, {92, 62, 42}, {55, 62, 56}, {72, 38, 36}};
    private static final int[] PUTZ = {0xefe3c6, 0xe2bd8e, 0xcf8260, 0xb9c7cc, 0xf0ece0, 0xb2c29a, 0xecca70, 0x9fbad2, 0xdc9f96, 0xe8b7a0, 0xf4dca8};

    /** Wandfarbe für die Fernsicht. */
    public static void fernfarbe(Building b, Color c) { mische(b, c); }
    /** Hat das Haus ein Satteldach? Dann steht seine Farbe in c. */
    public static boolean ferndach(Building b, Color c) {
        if (b.name != null && b.sign == 0 || !altstadt(b) && b.kind != D_SUBURB && b.kind != D_FOREST) return false;
        if (altstadt(b)) { float rot = .47f + hash(b.x0, b.z0, 27) * .3f; c.set(rot, .23f + rot * .1f, .17f, 1); return true; }
        float r = 0.55f + hash(b.x0, b.z0, 7) * 0.2f; int[] q = ZIEGEL[(int) (hash(b.x0, b.z0, 8) * ZIEGEL.length) % ZIEGEL.length]; c.set(r * q[0] / 100f, r * q[1] / 100f, r * q[2] / 100f, 1); return true;
    }
    /** Farbe der Aussenwand: Ich mische den Grundton des Hauses mit einem hellen Putz oder Stein. */
    private void wandfarbe(CityMap.Building b) { mische(b, c); }
    private static void mische(CityMap.Building b, Color c) {
        Color.rgba8888ToColor(c, b.color);
        if (b.name != null || b.kind == D_FOREST) return;
        int q = PUTZ[(int) (hash(b.x0, b.z0, 24) * PUTZ.length) % PUTZ.length];
        float k = b.kind == D_INDUSTRIAL ? .25f : b.kind == D_DOWNTOWN && b.height > 24 ? .3f + hash(b.x0, b.z0, 25) * .4f : .62f + hash(b.x0, b.z0, 25) * .3f; // Wohnhäuser bekommen freundliche Farben
        c.r += ((q >> 16 & 255) / 255f - c.r) * k; c.g += ((q >> 8 & 255) / 255f - c.g) * k; c.b += ((q & 255) / 255f - c.b) * k;
    }

    private void rock(CityMap.Building bd, float cx, float cz, float w, float d) {
        Color.rgba8888ToColor(c, bd.color);
        float h = bd.height;
        float j = hash(bd.x0, bd.z0, 21);
        farbe(c.r, c.g, c.b, 1);
        if (bd.x0>=535 && bd.z0>265 && bd.z0<510 && h>=12) {
            float u=cx,v=cz,a=w*.5f,b=d*.5f,y=0;
            for (int k=1;k<=5;k++) {
                float f=k*.2f, ny=h*f;
                float na=w*(.5f-.45f*f*f), nb=d*(.5f-.46f*f*f);
                float nx=cx+(j-.5f)*w*.54f*f, nz=cz+(hash(bd.z0,bd.x0,k)-.5f)*d*.19f*f;
                float grau=.34f+k*.052f;
                if (h>54 && k>=4) farbe(.91f,.94f,.98f,1);
                else farbe(grau*.93f,grau,grau*1.05f,1);
                s.stumpf(u,v,a,b,y,nx,nz,na,nb,ny);
                u=nx; v=nz; a=na; b=nb; y=ny;
            }
            flat(u-a,v-b,u+a,v+b,h);
            return;
        }
        roh(cx, h * 0.3f, cz, w - 0.5f - j, h * 0.6f, d - 0.5f);
        if (bd.x0>520 && h>=12) {
            for (int k=0; k<4; k++) {
                float grau=0.49f+k*.055f;
                if (h>60 && k>=2) farbe(.91f,.94f,.98f,1);
                else farbe(grau*.93f,grau,grau*1.05f,1);
                float sk=.87f-.18f*k;
                roh(cx+(j-.5f)*w*k*.09f,h*(.65f+.1f*k),cz,w*sk,h*.1f,d*sk);
            }
            return;
        }
        if (h > 4f) {
            farbe(c.r * 0.92f, c.g * 0.9f, c.b * 0.88f, 1);
            roh(cx + (j - 0.5f), h * 0.72f, cz, Math.max(1.5f, w - 2.4f), h * 0.44f, Math.max(1.5f, d - 2.0f));
        }
        if (h > 9f && Math.min(w, d) > 5f) {
            farbe(c.r * 0.85f, c.g * 0.83f, c.b * 0.8f, 1);
            roh(cx, h * 0.9f, cz, Math.max(1.5f, w - 4.8f), h * 0.2f, Math.max(1.5f, d - 4.4f));
        }
    }

    private void stadium(CityMap.Building bd, float cx, float cz, float w, float d) {
        // Rasen mit Streifen
        for (int s = 0; s < 8; s++) {
            float f = (s % 2 == 0) ? 0.3f : 0.34f;
            farbe(f, 0.62f + (s % 2) * 0.04f, 0.28f, 1);
            flat(cx - 13 + s * 3.25f, cz - 13, cx - 13 + (s + 1) * 3.25f, cz + 13, 0.2f);
        }
        farbe(1, 1, 1, 1);
        flat(cx - 13, cz - 13, cx + 13, cz - 12.7f, 0.22f);
        flat(cx - 13, cz + 12.7f, cx + 13, cz + 13, 0.22f);
        flat(cx - 0.15f, cz - 13, cx + 0.15f, cz + 13, 0.22f);
        // Tribuenen: drei Ringe
        float[][] rings = {{0, 15f}, {4, 11f}, {8, 7f}};
        for (int k = 0; k < 3; k++) {
            float in = rings[k][0], h = rings[k][1], th = 4.2f;
            float shade = 0.78f - k * 0.1f;
            farbe(shade, shade, shade + 0.03f, 1);
            box(cx, h / 2, cz - d / 2 + in + th / 2, w - 2 * in, h, th);
            box(cx, h / 2, cz + d / 2 - in - th / 2, w - 2 * in, h, th);
            box(cx - w / 2 + in + th / 2, h / 2, cz, th, h, d - 2 * (in + th));
            box(cx + w / 2 - in - th / 2, h / 2, cz, th, h, d - 2 * (in + th));
        }
    }

    private void tvTower(float cx, float cz) {
        farbe(0.86f, 0.84f, 0.8f, 1);
        roh(cx, 5, cz, 16, 10, 16);
        farbe(.72f, .22f, .19f, 1); roh(cx, 4.4f, cz, 16.3f, .7f, 16.3f); roh(cx, 9.7f, cz, 16.4f, .6f, 16.4f);
        farbe(.35f, .38f, .43f, 1); roh(cx, 1.6f, cz - 8, 3.2f, 3.2f, .2f); farbe(.72f, .75f, .8f, 1); for (int k = -1; k <= 1; k += 2) roh(cx + k * .68f, 1.5f, cz - 8.06f, 1.26f, 2.8f, .2f); // Lifttüren
        farbe(0.8f, 0.8f, 0.82f, 1);
        roh(cx, 55, cz, 4.5f, 100, 4.5f);
        roh(cx, 20, cz, 7, 20, 7);
        farbe(0.7f, 0.2f, 0.18f, 1);
        roh(cx, 102, cz, 13, 5, 13);
        roh(cx, 106.5f, cz, 9, 4, 9);
        farbe(0.85f, 0.85f, 0.88f, 1);
        roh(cx, 118, cz, 2f, 20, 2f);
        for (int k = 0; k < 4; k++) {
            farbe(k % 2 == 0 ? 0.85f : 0.9f, k % 2 == 0 ? 0.15f : 0.9f, k % 2 == 0 ? 0.12f : 0.9f, 1);
            roh(cx, 130 + k * 6.5f, cz, 1.2f - k * 0.2f, 6.5f, 1.2f - k * 0.2f);
        }
    }

    private void crane(float cx, float cz) {
        farbe(0.92f, 0.55f, 0.1f, 1);
        for (int a = -1; a <= 1; a += 2)
            for (int b = -1; b <= 1; b += 2) roh(cx + a * 3.2f, 11, cz + b * 3.2f, 1f, 22, 1f);
        roh(cx, 22.5f, cz, 8.4f, 1.6f, 8.4f);
        // Ausleger, Kabine und Haken bewegen sich, die zeichnet Hafenkran
    }

    private void ship(CityMap.Building bd, float cx, float cz, float w, float d) {
        Color.rgba8888ToColor(c, bd.color);
        farbe(c);
        roh(cx, 1.3f, cz, w - 1.5f, 3.6f, d - 1f);
        roh(cx, 1.0f, cz + d / 2 - 0.2f, w - 5f, 3f, 3f); // Bug
        farbe(0.25f, 0.25f, 0.28f, 1);
        roh(cx, 3.2f, cz, w - 2f, 0.4f, d - 2f);
        farbe(0.93f, 0.93f, 0.95f, 1);
        roh(cx, 6.5f, cz - d / 2 + 8, w - 4f, 6f, 8f);
        farbe(c.r * 0.8f, c.g * 0.8f, c.b * 0.8f, 1);
        roh(cx, 11f, cz - d / 2 + 8, 3f, 3.5f, 3f);
        for (int k = 0; k < 3; k++)
            for (int j = 0; j < 2; j++) {
                float r = hash(bd.x0 + k, bd.z0 + j, 9);
                farbe(0.3f + r * 0.6f, 0.25f + (1 - r) * 0.4f, 0.2f + r * 0.2f, 1);
                roh(cx - 3.2f + j * 6.4f, 5.2f, cz + 4 + k * 5.5f, 5.6f, 2.4f, 4.8f);
            }
    }

    /** Stapel aus denselben Containern, die auch der Hafenkran hebt. */
    private void containers(CityMap.Building bd, float cx, float cz, float w, float d) {
        int hoch = Math.max(1, Math.round(bd.height / 3f)), nx = Math.max(1, Math.round(w / 12.6f)), nz = Math.max(1, (int) (d / 3.6f)); float dx = nx > 1 ? 12.35f : 0, dz = 3.5f;
        for (int l = 0; l < hoch; l++) for (int i = 0; i < nx; i++) for (int j = 0; j < nz; j++) {
            final float ox = cx + (i - (nx - 1) / 2f) * dx, oy = l * 2.8f, oz = cz + (j - (nz - 1) / 2f) * dz;
            Moebel.container((q, x, y, z, a, b, c) -> { farbe((q >> 16 & 255) / 255f, (q >> 8 & 255) / 255f, (q & 255) / 255f, 1); roh(ox + x, oy + y, oz + z, a, b, c); }, Moebel.CONTAINER[(int) (hash(bd.x0 + j * 3 + i, bd.z0 * 3 + l, 11) * 7) % 7], 12.2f, 2.9f, 2.8f, (j == nz - 1 ? Moebel.SUED : 0) | (j == 0 ? Moebel.NORD : 0) | (i == nx - 1 ? Moebel.TUER : 0) | (i == 0 ? Moebel.ENDE : 0) | (l == hoch - 1 ? Moebel.DECKEL : 0));
        }
    }

    public static boolean altstadt(CityMap.Building b) {
        return b.x0>520 && b.z0<260 && b.kind==D_RESIDENTIAL;
    }

    /** Werbetafel, nur ab mittlerer Grafikstufe. */
    private void werbetafel(CityMap.Building bd) {
        if (altstadt(bd)) return;
        if (bd.name != null || bd.kind == D_SUBURB || bd.height < 9) return;
        if (bd.kind != D_DOWNTOWN && bd.kind != D_RESIDENTIAL && bd.kind != D_INDUSTRIAL) return;
        float hh = hash(bd.x0, bd.z0, 80);
        if (hh > 0.4f) return;
        float w = (bd.x1 - bd.x0) * CELL, d = (bd.z1 - bd.z0) * CELL;
        float cx = bd.x0 * CELL + w / 2, cz = bd.z0 * CELL + d / 2;
        float h = bd.height;
        boolean alongX = w >= d;
        float pw = Math.min(10f, (alongX ? w : d) * 0.55f);
        float[][] pal = {{0.9f, 0.2f, 0.2f}, {0.2f, 0.55f, 0.9f}, {0.98f, 0.8f, 0.15f}, {0.25f, 0.75f, 0.4f}, {0.9f, 0.4f, 0.8f}};
        float[] q = pal[(int) (hash(bd.x0, bd.z0, 81) * 5) % 5];
        float px = alongX ? cx : cx + w * 0.3f, pz = alongX ? cz + d * 0.3f : cz;
        float sx = alongX ? pw : 0.4f, sz = alongX ? 0.4f : pw;
        box(px, h + 1.2f, pz, sx - .06f, 2.4f, sz - .06f, 0.25f, 0.25f, 0.28f);
        box(px, h + 4.2f, pz, sx, 4f, sz, q[0], q[1], q[2]);
        box(px + (alongX ? 0 : 0.25f), h + 4.2f, pz + (alongX ? 0.25f : 0), alongX ? pw * 0.7f : 0.15f, 2.6f, alongX ? 0.15f : pw * 0.7f, 1f, 1f, 1f);
    }

    /**
     * Bretter, Tore und Hecken vor der Haustür schneide ich auf, damit sie den Eingang nicht verdecken.
     * Gibt false zurück, wenn der Quader die Tür gar nicht berührt.
     */
    public static boolean vorDerTuer(ch.blockcity.innen.Tuer t, Stift s, float cx, float cy, float cz, float w, float h, float d) {
        boolean x = t.tx != 0;
        float um = t.u(cx, cz), vm = t.v(cx, cz) + ch.blockcity.innen.Tuer.WAND, hu = (x ? w : d) / 2, hv = (x ? d : w) / 2;
        float a = t.breite / 2 + 0.2f, oben = t.hoehe + 0.2f, y0 = cy - h / 2, y1 = cy + h / 2;
        if (vm + hv >= 1f || vm - hv <= -2.4f || vm + hv <= -2f || um - hu >= a || um + hu <= -a || y0 >= oben) return false;
        if (um - hu < -a) stueck(t, s, x, um - hu, -a, y0, y1, cx, cz, w, d, um);
        if (um + hu > a) stueck(t, s, x, a, um + hu, y0, y1, cx, cz, w, d, um);
        if (y1 > oben) stueck(t, s, x, Math.max(um - hu, -a), Math.min(um + hu, a), oben, y1, cx, cz, w, d, um);
        return true;
    }
    private static void stueck(ch.blockcity.innen.Tuer t, Stift s, boolean x, float u0, float u1, float y0, float y1, float cx, float cz, float w, float d, float um) {
        float m = (u0 + u1) / 2 - um;
        s.roh(x ? cx + m * t.tx : cx, (y0 + y1) / 2, x ? cz : cz + m * t.tz, x ? u1 - u0 : w, y1 - y0, x ? d : u1 - u0);
    }
}
