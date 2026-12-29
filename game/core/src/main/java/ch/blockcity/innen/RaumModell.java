package ch.blockcity.innen;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.BoxShapeBuilder;
import com.badlogic.gdx.utils.Disposable;

/** Baut aus den Quadern eines Raums drei Modelle: Raum, bewegliche Teile und Türflügel. */
final class RaumModell implements Disposable {
    private static final long ATTR = Usage.Position | Usage.Normal | Usage.ColorPacked;
    private final Raum r;
    private final Model fest, beweglich, fluegel;
    final ModelInstance raum, teile, links, rechts;
    private final boolean doppelt;
    /** Zeichenpakete: Mehr Quader passen nicht sicher in ein Netz mit 16-Bit-Nummern. */
    private static final int PAKET = 1200;
    private final Color c = new Color();

    RaumModell(Raum r) {
        this.r = r;
        Tuer t = r.t;
        fest = bau(false);
        beweglich = bau(true);
        raum = new ModelInstance(fest); raum.transform.setToTranslation(t.x, t.basis, t.z);
        teile = beweglich == null ? null : new ModelInstance(beweglich);
        if (teile != null) teile.transform.setToTranslation(t.x, t.basis, t.z);
        doppelt = t.breite > 1.7f;
        fluegel = blatt(t, doppelt ? t.breite / 2 : t.breite);
        links = new ModelInstance(fluegel); rechts = doppelt ? new ModelInstance(fluegel) : null;
    }

    /** Türflügel der Breite b mit Angel im Ursprung. */
    static Model blatt(Tuer t, float b) {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        MeshPartBuilder p = mb.part("tuer", GL20.GL_TRIANGLES, ATTR, new Material(ColorAttribute.createDiffuse(Color.WHITE)));
        // Flügel mit Angel im Ursprung, Blatt läuft nach +X
        boolean glas = t.blatt == Tueren.GLAS;
        farbe(p, glas ? t.rahmen : t.blatt);
        if (glas) {
            BoxShapeBuilder.build(p, 0.05f, t.hoehe / 2, 0, 0.1f, t.hoehe, 0.07f); BoxShapeBuilder.build(p, b - 0.05f, t.hoehe / 2, 0, 0.1f, t.hoehe, 0.07f);
            BoxShapeBuilder.build(p, b / 2, 0.12f, 0, b, 0.24f, 0.07f); BoxShapeBuilder.build(p, b / 2, t.hoehe - 0.06f, 0, b, 0.12f, 0.07f);
            farbe(p, t.blatt); BoxShapeBuilder.build(p, b / 2, t.hoehe / 2, 0, b - 0.2f, t.hoehe - 0.35f, 0.03f);
        } else {
            BoxShapeBuilder.build(p, b / 2, t.hoehe / 2, 0, b, t.hoehe, 0.07f);
            farbe(p, Einrichter.heller(t.blatt, 0.8f)); BoxShapeBuilder.build(p, b / 2, 0.65f, 0, b * 0.7f, 0.8f, 0.09f); BoxShapeBuilder.build(p, b / 2, 1.65f, 0, b * 0.7f, 0.8f, 0.09f);
        }
        farbe(p, 0xe0c060); BoxShapeBuilder.build(p, b - 0.16f, 1.05f, 0, 0.06f, 0.22f, 0.17f);
        return mb.end();
    }

    private static void farbe(MeshPartBuilder p, int f) { p.setColor((f >> 16 & 255) / 255f, (f >> 8 & 255) / 255f, (f & 255) / 255f, 1f); }

    private Model bau(boolean wasBewegt) {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        int n = kasten(mb, r.t, r.kaesten, wasBewegt, false);
        if (!wasBewegt) {
            MeshPartBuilder p = mb.part("rahmen", GL20.GL_TRIANGLES, ATTR, new Material(ColorAttribute.createDiffuse(Color.WHITE))); // Laibung bis zur Aussenseite des Türrahmens
            float a = r.t.breite / 2, h = r.t.hoehe, v = r.t.stock > 0 ? -Tuer.WAND : -Tuer.WAND - 0.2f;
            farbe(p, r.t.rahmen);
            quader(p, -a - 0.1f, 0, v, -a, h, 0); quader(p, a, 0, v, a + 0.1f, h, 0); quader(p, -a, h, v, a, h + 0.1f, 0);
            farbe(p, r.boden); quader(p, -a, -0.05f, v, a, 0.07f, 0);
            kasten(mb, r.t, r.kaesten, false, true);
        }
        Model m = mb.end();
        if (n == 0) { m.dispose(); return null; }
        return m;
    }

    private static int kasten(ModelBuilder mb, Tuer t, com.badlogic.gdx.utils.Array<Raum.Kasten> ks, boolean bewegt, boolean licht) {
        MeshPartBuilder p = null;
        int n = 0;
        for (Raum.Kasten k : ks) {
            if (k.beweglich != bewegt || !bewegt && k.licht != licht) continue;
            if (n % PAKET == 0) {
                Material m = new Material(ColorAttribute.createDiffuse(Color.WHITE));
                if (licht) m.set(ColorAttribute.createEmissive(0.32f, 0.32f, 0.32f, 1));
                p = mb.part((licht ? "licht" : "raum") + n / PAKET, GL20.GL_TRIANGLES, ATTR, m);
            }
            farbe(p, k.farbe);
            if (k.seite == 0) quader(p, t, k.u0, k.y0, k.v0, k.u1, k.y1, k.v1); else flaeche(p, t, k);
            n++;
        }
        return n;
    }

    /** Treppenhaus und andere Dinge, die nicht zu einem einzelnen Raum gehören. */
    static Model bauen(Tuer t, com.badlogic.gdx.utils.Array<Raum.Kasten> ks) {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        kasten(mb, t, ks, false, false); kasten(mb, t, ks, false, true);
        return mb.end();
    }

    private void quader(MeshPartBuilder p, float u0, float y0, float v0, float u1, float y1, float v1) { quader(p, r.t, u0, y0, v0, u1, y1, v1); }
    private static void quader(MeshPartBuilder p, Tuer t, float u0, float y0, float v0, float u1, float y1, float v1) {
        float x0 = t.weltX(u0, v0) - t.x, x1 = t.weltX(u1, v1) - t.x, z0 = t.weltZ(u0, v0) - t.z, z1 = t.weltZ(u1, v1) - t.z;
        BoxShapeBuilder.build(p, (x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2, Math.abs(x1 - x0), y1 - y0, Math.abs(z1 - z0));
    }

    private static final MeshPartBuilder.VertexInfo[] ECKE = {new MeshPartBuilder.VertexInfo(), new MeshPartBuilder.VertexInfo(), new MeshPartBuilder.VertexInfo(), new MeshPartBuilder.VertexInfo()};
    private static final Color OBEN = new Color(), UNTEN = new Color();
    /** Einzelne sichtbare Seite. Wände, Böden und Decken brauchen so nur ein Sechstel der Punkte. */
    private static void flaeche(MeshPartBuilder p, Tuer t, Raum.Kasten k) {
        float x0 = t.weltX(k.u0, k.v0) - t.x, x1 = t.weltX(k.u1, k.v1) - t.x, z0 = t.weltZ(k.u0, k.v0) - t.z, z1 = t.weltZ(k.u1, k.v1) - t.z;
        float ax = Math.min(x0, x1), bx = Math.max(x0, x1), az = Math.min(z0, z1), bz = Math.max(z0, z1);
        OBEN.set((k.farbe >> 16 & 255) / 255f, (k.farbe >> 8 & 255) / 255f, (k.farbe & 255) / 255f, 1);
        UNTEN.set(OBEN).mul(k.unten, k.unten, k.unten, 1);
        if (k.seite <= 2) {
            float y = k.seite == 1 ? k.y1 : k.y0, s = k.seite == 1 ? 1 : -1;
            p.setColor(OBEN);
            if (k.seite == 1) p.rect(ax, y, bz, bx, y, bz, bx, y, az, ax, y, az, 0, s, 0); else p.rect(ax, y, az, bx, y, az, bx, y, bz, ax, y, bz, 0, s, 0);
            return;
        }
        int su = k.seite == 5 ? 1 : k.seite == 6 ? -1 : 0, sv = k.seite == 3 ? 1 : k.seite == 4 ? -1 : 0, nx = su * t.tx + sv * t.nx, nz = su * t.tz + sv * t.nz;
        // Eckpunkte von aussen gesehen gegen den Uhrzeigersinn: unten links, unten rechts, oben rechts, oben links
        float lx, lz, rx, rz;
        if (nz != 0) { lz = rz = nz > 0 ? bz : az; lx = nz > 0 ? ax : bx; rx = nz > 0 ? bx : ax; }
        else { lx = rx = nx > 0 ? bx : ax; lz = nx > 0 ? bz : az; rz = nx > 0 ? az : bz; }
        ECKE[0].setPos(lx, k.y0, lz).setNor(nx, 0, nz).setCol(UNTEN); ECKE[1].setPos(rx, k.y0, rz).setNor(nx, 0, nz).setCol(UNTEN);
        ECKE[2].setPos(rx, k.y1, rz).setNor(nx, 0, nz).setCol(OBEN); ECKE[3].setPos(lx, k.y1, lz).setNor(nx, 0, nz).setCol(OBEN);
        p.setColor(Color.WHITE);
        p.rect(ECKE[0], ECKE[1], ECKE[2], ECKE[3]);
    }

    /** Dreht die Flügel nach innen. offen 0..1. */
    void stellen(float offen) {
        Tuer t = r.t;
        float s = offen * offen * (3 - 2 * offen) * 95f;
        if (t.stock > 0 && t.lift) { // Lifttüren gleiten zur Seite
            float g = (float) Math.toDegrees(Math.atan2(-t.tz, t.tx)), weg = offen * offen * (3 - 2 * offen) * t.breite / 2 * 0.96f, w = -0.12f;
            links.transform.setToTranslation(t.weltX(-t.breite / 2 - weg, w), t.basis, t.weltZ(-t.breite / 2 - weg, w)).rotate(0, 1, 0, g);
            rechts.transform.setToTranslation(t.weltX(t.breite / 2 + weg, w), t.basis, t.weltZ(t.breite / 2 + weg, w)).rotate(0, 1, 0, g + 180);
            return;
        }
        // Richtung der Fassade als Drehwinkel: lokale X-Achse zeigt nach +u
        float grund = (float) Math.toDegrees(Math.atan2(-t.tz, t.tx));
        // Steht das Haus gespiegelt, muss der Flügel andersherum schwenken, damit er immer nach innen aufgeht
        float sinn = t.tx * t.nz - t.tz * t.nx > 0 ? -1 : 1;
        float v = -Tuer.WAND * 0.5f;
        links.transform.setToTranslation(t.weltX(-t.breite / 2, v), t.basis, t.weltZ(-t.breite / 2, v)).rotate(0, 1, 0, grund + sinn * s);
        if (rechts != null) rechts.transform.setToTranslation(t.weltX(t.breite / 2, v), t.basis, t.weltZ(t.breite / 2, v)).rotate(0, 1, 0, grund + 180 - sinn * s);
    }

    @Override public void dispose() { for (com.badlogic.gdx.graphics.g3d.Model q : new com.badlogic.gdx.graphics.g3d.Model[]{fest, beweglich, fluegel}) if (q != null) ch.blockcity.spass.Wiederholung.vergiss(q); fest.dispose(); if (beweglich != null) beweglich.dispose(); fluegel.dispose(); }
}
