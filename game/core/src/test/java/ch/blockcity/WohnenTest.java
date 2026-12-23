package ch.blockcity;

import static org.junit.jupiter.api.Assertions.*;

import ch.blockcity.city.CityGenerator;
import ch.blockcity.city.CityMap;
import ch.blockcity.innen.*;
import com.badlogic.gdx.math.Vector3;
import java.util.TreeMap;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Ich prüfe Grundrisse und Treppenhäuser: Jedes Zimmer muss zu Fuss erreichbar sein, jede Treppe führt hinauf und wieder hinunter. */
@org.junit.jupiter.api.parallel.Execution(org.junit.jupiter.api.parallel.ExecutionMode.CONCURRENT)
class WohnenTest {
    /** Läuft mit der Wegsuche der Figuren und der echten Kollision. true = angekommen. */
    private static boolean laufen(CityMap m, Raum r, Vector3 p, float u, float v) {
        Vector3 ziel = new Vector3();
        float zx = r.t.weltX(u, v), zz = r.t.weltZ(u, v);
        for (int i = 0; i < 900; i++) {
            if (Math.abs(p.x - zx) + Math.abs(p.z - zz) < 0.6f) return true;
            if (!r.schritt(p.x, p.z, zx, zz, ziel) || Math.abs(ziel.x - p.x) + Math.abs(ziel.z - p.z) < 0.02f) ziel.set(zx, 0, zz);
            float dx = ziel.x - p.x, dz = ziel.z - p.z, l = (float) Math.sqrt(dx * dx + dz * dz);
            p.x += dx / l * 0.08f; p.z += dz / l * 0.08f;
            m.resolveCircle(p, 0.35f, null);
            float b = r.bodenhoehe(p.x, p.y, p.z);
            p.y = b < 0 ? r.t.basis : b;
        }
        return false;
    }

    @ParameterizedTest
    @ValueSource(longs = {20261215L, 45L, 846L})
    void jedesZimmerIstErreichbar(long seed) {
        CityMap m = new CityGenerator(seed).generate();
        m.tueren = new Tueren(m);
        StringBuilder fehler = new StringBuilder();
        TreeMap<String, Integer> plaene = new TreeMap<>(), stile = new TreeMap<>(), arten = new TreeMap<>();
        int raeume = 0, zimmer = 0, gelaufen = 0, moebel = 0; long kaesten = 0, zeit = 0, laengste = 0;
        Vector3 p = new Vector3();
        for (Tuer erd : m.tueren.alle) for (int s = 0; s <= Math.min(6, Stockwerke.anzahl(erd)); s++) {
            Tuer t = s == 0 ? erd : Stockwerke.tuer(erd, s, seed);
            long start = System.nanoTime();
            Raum r = new Raum(t, seed);
            long dauer = System.nanoTime() - start;
            if (r.bereiche.size == 0) continue;
            zeit += dauer; if (raeume > 200) laengste = Math.max(laengste, dauer);
            raeume++; kaesten += r.kaesten.size;
            plaene.merge(r.grundriss, 1, Integer::sum);
            String wo = t.vorlage + " Haus " + t.nr + " Stock " + s + " " + r.grundriss + " " + (r.u1 - r.u0) + "x" + r.d + ": ";
            for (Raum.Bereich b : r.bereiche) {
                zimmer++;
                arten.merge(b.art, 1, Integer::sum); if (b.art.equals("BAD")) stile.merge(b.stil, 1, Integer::sum);
                float bu = 0, bv = 0, nah = 99;
                for (float u = b.u0 + 0.4f; u < b.u1 - 0.3f; u += 0.25f) for (float v = b.v0 + 0.4f; v < b.v1 - 0.3f; v += 0.25f) {
                    float d = Math.abs(u - (b.u0 + b.u1) / 2) + Math.abs(v - (b.v0 + b.v1) / 2);
                    if (d < nah && r.begehbar(u, v)) { nah = d; bu = u; bv = v; }
                }
                if (nah > 90) { if (!b.art.equals("NISCHE")) fehler.append(wo).append(b.art).append(" nicht erreichbar\n"); continue; }
                if (raeume % 9 != 0) continue;
                gelaufen++;
                m.innen = r; m.innenZu = true;
                p.set(t.weltX(0, 0.7f), t.basis, t.weltZ(0, 0.7f));
                if (!laufen(m, r, p, bu, bv)) fehler.append(wo).append(b.art).append(" im Weg stecken geblieben bei ").append(t.u(p.x, p.z)).append("/").append(t.v(p.x, p.z)).append('\n');
                m.innen = null;
            }
        }
        System.out.println("[WOHNEN] seed=" + seed + " Wohnungen=" + raeume + " Zimmer=" + zimmer + " abgelaufen=" + gelaufen + " Quader im Schnitt=" + kaesten / raeume + " ms im Schnitt=" + zeit / raeume / 1e6 + " längste=" + laengste / 1e6);
        System.out.println("[WOHNEN] " + plaene + "\n[WOHNEN] " + stile + "\n[WOHNEN] " + arten);
        assertEquals("", fehler.length() > 3000 ? fehler.substring(0, 3000) : fehler.toString());
        assertTrue(plaene.size() >= 8, "Zu wenig Grundrisse: " + plaene);
        assertTrue(stile.size() >= 8, "Zu wenig Stile: " + stile);
    }

    /** Geht hinter einem Ziel her, das in einem anderen Stock steht. Der Raum wechselt wie im Spiel auf dem Zwischenpodest. */
    private static String steigen(CityMap m, Tuer erd, Raum[] stock, Vector3 p, int von, int bis) {
        Vector3 ziel = new Vector3(), pod = new Vector3();
        Treppenhaus h = stock[0].treppe;
        int jetzt = von;
        h.podest(0, 1.2f, bis, pod);
        for (int i = 0; i < 4000; i++) {
            Raum r = stock[jetzt];
            m.innen = r; m.innenZu = jetzt == 0; r.verfolgt = pod; h.offen = 1; h.stock = jetzt;
            if (Math.abs(p.y - pod.y) < 0.2f && Math.abs(p.x - pod.x) + Math.abs(p.z - pod.z) < 0.7f) return "";
            r.wegpunkt(p, pod.x, pod.z, ziel);
            float dx = ziel.x - p.x, dz = ziel.z - p.z, l = Math.max(0.001f, (float) Math.sqrt(dx * dx + dz * dz)), alt = p.y;
            p.x += dx / l * 0.07f; p.z += dz / l * 0.07f;
            m.resolveCircle(p, 0.35f, null);
            float b = r.bodenhoehe(p.x, p.y, p.z);
            if (b >= 0) p.y = b; else p.y = r.t.basis;
            if (Math.abs(p.y - alt) > 0.45f) return "Sprung von " + alt + " auf " + p.y;
            if (h.drin(p)) jetzt = h.stockBei(p.y, jetzt);
            else if (!r.drin(p)) return "aus dem Haus gefallen bei " + erd.u(p.x, p.z) + "/" + p.y + "/" + erd.v(p.x, p.z);
        }
        return "stecken geblieben bei " + erd.u(p.x, p.z) + "/" + p.y + "/" + erd.v(p.x, p.z);
    }

    @ParameterizedTest
    @ValueSource(longs = {20261215L, 846L})
    void jedeTreppeFuehrtHinaufUndHinunter(long seed) {
        CityMap m = new CityGenerator(seed).generate();
        m.tueren = new Tueren(m);
        StringBuilder fehler = new StringBuilder();
        int haeuser = 0, stockwerke = 0;
        Vector3 p = new Vector3(), q = new Vector3();
        for (Tuer erd : m.tueren.alle) {
            Treppenhaus h = Treppenhaus.fuer(erd);
            if (h == null || erd.nr % 4 != 0) continue;
            int n = Stockwerke.anzahl(erd);
            haeuser++; stockwerke += n;
            Raum[] stock = new Raum[n + 1];
            for (int s = 0; s <= n; s++) stock[s] = new Raum(s == 0 ? erd : Stockwerke.tuer(erd, s, seed), seed);
            String wo = erd.vorlage + " Haus " + erd.nr + " mit " + n + " Stock: ";
            p.set(erd.weltX(0, 0.8f), 0, erd.weltZ(0, 0.8f));
            String f = steigen(m, erd, stock, p, 0, n);
            if (!f.isEmpty()) { fehler.append(wo).append("hinauf ").append(f).append('\n'); m.innen = null; continue; }
            // oben in die Wohnung hinein und wieder heraus
            Tuer o = stock[n].t;
            m.innenZu = false; h.podest(0, 1.2f, n, p);
            for (int i = 0; i < 60; i++) { p.x += o.nx * 0.05f; p.z += o.nz * 0.05f; m.resolveCircle(p, 0.35f, null); }
            if (h.drin(p) || !stock[n].drin(p)) fehler.append(wo).append("oben nicht in die Wohnung gekommen\n");
            p.y = o.basis;
            f = steigen(m, erd, stock, p, n, 0);
            if (!f.isEmpty()) fehler.append(wo).append("hinunter ").append(f).append('\n');
            // In alle Richtungen gegen die Wände: Aus dem Treppenhaus geht es nur in die Wohnung
            for (int s = 0; s <= n; s++) for (int k = 0; k < 8; k++) {
                h.podest(0, 1.2f, s, p);
                m.innen = stock[s]; m.innenZu = s == 0; h.stock = s;
                double a = k * Math.PI / 4;
                for (int i = 0; i < 90; i++) { p.x += (float) Math.sin(a) * 0.08f; p.z += (float) Math.cos(a) * 0.08f; m.resolveCircle(p, 0.35f, null); float b = m.innen.bodenhoehe(p.x, p.y, p.z); if (b >= 0) p.y = b; }
                if (!h.drin(p) && !m.innen.drin(p)) { fehler.append(wo).append("Treppenhaus undicht im Stock ").append(s).append(" Richtung ").append(k).append('\n'); break; }
            }
            m.innen = null;
        }
        System.out.println("[TREPPE] seed=" + seed + " Häuser=" + haeuser + " Stockwerke=" + stockwerke);
        assertEquals("", fehler.length() > 3000 ? fehler.substring(0, 3000) : fehler.toString());
        assertTrue(haeuser > 50);
    }
}
