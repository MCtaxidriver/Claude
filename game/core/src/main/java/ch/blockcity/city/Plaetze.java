package ch.blockcity.city;

import static ch.blockcity.city.CityMap.*;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;

/**
 * Wer etwas auf den Boden stellt, reserviert hier seinen Platz. So steht nie eine Haltestelle im Taxipunkt oder eine Laterne im Wartehaus:
 * Grosse Dinge suchen sich eine freie Stelle, kleine Möbel weichen aus.
 */
public final class Plaetze {
    /** Ein gedrehtes Rechteck am Boden. */
    public static final class Platz { public final String was; public final float x, z, yaw, b, t; final float s, c; Platz(String was, float x, float z, float yaw, float b, float t) { this.was = was; this.x = x; this.z = z; this.yaw = yaw; this.b = b; this.t = t; s = MathUtils.sin(yaw); c = MathUtils.cos(yaw); } }
    public final Array<Platz> alle = new Array<>();
    private final CityMap m;
    Plaetze(CityMap m) { this.m = m; }

    /** Mitte, Drehung und halbe Grösse. dx und dz verschieben die Mitte im gedrehten System. */
    public static Platz platz(String was, float x, float z, float yaw, float dx, float dz, float b, float t) { float s = MathUtils.sin(yaw), c = MathUtils.cos(yaw); return new Platz(was, x + c * dx + s * dz, z - s * dx + c * dz, yaw, b, t); }
    public void reserviere(Platz p) { alle.add(p); }

    private static boolean trennt(Platz p, Platz q, float ax, float az, float rand) {
        float d = Math.abs((q.x - p.x) * ax + (q.z - p.z) * az), rp = p.b * Math.abs(p.c * ax - p.s * az) + p.t * Math.abs(p.s * ax + p.c * az), rq = q.b * Math.abs(q.c * ax - q.s * az) + q.t * Math.abs(q.s * ax + q.c * az); return d > rp + rq + rand;
    }
    public static boolean beruehrt(Platz p, Platz q, float rand) { return !trennt(p, q, p.c, -p.s, rand) && !trennt(p, q, p.s, p.c, rand) && !trennt(p, q, q.c, -q.s, rand) && !trennt(p, q, q.s, q.c, rand); }
    /** Liegt der Punkt auf einem reservierten Platz? */
    public boolean belegt(float x, float z, float r) { for (int i = 0; i < alle.size; i++) { Platz p = alle.get(i); float dx = x - p.x, dz = z - p.z; if (Math.abs(dx) > 14 || Math.abs(dz) > 14) continue; if (Math.abs(dx * p.c - dz * p.s) < p.b + r && Math.abs(dx * p.s + dz * p.c) < p.t + r) return true; } return false; }

    /** Fällt Bäume und Büsche, wo gleich etwas gebaut wird. */
    public void roden(float x, float z, float b, float t) { for (int cz = cellOf(z - t); cz <= cellOf(z + t); cz++) for (int cx = cellOf(x - b); cx <= cellOf(x + b); cx++) if (inside(cx, cz) && m.tiles[idx(cx, cz)] == TREE) m.tiles[idx(cx, cz)] = GRASS; }
    /** Was dem Platz im Weg steht, oder null. ohne ist ein Platz, der nicht zählt, meist der eigene. */
    public String stoert(Platz p, Platz ohne) {
        for (Platz q : alle) if (q != ohne && beruehrt(p, q, .5f)) return q.was;
        float hoch = -1e9f, tief = 1e9f; int nb = Math.max(1, MathUtils.ceil(p.b / 1.2f)), nt = Math.max(1, MathUtils.ceil(p.t / 1.2f));
        for (int i = -nb; i <= nb; i++) for (int j = -nt; j <= nt; j++) {
            float a = p.b * i / nb, b = p.t * j / nt, x = p.x + p.c * a + p.s * b, z = p.z - p.s * a + p.c * b; byte t = m.tileAt(x, z); if (t == WATER || t == BUILDING || t == BRIDGE || t == TREE || roadTile(t)) return "Feld " + t; float h = m.boden(x, z); hoch = Math.max(hoch, h); tief = Math.min(tief, h); if (Mobiliar.vorTuer(m, x, z, .3f)) return "Haustür"; if (m.roads != null && m.roads.andereFahrbahn(-1, x, z, .2f)) return "Fahrbahn";
        }
        if (hoch - tief > .7f) return "Hang"; float r = p.b + p.t; for (int cz = cellOf(p.z - r - 2); cz <= cellOf(p.z + r + 2); cz++) for (int cx = cellOf(p.x - r - 2); cx <= cellOf(p.x + r + 2); cx++) if (inside(cx, cz) && m.tiles[idx(cx, cz)] == TREE && beruehrt(p, new Platz("", cellCenter(cx), cellCenter(cz), 0, 1.6f, 1.6f), 0)) return "Baum";
        FloatArray f = m.festeTeile(); float y0 = tief + .35f, y1 = hoch + 3.6f; for (int i = 0; i < f.size; i += 6) { float[] a = f.items; if (a[i] > p.x + r || a[i + 3] < p.x - r || a[i + 2] > p.z + r || a[i + 5] < p.z - r || a[i + 1] > y1 || a[i + 4] < y0) continue; if (beruehrt(p, kasten(a[i], a[i + 2], a[i + 3], a[i + 5]), .2f)) return "Mauer"; }
        f = m.extraBoxes; for (int i = 0; i < f.size; i += 5) { float[] a = f.items; if (a[i] > p.x + r || a[i + 2] < p.x - r || a[i + 1] > p.z + r || a[i + 3] < p.z - r) continue; if (beruehrt(p, kasten(a[i], a[i + 1], a[i + 2], a[i + 3]), .2f)) return "Kasten"; }
        return moebel(p, ohne == null);
    }
    private static Platz kasten(float x0, float z0, float x1, float z1) { return new Platz("", (x0 + x1) / 2, (z0 + z1) / 2, 0, (x1 - x0) / 2, (z1 - z0) / 2); }

    /** Möbel, die auch dann noch im Weg stehen, wenn der Platz reserviert ist: Ampeln, Schilder und was sonst fest zur Strasse gehört. */
    private String moebel(Platz p, boolean probe) {
        if (probe) alle.add(p); Sucher s = new Sucher(); s.p = p; Strassenbild b = new Strassenbild(m, s); int r = 2; for (int cz = cellOf(p.z) - r; cz <= cellOf(p.z) + r; cz++) for (int cx = cellOf(p.x) - r; cx <= cellOf(p.x) + r; cx++) if (inside(cx, cz)) { b.zelle(cx, cz); b.extra(cx, cz); if (cx >= 512 || cz >= 512) b.fern(cx, cz); } if (probe) alle.pop(); return s.da ? "Möbel" : null;
    }
    private static final class Sucher implements Stift {
        Platz p; boolean da; int art;
        @Override public void art(int a) { art = a; }
        @Override public void box(float cx, float cy, float cz, float w, float h, float d) { if (cy + h / 2 <= .3f || cy - h / 2 > 3.6f || da) return; da = beruehrt(p, new Platz("", cx, cz, 0, w / 2, d / 2), .1f); }
        @Override public void roh(float cx, float cy, float cz, float w, float h, float d) { box(cx, cy, cz, w, h, d); }
        @Override public void huelle(float cx, float cy, float cz, float w, float h, float d) { box(cx, cy, cz, w, h, d); }
        @Override public void giebel(float cx, float y, float cz, float w, float h, float d, boolean laengs) { }
        @Override public void stumpf(float x, float z, float a, float b, float y, float nx, float nz, float na, float nb, float ny) { }
        @Override public void farbe(float r, float g, float b) { }
        @Override public void flat(float x0, float z0, float x1, float z1, float y) { }
        @Override public void rotor(float x, float y, float z, float dx, float dy) { }
    }
}
