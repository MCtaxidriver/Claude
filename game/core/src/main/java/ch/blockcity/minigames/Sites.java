package ch.blockcity.minigames;

import ch.blockcity.city.CityMap;
import ch.blockcity.GameWorld;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.BoxShapeBuilder;
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.SphereShapeBuilder;
import com.badlogic.gdx.math.MathUtils;

/** Standortsuche (freie Bloecke auf Land) und Klötzchen-Modelle fuer Basketballplatz, Bowlingbahn, Autoverwertung. */
public final class Sites {
    private Sites() {}

    private static boolean frei(CityMap m, int x, int z) {
        byte t=m.tile(x,z);
        return t==CityMap.GRASS || t==CityMap.PARK || t==CityMap.TREE
                || t==CityMap.LOT || t==CityMap.SIDEWALK || t==CityMap.PLAZA;
    }

    /** Ich prüfe die ganze Front und lasse eine zusätzliche Zelle für die Zufahrt frei. */
    public static boolean find(CityMap m, float ax, float az, int cw, int ch, int rMin,
                               int rMax, int districtOnly, float[] out) {
        return suche(m,ax,az,cw,ch,rMin,rMax,districtOnly,out,false);
    }

    public static boolean suche(CityMap m,float ax,float az,int cw,int ch,int rMin,int rMax,
                         int districtOnly,float[] out,boolean sued) {
        int acx=CityMap.cellOf(ax), acz=CityMap.cellOf(az);
        for (int r=rMin; r<=rMax; r++) for (int dz=-r; dz<=r; dz++) {
            sucheX: for (int dx=-r; dx<=r; dx+=Math.abs(dz)==r ? 1 : 2*r) {
                int x=acx+dx, z=acz+dz, strasse=sued ? z+ch+1 : z-2;
                if (m.tile(x+cw/2,strasse)!=CityMap.ROAD) continue;
                if (districtOnly>=0 && m.districtAt(CityMap.cellCenter(x),CityMap.cellCenter(z))!=districtOnly) continue;
                for (int i=x; i<x+cw; i++) {
                    if (m.tile(i,strasse)!=CityMap.ROAD) continue sucheX;
                    for (int j=z-(sued?0:1); j<z+ch+(sued?1:0); j++)
                        if (!frei(m,i,j)) continue sucheX;
                }
                for (CityMap.PointOfInterest p:m.pois) {
                    int i=CityMap.cellOf(p.pos.x), j=CityMap.cellOf(p.pos.z);
                    if (i>=x-1 && i<=x+cw && j>=z-2 && j<=z+ch+1) continue sucheX;
                }
                out[0]=(x+cw*.5f)*CityMap.CELL;
                out[1]=(z+ch*.5f)*CityMap.CELL;
                return true;
            }
        }
        return false;
    }

    /** Ich reserviere erst, wenn der Abstand zu den anderen Standorten stimmt. */
    public static void belegen(CityMap m,float[] o,int breite,int tiefe,boolean sued) {
        int x=Math.round(o[0]/CityMap.CELL-breite*.5f), z=Math.round(o[1]/CityMap.CELL-tiefe*.5f);
        for (int i=x; i<x+breite; i++) {
            for (int j=z; j<z+tiefe; j++) m.tiles[CityMap.idx(i,j)]=CityMap.HOF;
            m.tiles[CityMap.idx(i,sued ? z+tiefe : z-1)]=CityMap.EINFAHRT;
        }
        if (System.getenv("BLOCKCITY_SCENARIO")!=null)
            System.out.println("[HOF] "+o[0]/8+","+o[1]/8+" "+breite+"x"+tiefe);
    }

    private static final long ATTR = Usage.Position | Usage.Normal;
    private static ModelBuilder mb = new ModelBuilder();
    static Model court, hoop, ball, lane, pin, chop, hall, lab, casino;
    /** Casino: 20 x 18 m, Ursprung = Mitte, Eingang bei -Z. */
    static final float CAS_W = 20f, CAS_D = 18f, CAS_H = 6f;
    /** Zombie-Labor: 14 x 14 m, Ursprung = Mitte, Tür bei -Z, Steuerpult bei LAB_CONSOLE_Z. */
    static final float LAB_S = 14f, LAB_H = 4.6f, LAB_CONSOLE_Z = 3.6f;
    /** Bowlinghalle: Spiel-Bahn liegt bei x = HALL_LANE_X, Foullinie bei z = HALL_FOUL (lokal, Ursprung = Mitte Vorderwand). */
    static final float HALL_LANE_X = -1.8f, HALL_FOUL = 5.5f, HALL_W = 15.2f, HALL_D = 22f, HALL_H = 5f;

    private static Material mat(float r, float g, float b) { return new Material(ColorAttribute.createDiffuse(new Color(r, g, b, 1f))); }
    private static Material matE(float r, float g, float b, float e) {
        return new Material(ColorAttribute.createDiffuse(new Color(r, g, b, 1f)), ColorAttribute.createEmissive(new Color(r * e, g * e, b * e, 1f)));
    }

    private static void box(MeshPartBuilder b, float x, float y, float z, float w, float h, float d) { BoxShapeBuilder.build(b, x, y, z, w, h, d); }

    static void build() {
        if (court != null) return;
        // ---- Basketballplatz: Ursprung = Platzmitte, Korb bei +Z ----
        mb.begin();
        MeshPartBuilder b = mb.part("floor", GL20.GL_TRIANGLES, ATTR, mat(0.78f, 0.42f, 0.2f));
        box(b, 0, 0.05f, 0, 14.6f, 0.1f, 21f);
        b = mb.part("key", GL20.GL_TRIANGLES, ATTR, mat(0.2f, 0.3f, 0.62f));
        box(b, 0, 0.11f, 6.4f, 4.4f, 0.04f, 5.8f);
        b = mb.part("lines", GL20.GL_TRIANGLES, ATTR, mat(0.96f, 0.96f, 0.96f));
        float lw = 0.12f, hy = 0.14f;
        box(b, -7f, hy, 0, lw, 0.03f, 20.6f); box(b, 7f, hy, 0, lw, 0.03f, 20.6f);
        box(b, 0, hy, -10.2f, 14f, 0.03f, lw); box(b, 0, hy, 10.2f, 14f, 0.03f, lw);
        box(b, -2.2f, hy, 6.4f, lw, 0.03f, 5.8f); box(b, 2.2f, hy, 6.4f, lw, 0.03f, 5.8f);
        box(b, 0, hy, 3.5f, 4.4f, 0.03f, lw);
        // Dreierlinie: Bogen um den Korb (Radius 6.75)
        for (int i = 0; i <= 24; i++) {
            float a = MathUtils.PI * (i / 24f);
            float x = MathUtils.cos(a) * 6.75f, z = 8.2f - MathUtils.sin(a) * 6.75f;
            box(b, x, hy, z, 0.3f, 0.03f, 0.3f);
        }
        court = mb.end();
        // Korb (Ursprung = Platzmitte; Ring bei (0, 3.05, 8.2))
        mb.begin();
        b = mb.part("pole", GL20.GL_TRIANGLES, ATTR, mat(0.25f, 0.27f, 0.3f));
        box(b, 1.5f, 1.75f, 8.9f, 0.22f, 3.5f, 0.22f);
        box(b, 0.75f, 3.1f, 8.9f, 1.6f, 0.16f, 0.16f);
        b = mb.part("board", GL20.GL_TRIANGLES, ATTR, mat(0.93f, 0.95f, 0.98f));
        box(b, 0, 3.5f, 8.7f, 1.9f, 1.1f, 0.08f);
        b = mb.part("boardm", GL20.GL_TRIANGLES, ATTR, mat(0.9f, 0.2f, 0.15f));
        box(b, 0, 3.3f, 8.65f, 0.7f, 0.45f, 0.04f);
        b = mb.part("ring", GL20.GL_TRIANGLES, ATTR, mat(0.95f, 0.45f, 0.1f));
        for (int i = 0; i < 16; i++) {
            float a = i * MathUtils.PI2 / 16f;
            box(b, MathUtils.cos(a) * 0.45f, 3.05f, 8.2f + MathUtils.sin(a) * 0.45f, 0.1f, 0.08f, 0.1f);
        }
        b = mb.part("net", GL20.GL_TRIANGLES, ATTR, mat(0.97f, 0.97f, 0.97f));
        for (int i = 0; i < 8; i++) {
            float a = i * MathUtils.PI2 / 8f;
            box(b, MathUtils.cos(a) * 0.36f, 2.82f, 8.2f + MathUtils.sin(a) * 0.36f, 0.035f, 0.46f, 0.035f);
        }
        box(b, 0, 2.62f, 8.2f, 0.5f, 0.03f, 0.03f); box(b, 0, 2.62f, 8.2f, 0.03f, 0.03f, 0.5f);
        hoop = mb.end();
        // Ball
        mb.begin();
        b = mb.part("ball", GL20.GL_TRIANGLES, ATTR, mat(0.95f, 0.5f, 0.12f));
        SphereShapeBuilder.build(b, 0.4f, 0.4f, 0.4f, 10, 8);
        ball = mb.end();
        // ---- Bowlingbahn: Ursprung = Mitte der Foullinie, Bahn bei +Z (18 m) ----
        mb.begin();
        b = mb.part("approach", GL20.GL_TRIANGLES, ATTR, mat(0.55f, 0.38f, 0.22f));
        box(b, 0, 0.05f, -1.6f, 5f, 0.1f, 4.4f);
        b = mb.part("lane", GL20.GL_TRIANGLES, ATTR, mat(0.86f, 0.68f, 0.42f));
        box(b, 0, 0.06f, 6.8f, 1.7f, 0.12f, 14.8f);
        b = mb.part("dots", GL20.GL_TRIANGLES, ATTR, mat(0.35f, 0.22f, 0.12f));
        for (int i = 0; i < 7; i++) box(b, (i - 3) * 0.2f, 0.13f, 4.5f, 0.07f, 0.02f, 0.07f);
        box(b, 0, 0.13f, 0.2f, 1.7f, 0.02f, 0.06f);
        b = mb.part("gutter", GL20.GL_TRIANGLES, ATTR, mat(0.12f, 0.12f, 0.14f));
        box(b, -1.1f, 0.02f, 6.8f, 0.5f, 0.04f, 14.8f); box(b, 1.1f, 0.02f, 6.8f, 0.5f, 0.04f, 14.8f);
        b = mb.part("side", GL20.GL_TRIANGLES, ATTR, mat(0.5f, 0.12f, 0.15f));
        box(b, -1.65f, 0.25f, 6.8f, 0.5f, 0.5f, 14.8f); box(b, 1.65f, 0.25f, 6.8f, 0.5f, 0.5f, 14.8f);
        b = mb.part("pit", GL20.GL_TRIANGLES, ATTR, mat(0.05f, 0.05f, 0.07f));
        box(b, 0, 0.0f, 14.7f, 3.2f, 0.06f, 1.2f);
        b = mb.part("back", GL20.GL_TRIANGLES, ATTR, mat(0.16f, 0.17f, 0.3f));
        box(b, 0, 1.2f, 15.4f, 3.8f, 2.4f, 0.3f);
        b = mb.part("banner", GL20.GL_TRIANGLES, ATTR, matE(0.95f, 0.75f, 0.1f, 0.5f));
        box(b, 0, 2.1f, 15.2f, 3.2f, 0.4f, 0.1f);
        b = mb.part("rack", GL20.GL_TRIANGLES, ATTR, mat(0.3f, 0.3f, 0.34f));
        box(b, 1.2f, 0.4f, -0.2f, 0.5f, 0.8f, 0.5f); box(b, 1.9f, 0.4f, -0.2f, 0.5f, 0.8f, 0.5f);
        lane = mb.end();
        // Kegel (Ursprung = Standfläche)
        mb.begin();
        b = mb.part("pw", GL20.GL_TRIANGLES, ATTR, mat(0.97f, 0.97f, 0.95f));
        box(b, 0, 0.08f, 0, 0.2f, 0.16f, 0.2f); box(b, 0, 0.26f, 0, 0.26f, 0.22f, 0.26f); box(b, 0, 0.5f, 0, 0.16f, 0.26f, 0.16f);
        box(b, 0, 0.7f, 0, 0.2f, 0.14f, 0.2f);
        b = mb.part("pr", GL20.GL_TRIANGLES, ATTR, mat(0.85f, 0.1f, 0.1f));
        box(b, 0, 0.4f, 0, 0.175f, 0.05f, 0.175f); box(b, 0, 0.35f, 0, 0.17f, 0.04f, 0.17f);
        pin = mb.end();
        // ---- Autoverwertung: Ursprung = Mitte der Zone ----
        mb.begin();
        b = mb.part("yard", GL20.GL_TRIANGLES, ATTR, mat(0.28f, 0.27f, 0.25f));
        box(b, 0, 0.03f, 0, 15f, 0.06f, 15f);
        b = mb.part("hall", GL20.GL_TRIANGLES, ATTR, mat(0.45f, 0.48f, 0.52f));
        box(b, 0, 2.2f, -9.5f, 15f, 4.4f, 3f);
        b = mb.part("roof", GL20.GL_TRIANGLES, ATTR, mat(0.7f, 0.15f, 0.12f));
        box(b, 0, 4.55f, -9.5f, 15.6f, 0.3f, 3.6f);
        b = mb.part("stripe", GL20.GL_TRIANGLES, ATTR, matE(0.95f, 0.8f, 0.1f, 0.45f));
        for (int i = -3; i <= 3; i++) box(b, i * 2.1f, 0.1f, 7.4f, 1.0f, 0.04f, 0.5f);
        box(b, -7.4f, 1.5f, 6f, 0.3f, 3f, 0.3f); box(b, 7.4f, 1.5f, 6f, 0.3f, 3f, 0.3f); box(b, 0, 3.1f, 6f, 15f, 0.4f, 0.3f);
        b = mb.part("wreck", GL20.GL_TRIANGLES, ATTR, mat(0.38f, 0.3f, 0.26f));
        box(b, -5.5f, 0.5f, -5f, 3.4f, 0.9f, 1.6f); box(b, -5.2f, 1.3f, -5f, 1.8f, 0.7f, 1.4f);
        box(b, 5.5f, 0.5f, -5f, 3.2f, 0.9f, 1.6f); box(b, 5.8f, 1.35f, -5.1f, 3f, 0.8f, 1.5f);
        b = mb.part("crane", GL20.GL_TRIANGLES, ATTR, mat(0.9f, 0.7f, 0.1f));
        box(b, 0, 3f, -6f, 0.4f, 6f, 0.4f); box(b, 1.8f, 5.8f, -6f, 4f, 0.35f, 0.35f); box(b, 3.6f, 4.6f, -6f, 0.15f, 2.2f, 0.15f);
        chop = mb.end();
        // ---- Bowlinghalle: 4 Bahnen in einem Gebäude, Ursprung = Mitte der Vorderwand, Halle in +Z ----
        mb.begin();
        float F = HALL_FOUL, hw = HALL_W / 2f, D = HALL_D, WH = HALL_H;
        b = mb.part("hfloor", GL20.GL_TRIANGLES, ATTR, mat(0.2f, 0.12f, 0.3f));
        box(b, 0, 0.03f, D / 2f, HALL_W, 0.06f, D);
        b = mb.part("happroach", GL20.GL_TRIANGLES, ATTR, mat(0.55f, 0.38f, 0.22f));
        box(b, 0, 0.05f, F - 1.6f, 14.4f, 0.1f, 3.2f);
        for (int li = 0; li < 4; li++) {
            float dx = -5.4f + li * 3.6f;
            b = mb.part("hlane" + li, GL20.GL_TRIANGLES, ATTR, mat(0.86f, 0.68f, 0.42f));
            box(b, dx, 0.06f, F + 6.8f, 1.7f, 0.12f, 14.8f);
            b = mb.part("hdots" + li, GL20.GL_TRIANGLES, ATTR, mat(0.35f, 0.22f, 0.12f));
            for (int i = 0; i < 7; i++) box(b, dx + (i - 3) * 0.2f, 0.13f, F + 4.5f, 0.07f, 0.02f, 0.07f);
            box(b, dx, 0.13f, F + 0.2f, 1.7f, 0.02f, 0.06f);
            b = mb.part("hgut" + li, GL20.GL_TRIANGLES, ATTR, mat(0.12f, 0.12f, 0.14f));
            box(b, dx - 1.1f, 0.02f, F + 6.8f, 0.5f, 0.04f, 14.8f); box(b, dx + 1.1f, 0.02f, F + 6.8f, 0.5f, 0.04f, 14.8f);
            b = mb.part("hpit" + li, GL20.GL_TRIANGLES, ATTR, mat(0.05f, 0.05f, 0.07f));
            box(b, dx, 0.0f, F + 14.7f, 3.2f, 0.06f, 1.2f);
            // Anzeigetafel über der Bahn
            b = mb.part("hscr" + li, GL20.GL_TRIANGLES, ATTR, matE(0.15f, 0.5f, 0.95f, 0.8f));
            box(b, dx, 3.6f, F + 1.2f, 1.6f, 0.8f, 0.1f);
            if (dx == HALL_LANE_X) continue;
            // Kegel auf den Nachbarbahnen (Deko)
            b = mb.part("hpins" + li, GL20.GL_TRIANGLES, ATTR, mat(0.97f, 0.97f, 0.95f));
            for (int r = 0; r < 4; r++) for (int c = 0; c <= r; c++) box(b, dx + (c - r / 2f) * 0.43f, 0.45f, F + 13.3f + r * 0.38f, 0.22f, 0.8f, 0.22f);
            // Sitzbank hinter der Bahn
            b = mb.part("hbench" + li, GL20.GL_TRIANGLES, ATTR, mat(0.75f, 0.15f, 0.2f));
            box(b, dx, 0.3f, 1.6f, 2.4f, 0.5f, 0.7f); box(b, dx, 0.75f, 1.2f, 2.4f, 0.8f, 0.2f);
        }
        b = mb.part("hdiv", GL20.GL_TRIANGLES, ATTR, mat(0.5f, 0.12f, 0.15f));
        for (int i = 0; i < 5; i++) box(b, -7.2f + i * 3.6f, 0.25f, F + 6.8f, 0.3f, 0.5f, 14.8f);
        // Wände (Tür vorne bei der Spielbahn)
        b = mb.part("hwall", GL20.GL_TRIANGLES, ATTR, mat(0.22f, 0.2f, 0.36f));
        float dl = HALL_LANE_X - 1.4f, dr = HALL_LANE_X + 1.4f;
        box(b, (-hw + dl) / 2f, WH / 2f, 0.2f, dl + hw, WH, 0.4f);
        box(b, (dr + hw) / 2f, WH / 2f, 0.2f, hw - dr, WH, 0.4f);
        box(b, HALL_LANE_X, WH - 0.9f, 0.2f, 2.8f, 1.8f, 0.4f);
        box(b, -hw + 0.2f, WH / 2f, D / 2f, 0.4f, WH, D); box(b, hw - 0.2f, WH / 2f, D / 2f, 0.4f, WH, D);
        box(b, 0, WH / 2f, D - 0.2f, HALL_W, WH, 0.4f);
        b = mb.part("hroof", GL20.GL_TRIANGLES, ATTR, mat(0.14f, 0.13f, 0.2f));
        box(b, 0, WH + 0.15f, D - 6f, HALL_W + 0.4f, 0.3f, 12.4f);
        b = mb.part("hneon", GL20.GL_TRIANGLES, ATTR, matE(1f, 0.3f, 0.7f, 0.9f));
        box(b, 0, WH + 0.9f, 0.1f, 9f, 1.2f, 0.25f);
        box(b, -hw + 0.2f, WH + 0.05f, D / 2f, 0.5f, 0.15f, D); box(b, hw - 0.2f, WH + 0.05f, D / 2f, 0.5f, 0.15f, D);
        b = mb.part("hneon2", GL20.GL_TRIANGLES, ATTR, matE(0.2f, 0.95f, 1f, 0.9f));
        box(b, 0, WH + 0.9f, -0.05f, 7.5f, 0.5f, 0.1f);
        // grosser Kegel als Logo auf dem Dach
        b = mb.part("hlogo", GL20.GL_TRIANGLES, ATTR, mat(0.97f, 0.97f, 0.95f));
        box(b, 5f, WH + 1.2f, 1f, 0.9f, 1.4f, 0.9f); box(b, 5f, WH + 2.5f, 1f, 0.6f, 1.2f, 0.6f); box(b, 5f, WH + 3.4f, 1f, 0.8f, 0.6f, 0.8f);
        b = mb.part("hlogor", GL20.GL_TRIANGLES, ATTR, matE(0.9f, 0.1f, 0.1f, 0.5f));
        box(b, 5f, WH + 2.1f, 1f, 0.95f, 0.25f, 0.95f);
        hall = mb.end();
        // ---- Zombie-Labor ----
        mb.begin();
        float ls = LAB_S / 2f, LH = LAB_H;
        b = mb.part("lfloor", GL20.GL_TRIANGLES, ATTR, mat(0.82f, 0.85f, 0.86f));
        box(b, 0, 0.03f, 0, LAB_S, 0.06f, LAB_S);
        b = mb.part("lwall", GL20.GL_TRIANGLES, ATTR, mat(0.9f, 0.92f, 0.93f));
        box(b, -ls + 0.2f, LH / 2f, 0, 0.4f, LH, LAB_S); box(b, ls - 0.2f, LH / 2f, 0, 0.4f, LH, LAB_S);
        box(b, 0, LH / 2f, ls - 0.2f, LAB_S, LH, 0.4f);
        box(b, (-ls - 1.5f) / 2f, LH / 2f, -ls + 0.2f, ls - 1.5f, LH, 0.4f); box(b, (ls + 1.5f) / 2f, LH / 2f, -ls + 0.2f, ls - 1.5f, LH, 0.4f);
        box(b, 0, LH - 0.6f, -ls + 0.2f, 3f, 1.2f, 0.4f);
        b = mb.part("lroof", GL20.GL_TRIANGLES, ATTR, mat(0.35f, 0.38f, 0.4f));
        box(b, 0, LH + 0.15f, ls / 2f, LAB_S + 0.4f, 0.3f, ls + 0.4f);
        // Warnstreifen und Schild
        b = mb.part("lwarn", GL20.GL_TRIANGLES, ATTR, matE(0.95f, 0.8f, 0.1f, 0.4f));
        for (int i = -3; i <= 3; i++) box(b, i * 2f, LH + 0.45f, -ls, 1f, 0.3f, 0.12f);
        box(b, 0, 0.08f, -ls - 0.8f, 3f, 0.04f, 1.2f);
        box(b, 4f, LH - 1.2f, -ls - 0.05f, 1.2f, 1.2f, 0.1f);
        b = mb.part("lwarnb", GL20.GL_TRIANGLES, ATTR, mat(0.08f, 0.08f, 0.08f));
        box(b, 4f, LH - 1.2f, -ls - 0.12f, 0.35f, 0.35f, 0.05f);
        for (int i = 0; i < 3; i++) { float a = i * MathUtils.PI2 / 3f + MathUtils.PI / 2f; box(b, 4f + MathUtils.cos(a) * 0.38f, LH - 1.2f + MathUtils.sin(a) * 0.38f, -ls - 0.12f, 0.25f, 0.25f, 0.05f); }
        // Grüne Tanks mit Proben
        b = mb.part("ltankg", GL20.GL_TRIANGLES, ATTR, matE(0.25f, 0.95f, 0.3f, 0.8f));
        for (int i = 0; i < 4; i++) { float x = -4.8f + i * 3.2f; box(b, x, 1.3f, ls - 1.3f, 1.2f, 2.2f, 1.2f); }
        box(b, -ls + 1.3f, 1.3f, -1f, 1.2f, 2.2f, 1.2f); box(b, ls - 1.3f, 1.3f, -1f, 1.2f, 2.2f, 1.2f);
        b = mb.part("ltankm", GL20.GL_TRIANGLES, ATTR, mat(0.4f, 0.42f, 0.45f));
        for (int i = 0; i < 4; i++) { float x = -4.8f + i * 3.2f; box(b, x, 0.12f, ls - 1.3f, 1.5f, 0.24f, 1.5f); box(b, x, 2.5f, ls - 1.3f, 1.5f, 0.24f, 1.5f); }
        box(b, -ls + 1.3f, 0.12f, -1f, 1.5f, 0.24f, 1.5f); box(b, -ls + 1.3f, 2.5f, -1f, 1.5f, 0.24f, 1.5f);
        box(b, ls - 1.3f, 0.12f, -1f, 1.5f, 0.24f, 1.5f); box(b, ls - 1.3f, 2.5f, -1f, 1.5f, 0.24f, 1.5f);
        // Steuerpult mit rotem Knopf
        b = mb.part("lcons", GL20.GL_TRIANGLES, ATTR, mat(0.22f, 0.24f, 0.28f));
        box(b, 0, 0.55f, LAB_CONSOLE_Z, 2.4f, 1.1f, 0.9f);
        b = mb.part("lscreen", GL20.GL_TRIANGLES, ATTR, matE(0.3f, 1f, 0.4f, 0.9f));
        box(b, 0, 1.45f, LAB_CONSOLE_Z + 0.35f, 1.8f, 0.7f, 0.08f);
        b = mb.part("lbtn", GL20.GL_TRIANGLES, ATTR, matE(1f, 0.1f, 0.1f, 0.9f));
        box(b, 0, 1.15f, LAB_CONSOLE_Z - 0.1f, 0.35f, 0.15f, 0.35f);
        // grünes Licht über der Tür
        b = mb.part("llamp", GL20.GL_TRIANGLES, ATTR, matE(0.3f, 1f, 0.35f, 1f));
        box(b, 0, LH + 0.1f, -ls - 0.15f, 2.4f, 0.2f, 0.2f);
        lab = mb.end();
        // ---- Casino ----
        mb.begin();
        float cw = CAS_W / 2f, cd = CAS_D / 2f, CH = CAS_H;
        b = mb.part("cfloor", GL20.GL_TRIANGLES, ATTR, mat(0.45f, 0.08f, 0.12f));
        box(b, 0, 0.03f, 0, CAS_W, 0.06f, CAS_D);
        b = mb.part("ccarpet", GL20.GL_TRIANGLES, ATTR, mat(0.85f, 0.65f, 0.15f));
        box(b, 0, 0.07f, -cd - 1.5f, 3.2f, 0.06f, 3f); box(b, 0, 0.07f, -2f, 2.4f, 0.04f, 13f);
        b = mb.part("cwall", GL20.GL_TRIANGLES, ATTR, mat(0.16f, 0.06f, 0.1f));
        box(b, -cw + 0.2f, CH / 2f, 0, 0.4f, CH, CAS_D); box(b, cw - 0.2f, CH / 2f, 0, 0.4f, CH, CAS_D);
        box(b, 0, CH / 2f, cd - 0.2f, CAS_W, CH, 0.4f);
        box(b, (-cw - 1.6f) / 2f, CH / 2f, -cd + 0.2f, cw - 1.6f, CH, 0.4f); box(b, (cw + 1.6f) / 2f, CH / 2f, -cd + 0.2f, cw - 1.6f, CH, 0.4f);
        box(b, 0, CH - 1f, -cd + 0.2f, 3.2f, 2f, 0.4f);
        b = mb.part("croof", GL20.GL_TRIANGLES, ATTR, mat(0.12f, 0.05f, 0.08f));
        box(b, 0, CH + 0.15f, cd / 2f + 0.5f, CAS_W + 0.4f, 0.3f, cd + 1.4f);
        // Goldene Säulen und Vordach am Eingang
        b = mb.part("cgold", GL20.GL_TRIANGLES, ATTR, matE(0.95f, 0.75f, 0.2f, 0.35f));
        box(b, -2.2f, CH / 2f, -cd - 2.6f, 0.5f, CH, 0.5f); box(b, 2.2f, CH / 2f, -cd - 2.6f, 0.5f, CH, 0.5f);
        box(b, 0, CH + 0.1f, -cd - 1.4f, 5.4f, 0.3f, 3f);
        box(b, -cw + 0.2f, CH + 0.05f, 0, 0.5f, 0.2f, CAS_D); box(b, cw - 0.2f, CH + 0.05f, 0, 0.5f, 0.2f, CAS_D);
        box(b, 0, CH + 0.05f, -cd + 0.2f, CAS_W, 0.2f, 0.5f);
        // grosses Leuchtschild
        b = mb.part("csign", GL20.GL_TRIANGLES, ATTR, matE(1f, 0.2f, 0.25f, 1f));
        box(b, 0, CH + 1.4f, -cd + 0.2f, 11f, 1.8f, 0.3f);
        b = mb.part("csign2", GL20.GL_TRIANGLES, ATTR, matE(1f, 0.9f, 0.3f, 1f));
        for (int i = 0; i < 7; i++) box(b, -4.5f + i * 1.5f, CH + 1.4f, -cd + 0.02f, 0.8f, 0.9f, 0.1f);
        box(b, 0, CH + 2.45f, -cd + 0.2f, 11.4f, 0.15f, 0.35f); box(b, 0, CH + 0.35f, -cd + 0.2f, 11.4f, 0.15f, 0.35f);
        // Roulette-Tische
        for (int i = 0; i < 2; i++) {
            float x = i == 0 ? -5.5f : 5.5f, z = -2.5f;
            b = mb.part("crt" + i, GL20.GL_TRIANGLES, ATTR, mat(0.1f, 0.45f, 0.2f));
            box(b, x, 0.9f, z, 3.4f, 0.12f, 1.8f);
            b = mb.part("crtl" + i, GL20.GL_TRIANGLES, ATTR, mat(0.35f, 0.2f, 0.1f));
            box(b, x, 0.45f, z, 3f, 0.9f, 1.4f);
            b = mb.part("crw" + i, GL20.GL_TRIANGLES, ATTR, mat(0.15f, 0.08f, 0.05f));
            box(b, x - 1.1f, 1.02f, z, 0.9f, 0.12f, 0.9f);
            b = mb.part("crwr" + i, GL20.GL_TRIANGLES, ATTR, mat(0.8f, 0.1f, 0.1f));
            for (int k = 0; k < 8; k++) { float a = k * MathUtils.PI2 / 8f; box(b, x - 1.1f + MathUtils.cos(a) * 0.32f, 1.09f, z + MathUtils.sin(a) * 0.32f, 0.12f, 0.03f, 0.12f); }
        }
        // Blackjack-Tische (halbrund angedeutet)
        for (int i = 0; i < 2; i++) {
            float x = i == 0 ? -5.5f : 5.5f, z = 3f;
            b = mb.part("cbj" + i, GL20.GL_TRIANGLES, ATTR, mat(0.08f, 0.35f, 0.5f));
            box(b, x, 0.9f, z, 2.8f, 0.12f, 1.6f);
            b = mb.part("cbjl" + i, GL20.GL_TRIANGLES, ATTR, mat(0.35f, 0.2f, 0.1f));
            box(b, x, 0.45f, z, 2.4f, 0.9f, 1.2f);
            b = mb.part("cbjc" + i, GL20.GL_TRIANGLES, ATTR, mat(0.97f, 0.97f, 0.95f));
            for (int k = 0; k < 4; k++) box(b, x - 0.9f + k * 0.6f, 0.98f, z - 0.4f, 0.2f, 0.02f, 0.28f);
            b = mb.part("cst" + i, GL20.GL_TRIANGLES, ATTR, mat(0.6f, 0.1f, 0.15f));
            for (int k = 0; k < 3; k++) box(b, x - 0.9f + k * 0.9f, 0.4f, z - 1.3f, 0.5f, 0.8f, 0.5f);
        }
        // Spielautomaten an der Rückwand
        b = mb.part("cslot", GL20.GL_TRIANGLES, ATTR, mat(0.55f, 0.55f, 0.6f));
        for (int i = 0; i < 9; i++) box(b, -8f + i * 2f, 1f, cd - 1f, 1.1f, 2f, 0.9f);
        b = mb.part("cslots", GL20.GL_TRIANGLES, ATTR, matE(0.3f, 0.8f, 1f, 0.9f));
        for (int i = 0; i < 9; i++) box(b, -8f + i * 2f, 1.4f, cd - 1.47f, 0.8f, 0.6f, 0.05f);
        b = mb.part("cslott", GL20.GL_TRIANGLES, ATTR, matE(1f, 0.4f, 0.1f, 0.9f));
        for (int i = 0; i < 9; i++) box(b, -8f + i * 2f, 2.15f, cd - 1f, 1.1f, 0.3f, 0.9f);
        // Kasse (Chips)
        b = mb.part("ccash", GL20.GL_TRIANGLES, ATTR, mat(0.85f, 0.65f, 0.15f));
        box(b, 0, 0.6f, 6f, 4f, 1.2f, 0.8f);
        casino = mb.end();
    }

    static void casinoColliders(CityMap m, float ox, float oy, float oz) {
        float cw = CAS_W / 2f, cd = CAS_D / 2f, top = oy + CAS_H;
        m.addBox(ox - cw, oz - cd, ox - cw + 0.4f, oz + cd, top);
        m.addBox(ox + cw - 0.4f, oz - cd, ox + cw, oz + cd, top);
        m.addBox(ox - cw, oz + cd - 0.4f, ox + cw, oz + cd, top);
        m.addBox(ox - cw, oz - cd, ox - 1.6f, oz - cd + 0.4f, top);
        m.addBox(ox + 1.6f, oz - cd, ox + cw, oz - cd + 0.4f, top);
        for (int sx = -1; sx <= 1; sx += 2) {
            m.addBox(ox + sx * 5.5f - 1.7f, oz - 3.4f, ox + sx * 5.5f + 1.7f, oz - 1.6f, oy + 1f);
            m.addBox(ox + sx * 5.5f - 1.4f, oz + 2.2f, ox + sx * 5.5f + 1.4f, oz + 3.8f, oy + 1f);
        }
        m.addBox(ox - 9f, oz + cd - 1.5f, ox + 9f, oz + cd - 0.4f, oy + 2.3f);
        m.addBox(ox - 2f, oz + 5.6f, ox + 2f, oz + 6.4f, oy + 1.2f);
    }

    static void labColliders(CityMap m, float ox, float oy, float oz) {
        float ls = LAB_S / 2f, top = oy + LAB_H;
        m.addBox(ox - ls, oz - ls, ox - ls + 0.4f, oz + ls, top);
        m.addBox(ox + ls - 0.4f, oz - ls, ox + ls, oz + ls, top);
        m.addBox(ox - ls, oz + ls - 0.4f, ox + ls, oz + ls, top);
        m.addBox(ox - ls, oz - ls, ox - 1.5f, oz - ls + 0.4f, top);
        m.addBox(ox + 1.5f, oz - ls, ox + ls, oz - ls + 0.4f, top);
        m.addBox(ox - 1.2f, oz + LAB_CONSOLE_Z - 0.45f, ox + 1.2f, oz + LAB_CONSOLE_Z + 0.45f, oy + 1.1f);
    }

    /** Kollisionsboxen der Bowlinghalle (Ursprung = Mitte der Vorderwand). */
    static void hallColliders(CityMap m, float ox, float oy, float oz) {
        float hw = HALL_W / 2f, D = HALL_D, top = oy + HALL_H;
        float dl = HALL_LANE_X - 1.4f, dr = HALL_LANE_X + 1.4f;
        m.addBox(ox - hw, oz, ox + dl, oz + 0.4f, top);
        m.addBox(ox + dr, oz, ox + hw, oz + 0.4f, top);
        m.addBox(ox - hw, oz, ox - hw + 0.4f, oz + D, top);
        m.addBox(ox + hw - 0.4f, oz, ox + hw, oz + D, top);
        m.addBox(ox - hw, oz + D - 0.4f, ox + hw, oz + D, top);
    }

    static void dispose() {
        Model[] all = {court, hoop, ball, lane, pin, chop, hall, lab, casino};
        for (Model m : all) if (m != null) m.dispose();
        court = hoop = ball = lane = pin = chop = hall = lab = casino = null;
    }

    /** Ursprungshoehe der Modelle: leicht ueber dem Trottoir (0.12), damit nichts im Boden versinkt. */
    public static float ground(GameWorld w, float x, float z) { return w.groundHeight(x, z, 0f) + 0.06f; }
}
