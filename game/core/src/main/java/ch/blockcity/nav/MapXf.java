package ch.blockcity.nav;

/** Weltkoordinaten (Meter) -> Bildschirm (Pixel) für Minimap und grosse Karte. Allokationsfrei: Ergebnis in x/y. */
public final class MapXf {
    /** Weltpunkt (Meter), der auf (ox, oy) liegt. */
    public float refX, refZ, ox, oy;
    /** Pixel pro Meter. */
    public float scale = 1f;
    /** Drehung der Karte (Radiant, gegen den Uhrzeigersinn). */
    public float rot;
    private float c = 1f, s = 0f;
    public float x, y;

    public MapXf set(float refX, float refZ, float ox, float oy, float scale, float rot) {
        this.refX = refX; this.refZ = refZ; this.ox = ox; this.oy = oy; this.scale = scale; this.rot = rot;
        c = (float) Math.cos(rot); s = (float) Math.sin(rot);
        return this;
    }

    /** Ergebnis in this.x / this.y. */
    public MapXf apply(float wx, float wz) {
        float sx = (wx - refX) * scale, sy = -(wz - refZ) * scale;
        x = ox + sx * c - sy * s;
        y = oy + sx * s + sy * c;
        return this;
    }

    /** Richtungsvektor (Welt) in Bildschirmrichtung drehen; Ergebnis in x/y (ohne Offset). */
    public MapXf dir(float dx, float dz) {
        float sx = dx, sy = -dz;
        x = sx * c - sy * s;
        y = sx * s + sy * c;
        return this;
    }
}
