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
        float b = doppelt ? t.breite / 2 : t.breite;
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
        fluegel = mb.end();
        links = new ModelInstance(fluegel); rechts = doppelt ? new ModelInstance(fluegel) : null;
    }

    private void farbe(MeshPartBuilder p, int f) { p.setColor((f >> 16 & 255) / 255f, (f >> 8 & 255) / 255f, (f & 255) / 255f, 1f); }

    private Model bau(boolean wasBewegt) {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        MeshPartBuilder p = mb.part("raum", GL20.GL_TRIANGLES, ATTR, new Material(ColorAttribute.createDiffuse(Color.WHITE)));
        int n = kasten(p, wasBewegt, false);
        if (!wasBewegt) { // Laibung bis zur Aussenseite des Türrahmens
            float a = r.t.breite / 2, h = r.t.hoehe, v = r.t.stock > 0 ? -Tuer.WAND : -Tuer.WAND - 0.2f;
            farbe(p, r.t.rahmen);
            quader(p, -a - 0.1f, 0, v, -a, h, 0); quader(p, a, 0, v, a + 0.1f, h, 0); quader(p, -a, h, v, a, h + 0.1f, 0);
            farbe(p, r.boden); quader(p, -a, -0.05f, v, a, 0.07f, 0);
            MeshPartBuilder l = mb.part("licht", GL20.GL_TRIANGLES, ATTR, new Material(ColorAttribute.createDiffuse(Color.WHITE), ColorAttribute.createEmissive(0.32f, 0.32f, 0.32f, 1)));
            kasten(l, false, true);
        }
        Model m = mb.end();
        if (n == 0) { m.dispose(); return null; }
        return m;
    }

    private int kasten(MeshPartBuilder p, boolean bewegt, boolean licht) {
        int n = 0;
        for (Raum.Kasten k : r.kaesten) {
            if (k.beweglich != bewegt || !bewegt && k.licht != licht) continue;
            farbe(p, k.farbe);
            quader(p, k.u0, k.y0, k.v0, k.u1, k.y1, k.v1);
            n++;
        }
        return n;
    }

    private void quader(MeshPartBuilder p, float u0, float y0, float v0, float u1, float y1, float v1) {
        Tuer t = r.t;
        float x0 = t.weltX(u0, v0) - t.x, x1 = t.weltX(u1, v1) - t.x, z0 = t.weltZ(u0, v0) - t.z, z1 = t.weltZ(u1, v1) - t.z;
        BoxShapeBuilder.build(p, (x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2, Math.abs(x1 - x0), y1 - y0, Math.abs(z1 - z0));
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

    @Override public void dispose() { fest.dispose(); if (beweglich != null) beweglich.dispose(); fluegel.dispose(); }
}
