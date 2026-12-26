package ch.blockcity.weltraum;

import ch.blockcity.GameWorld;
import ch.blockcity.innen.Raum;
import ch.blockcity.render.RenderContext;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.FloatArray;

/**
 * Ein Ort ausserhalb der Karte. Solange ich dort bin, fragt {@link ch.blockcity.city.CityMap} hier nach Boden und Wänden,
 * und die Stadt steht still. Alle Orte liegen östlich vom Kartenrand, damit sich nichts in die Quere kommt.
 */
public abstract class Fremdwelt {
    /** Feste Quader: x0, y0, z0, x1, y1, z1. */
    protected final FloatArray kaesten = new FloatArray();
    /** Mitte des Ortes in Weltkoordinaten. */
    public final float mx, mz;

    protected Fremdwelt(float mx, float mz) { this.mx = mx; this.mz = mz; }

    /** Bodenhöhe ohne Bauten. */
    public abstract float boden(float x, float z);
    /** Fallbeschleunigung in m/s², 0 heisst: ich schwebe. */
    public abstract float schwerkraft();
    /** Unter Wasser schwimme ich, statt zu schweben. */
    public boolean wasser() { return false; }
    /** Hält die Figur im Gebiet. */
    protected abstract boolean rand(Vector3 p);
    /** Läuft gerade ein Flug mit eigener Kamera und Steuerung? Dann stehen Figur und Waffen still. */
    public boolean film() { return false; }
    /** Führt ein anderes System diesen Ort, zum Beispiel die Metro? Dann zeichnet er sich selbst. */
    public boolean eigen() { return false; }
    public void szene(GameWorld w, com.badlogic.gdx.graphics.g3d.ModelBatch batch, RenderContext ctx) { }
    public abstract void update(GameWorld w, float dt);
    public abstract void render(GameWorld w, RenderContext ctx);
    /** Wo ich nach einem Tod wieder aufwache. */
    public abstract void aufwachen(Vector3 aus);

    /** Quader um einen Punkt relativ zur Mitte, y ab dem Nullpunkt. */
    protected void fest(float x, float y, float z, float sx, float sy, float sz) {
        kaesten.addAll(mx + x - sx / 2, y - sy / 2, mz + z - sz / 2, mx + x + sx / 2);
        kaesten.addAll(y + sy / 2, mz + z + sz / 2);
    }

    /** Oberste Fläche unter Füssen auf Höhe y oder -1000. */
    public float oben(float x, float z, float y) {
        float best = -1000;
        float[] k = kaesten.items;
        for (int i = 0; i < kaesten.size; i += 6)
            if (x > k[i] - .15f && x < k[i + 3] + .15f && z > k[i + 2] - .15f && z < k[i + 5] + .15f && k[i + 4] <= y + .45f && k[i + 4] > best) best = k[i + 4];
        return best;
    }

    /** Tiefste Unterkante zwischen altem und neuem Scheitel. */
    public float decke(float x, float z, float alt, float neu, float r) {
        float best = Float.MAX_VALUE;
        float[] k = kaesten.items;
        for (int i = 0; i < kaesten.size; i += 6)
            if (k[i + 1] >= alt - .05f && k[i + 1] <= neu && x > k[i] - r && x < k[i + 3] + r && z > k[i + 2] - r && z < k[i + 5] + r) best = Math.min(best, k[i + 1]);
        return best;
    }
    /** Schiebt einen Kreis aus allem Festen. n sammelt die Richtung. */
    public boolean stoss(Vector3 p, float r, Vector3 n) {
        rand(p); // der Rand hält mich nur auf, er zählt nicht als Aufprall
        boolean hit = false;
        float nx = 0, nz = 0;
        float[] k = kaesten.items;
        for (int i = 0; i < kaesten.size; i += 6) {
            if (p.y >= k[i + 4] - .3f || p.y + 1.7f <= k[i + 1]) continue;
            float qx = MathUtils.clamp(p.x, k[i], k[i + 3]), qz = MathUtils.clamp(p.z, k[i + 2], k[i + 5]);
            float dx = p.x - qx, dz = p.z - qz, d2 = dx * dx + dz * dz;
            if (d2 >= r * r) continue;
            hit = true;
            if (d2 < 1e-6f) {
                float a = p.x - k[i], b = k[i + 3] - p.x, c = p.z - k[i + 2], d = k[i + 5] - p.z, m = Math.min(Math.min(a, b), Math.min(c, d));
                if (m == a) { p.x = k[i] - r; nx--; } else if (m == b) { p.x = k[i + 3] + r; nx++; }
                else if (m == c) { p.z = k[i + 2] - r; nz--; } else { p.z = k[i + 5] + r; nz++; }
            } else {
                float d = (float) Math.sqrt(d2);
                p.x += dx / d * (r - d); p.z += dz / d * (r - d);
                nx += dx / d; nz += dz / d;
            }
        }
        if (n != null) {
            float l = (float) Math.sqrt(nx * nx + nz * nz);
            if (l > 0) n.set(nx / l, 0, nz / l); else n.setZero();
        }
        return hit;
    }

    /** Freies Schweben: schiebt die Figur in allen drei Richtungen aus dem Festen. y ist die Fusshöhe. */
    public void schweben(Vector3 p, Vector3 v, float r) {
        rand(p);
        float[] k = kaesten.items;
        for (int runde = 0; runde < 2; runde++) for (int i = 0; i < kaesten.size; i += 6) {
            float cy = p.y + .9f;
            float qx = MathUtils.clamp(p.x, k[i], k[i + 3]), qy = MathUtils.clamp(cy, k[i + 1], k[i + 4]), qz = MathUtils.clamp(p.z, k[i + 2], k[i + 5]);
            float dx = p.x - qx, dy = cy - qy, dz = p.z - qz, d2 = dx * dx + dy * dy + dz * dz;
            if (d2 >= r * r || d2 < 1e-8f) continue;
            float d = (float) Math.sqrt(d2);
            dx /= d; dy /= d; dz /= d;
            p.add(dx * (r - d), dy * (r - d), dz * (r - d));
            float vn = v.x * dx + v.y * dy + v.z * dz;
            if (vn < 0) v.add(-1.3f * vn * dx, -1.3f * vn * dy, -1.3f * vn * dz);
        }
    }

    /** Strahl bis zum ersten Hindernis. */
    public float strahl(Vector3 o, Vector3 d, float weit) {
        float[] k = kaesten.items;
        for (int i = 0; i < kaesten.size; i += 6) weit = Raum.quader(o.x, o.y, o.z, d.x, d.y, d.z, k[i], k[i + 1], k[i + 2], k[i + 3], k[i + 4], k[i + 5], weit);
        float vor = o.y - boden(o.x, o.z);
        for (float t = 1; t <= weit; t += 1) {
            float h = o.y + d.y * t - boden(o.x + d.x * t, o.z + d.z * t);
            if (h < 0) return Math.min(weit, t - 1 + Math.max(0, vor) / Math.max(1e-4f, vor - h));
            vor = h;
        }
        return weit;
    }
}
