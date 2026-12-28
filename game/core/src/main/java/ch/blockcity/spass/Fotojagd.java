package ch.blockcity.spass;

import ch.blockcity.GameWorld;
import ch.blockcity.Worlds;
import ch.blockcity.aircraft.Airplane;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.boats.Boat;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.missions.Achievements;
import ch.blockcity.systems.GameSystem;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/** Fotojagd: Jeden Tag stehen drei neue Motive auf der Liste. Wer sie mit der Kamera im Handy erwischt, bekommt Geld, für alle drei noch einen Bonus. */
public final class Fotojagd implements GameSystem {
    public static final int LOHN = 700, ALLE = 2000; public static final String PREFS = "blockcity-foto";
    private static final String[] MOTIV = {"EINE KUH", "DEN FERNSEHTURM", "EINEN POLIZISTEN", "EIN BOOT", "EIN TAXI", "EINEN BUS", "DREI LEUTE AUF EINEM BILD", "EIN GIPFELKREUZ", "DICH SELBST AUF EINEM DACH", "DEN SONNENUNTERGANG", "EIN FLUGZEUG", "EINEN HAFENKRAN", "EINEN HEISSLUFTBALLON", "DIE STADT VON WEIT OBEN", "DEN MOND", "DEIN AUTO IN DER LUFT"};
    private static final String[] TIPP = {"AUF DEN WEIDEN BEI DEN BAUERNHÖFEN", "MITTEN IN BLOCK CITY", "VOR DEM POSTEN ODER WENN DU ETWAS ANSTELLST", "AM HAFEN ODER AM SEE", "FAHREN IN JEDER STADT HERUM", "AN JEDER BUSHALTESTELLE", "AUF JEDEM PLATZ", "ZUOBERST AUF DEN BERGEN", "LEITERN UND LIFTE FÜHREN HINAUF", "ZWISCHEN 17 UND 19 UHR NACH WESTEN SCHAUEN", "AM FLUGHAFEN", "AM HAFEN IM SÜDEN", "AUF DEN BALLONWIESEN", "MEHR ALS 80 METER HOCH", "NACHTS AM HIMMEL", "ÜBER EINE SCHANZE SPRINGEN UND IM FLUG KNIPSEN"};
    private final GameWorld w; private final Preferences p; private long tag = -1; public final int[] heute = new int[3]; private int fertig; private final Vector3 v = new Vector3(), r = new Vector3();
    public static Fotojagd get(GameWorld w) { return w.system(Fotojagd.class); }
    public Fotojagd(GameWorld w) { this.w = w; Preferences q = null; try { q = Gdx.app == null ? null : Gdx.app.getPreferences(Worlds.prefs(PREFS)); } catch (RuntimeException ignored) { } p = q; neuerTag(); }
    private void neuerTag() { long t = System.currentTimeMillis() / 86400000L; if (t == tag) return; tag = t; java.util.Random z = new java.util.Random(t * 7919L); int n = 0; while (n < 3) { int m = z.nextInt(MOTIV.length); boolean neu = true; for (int i = 0; i < n; i++) if (heute[i] == m) neu = false; if (neu) heute[n++] = m; } fertig = p != null && p.getLong("tag", -1) == t ? p.getInteger("fertig", 0) : 0; }
    @Override public void update(GameWorld world, float dt) { }
    public String motiv(int i) { neuerTag(); return MOTIV[heute[i]]; } public String tipp(int i) { return TIPP[heute[i]]; } public boolean da(int i) { neuerTag(); return (fertig & 1 << i) != 0; } public int anzahl() { return Integer.bitCount(fertig); }

    /** Nach jedem Bild aus dem Fotomodus. Gibt zurück, was darauf zu sehen war, oder null. */
    public String geknipst(PerspectiveCamera c) {
        neuerTag(); String s = null; for (int i = 0; i < 3; i++) { if (da(i) || !drauf(heute[i], c)) continue; fertig |= 1 << i; w.addMoney(LOHN, null); s = "MOTIV GEFUNDEN: " + MOTIV[heute[i]] + "  +CHF " + LOHN; } if (s == null) return null; if (fertig == 7) { w.addMoney(ALLE, null); Achievements.gib(w, "Drei Bilder am Tag"); s = "ALLE DREI MOTIVE!  +" + (LOHN + ALLE); } if (p != null) { p.putLong("tag", tag); p.putInteger("fertig", fertig); p.flush(); } AudioSystem.play("erfolg", .8f, 1); return s;
    }
    /** Ist der Punkt gross genug und frei im Bild? */
    private boolean sieht(PerspectiveCamera c, float x, float y, float z, float weit) { r.set(x, y, z); float d = r.dst(c.position); if (d > weit * 60 / Math.max(15, c.fieldOfView) || d < .6f) return false; v.set(r); c.project(v, 0, 0, 1000, 1000); if (v.z > 1 || v.x < 60 || v.x > 940 || v.y < 60 || v.y > 940) return false; if ((x - c.position.x) * c.direction.x + (y - c.position.y) * c.direction.y + (z - c.position.z) * c.direction.z < 0) return false; r.sub(c.position).scl(1 / d); return w.city.raycastKamera(c.position, r, d) > d - 4; }
    private boolean wagen(PerspectiveCamera c, java.util.function.Predicate<Vehicle> wie, float weit) { for (int i = 0; i < w.vehicles.size; i++) { Vehicle q = w.vehicles.get(i); if (!q.removed && wie.test(q) && sieht(c, q.pos.x, q.pos.y + 1, q.pos.z, weit)) return true; } return false; }
    private boolean himmel(PerspectiveCamera c, float sx, float sy, float sz) { r.set(sx, sy, sz).nor(); return c.direction.dot(r) > .86f && w.city.raycastKamera(c.position, r, 300) > 280; }
    private boolean drauf(int m, PerspectiveCamera c) {
        float t = w.dayTime, a = (t - 6) / 12 * MathUtils.PI, e = MathUtils.sin(a), q = MathUtils.cos(a); switch (m) {
            case 0: { ch.blockcity.npc.Tiere ti = ch.blockcity.npc.Tiere.get(w); for (var h : ti.herden) if (h.tiere != null && h.art == ch.blockcity.npc.Tiere.KUH) for (var k : h.tiere) if (sieht(c, k.x, w.city.boden(k.x, k.z) + .9f, k.z, 26)) return true; return false; }
            case 1: for (var b : w.city.buildings) if ("Fernsehturm".equals(b.name)) return sieht(c, (b.x0 + b.x1) * 4f, 104, (b.z0 + b.z1) * 4f, 420) || sieht(c, (b.x0 + b.x1) * 4f, 60, (b.z0 + b.z1) * 4f, 420); return false;
            case 2: for (int i = 0; i < w.npcs.size; i++) if (w.npcs.get(i) instanceof ch.blockcity.police.Officer o && !o.dead && sieht(c, o.pos.x, o.pos.y + 1.2f, o.pos.z, 22)) return true; return false;
            case 3: return wagen(c, x -> x instanceof Boat, 45);
            case 4: return wagen(c, x -> x instanceof Car k && k.type != null && k.type.id.equals("taxi"), 32);
            case 5: return wagen(c, x -> x instanceof Car k && k.type != null && k.type.id.equals("bus"), 45);
            case 6: { int n = 0; for (int i = 0; i < w.npcs.size; i++) { var o = w.npcs.get(i); if (!o.dead && o.vehicle == null && sieht(c, o.pos.x, o.pos.y + 1.2f, o.pos.z, 24)) n++; } return n >= 3; }
            case 7: for (var b : ch.blockcity.world.Gipfel.get(w).alle) if (sieht(c, b.x, b.y + 2.5f, b.z, 45)) return true; return false;
            case 8: return w.player.vehicle == null && w.player.pos.y - w.city.boden(w.player.pos.x, w.player.pos.z) > 8 && w.player.onGround && sieht(c, w.player.pos.x, w.player.pos.y + 1.2f, w.player.pos.z, 26);
            case 9: return t > 16.6f && t < 18.8f && himmel(c, q * .9f, Math.max(.05f, e * 1.1f), .35f);
            case 10: return wagen(c, x -> x instanceof Airplane, 60);
            case 11: { var k = ch.blockcity.verkehr.Hafenkran.get(w); for (int i = 0; i < 4; i++) try { Vector3 o = k.ort(i); if (sieht(c, o.x - 4, o.y + 24, o.z - 4, 130)) return true; } catch (RuntimeException x) { return false; } return false; }
            case 12: { Array<Luft.Ballon> b = Luft.get(w).ballone; for (Luft.Ballon k : b) if (sieht(c, k.x, k.y + 14, k.z, 120)) return true; return false; }
            case 13: return c.position.y - Math.max(0, w.city.boden(c.position.x, c.position.z)) > 80 && c.direction.y < -.05f;
            case 14: return e < -.12f && himmel(c, -q * .9f, Math.max(.1f, -e * 1.1f), .35f);
            default: return w.player.vehicle instanceof Car k && k.stAir && k.pos.y - w.groundHeight(k.pos.x, k.pos.z, k.pos.y) > .8f && sieht(c, k.pos.x, k.pos.y + .8f, k.pos.z, 30);
        }
    }
    /** Nur für Tests. */
    public String debug(String a) { StringBuilder s = new StringBuilder("[FOTO]"); if (a.startsWith("m")) { heute[0] = Integer.parseInt(a.substring(1)); fertig = 0; } for (int i = 0; i < 3; i++) s.append(' ').append(motiv(i)).append(da(i) ? " ok" : ""); s.append(" | im Bild:"); for (int i = 0; i < MOTIV.length; i++) if (drauf(i, w.camera.cam)) s.append(' ').append(MOTIV[i]).append(','); return s.toString(); }
}
