package ch.blockcity.aircraft;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.verkehr.Traeger;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Einfaches Fliegen: Hebel nach oben steigt, ohne Hebel bleibt das Flugzeug gerade, es stürzt nicht ab und landet auf Knopfdruck von selbst. */
public final class Fluglotse {
    private Fluglotse() { }
    /** Pisten der beiden Flughäfen und das Trägerdeck: Mitte x, z, halbe Länge, Höhe. */
    static final float[][] PISTEN = new float[3][]; static final String[] NAMEN = {"BLOCK CITY", "WESTFELD", "FLUGZEUGTRÄGER"};
    static void piste(int i, float x, float z, float halb) { PISTEN[i] = new float[]{x, z, halb, 0}; if (PISTEN[2] == null) PISTEN[2] = new float[]{Traeger.X, Traeger.Z - 5, Traeger.HL - 14, Traeger.DECK}; }
    public static int naechste(Vector3 p) { int b = -1; float bd = 1e18f; for (int i = 0; i < 3; i++) if (PISTEN[i] != null) { float d = (float) Math.hypot(p.x - PISTEN[i][0], p.z - PISTEN[i][1]); if (d < bd) { bd = d; b = i; } } return b; }
    /** Höchstes Hindernis auf den nächsten Metern in Flugrichtung. */
    private static float voraus(GameWorld w, Airplane a, float weit) { float h = -1; for (float d = 0; d <= weit; d += 8) { float x = a.pos.x + a.forwardX() * d, z = a.pos.z + a.forwardZ() * d; h = Math.max(h, Math.max(w.city.boden(x, z), w.city.oben(x, z, 1e6f))); } return h; }

    /** Rechnet die Eingabe um. Gibt den gewünschten Anstellwinkel zurück, oder NaN für die normale Steuerung. */
    static float winkel(GameWorld w, Airplane a, float my, float dt) {
        float v = a.speed, st = a.spec.vStall; if (a.grounded) return v > a.spec.vTake * 1.05f && a.throttle > .5f ? .2f : Float.NaN;
        boolean leer = a.throttle < .3f, landen = leer && gepflastert(w, a); if (!landen && a.speed < st * (leer ? 1.08f : 1.25f)) a.speed += 16 * dt; // der Schub gehört dem Piloten, ohne Schub gleitet das Flugzeug langsam und sinkt sanft
        float soll = my * .5f; if (landen) return a.altAgl > 6 ? Math.min(soll, -.12f) : .02f; if (leer) soll = Math.min(soll, -.07f); if (a.altAgl < 28 && a.throttle > .5f && my > -.2f) soll = Math.max(soll, .16f);
        float hoch = voraus(w, a, 60 + v * 2.2f) + 14, rand = a.pos.y - a.gearH - hoch; if (rand < 0) soll = Math.max(soll, MathUtils.clamp(-rand * .03f, .06f, .55f)); else if (soll < 0) soll = Math.max(soll, -rand * .02f); return soll;
    }
    static boolean gepflastert(GameWorld w, Airplane a) { for (float d = 0; d < 90; d += 15) { byte t = w.city.tileAt(a.pos.x + a.forwardX() * d, a.pos.z + a.forwardZ() * d); if (t != CityMap.RUNWAY && t != CityMap.ROLLWEG && t != CityMap.VORFELD) return Traeger.get(w).anDeck(a.pos); } return true; }

    /** Landet von selbst. true, solange der Lotse fliegt. */
    static boolean landen(GameWorld w, Airplane a, float dt) {
        float[] p = PISTEN[a.lotse]; Vector3 q = a.pos; float r = a.lotseR, g = p[3] + a.gearH, anfang = p[0] - r * (p[2] - (a.lotse == 2 ? 4 : 40)), weg = (anfang - q.x) * r, seit = Math.abs(q.z - p[1]); boolean lang = weg > 0, spur = seit < 9 && Math.abs(diff(r * MathUtils.HALF_PI, a.yaw)) < .25f; float tempo = a.lotse == 2 ? 46 : 58;
        a.throttle = .35f; if (!a.lotseEnd) {
            float zx, zz = p[1]; if (seit < 60 && lang && weg < 1500) zx = q.x + r * 110; else zx = anfang - r * 820; float soll = MathUtils.atan2(zx - q.x, zz - q.z); a.yaw = dreh(a.yaw, soll, 1.15f * dt); a.roll += (MathUtils.clamp(-diff(soll, a.yaw) * .9f, -.6f, .6f) - a.roll) * Math.min(1, 4 * dt);
            float hoch = Math.max(g + MathUtils.clamp(weg / 800, .02f, 1) * 85, spur && weg < 700 ? 0 : voraus(w, a, 160) + 25), dy = MathUtils.clamp(hoch - q.y, -20 * dt, 24 * dt); q.y += dy; a.pitch += (MathUtils.clamp(dy / dt / 70, -.2f, .3f) - a.pitch) * Math.min(1, 3 * dt); a.speed += MathUtils.clamp((spur ? tempo : 80) - a.speed, -22 * dt, 22 * dt);
            if (spur && weg < 12) { a.lotseEnd = true; ch.blockcity.audio.AudioSystem.play(w, "landen", .8f); } if (seit < 60 && !lang && !spur) { q.y = Math.max(q.y, g + 60); }
        } else { a.yaw = dreh(a.yaw, r * MathUtils.HALF_PI, .8f * dt); q.z += (p[1] - q.z) * Math.min(1, 2 * dt); q.y += (g - q.y) * Math.min(1, 5 * dt); a.pitch *= 1 - Math.min(1, 5 * dt); a.roll *= 1 - Math.min(1, 6 * dt); a.speed = Math.max(0, a.speed - (a.lotse == 2 ? 24 : 9) * dt); a.throttle = 0; }
        float x = a.forwardX() * a.speed, z = a.forwardZ() * a.speed; q.x += x * dt; q.z += z * dt; a.vel.set(x, 0, z); a.grounded = a.lotseEnd && q.y - g < .1f; a.altAgl = Math.max(0, q.y - g);
        if (a.lotseEnd && a.speed < .5f) { a.lotse = -1; a.speed = 0; q.y = g; w.toast("Gelandet: " + NAMEN[a.lotse < 0 ? naechste(q) : a.lotse] + ". Der Lotse wünscht einen schönen Tag.", 4, new Color(.5f, 1, .6f, 1)); return false; } return true;
    }
    static void anfangen(GameWorld w, Airplane a) { int i = naechste(a.pos); if (i < 0) return; a.lotse = i; a.lotseEnd = false; float[] p = PISTEN[i]; a.lotseR = a.pos.x < p[0] || i == 2 ? 1 : -1; w.toast("Der Lotse übernimmt und landet: " + NAMEN[i] + ". Nochmals tippen bricht ab.", 4, new Color(.6f, .9f, 1, 1)); }
    private static float diff(float a, float b) { float d = a - b; while (d > MathUtils.PI) d -= MathUtils.PI2; while (d < -MathUtils.PI) d += MathUtils.PI2; return d; }
    private static float dreh(float von, float nach, float max) { return von + MathUtils.clamp(diff(nach, von), -max, max); }
}
