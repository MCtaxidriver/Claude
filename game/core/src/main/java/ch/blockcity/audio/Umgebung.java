package ch.blockcity.audio;

import ch.blockcity.GameWorld;
import ch.blockcity.audio.Klaenge.Klang;
import ch.blockcity.city.CityMap;
import ch.blockcity.entity.Character;
import ch.blockcity.entity.Player;
import ch.blockcity.npc.Pedestrian;
import ch.blockcity.weather.WeatherSystem;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Schritte, Stimmen, Tiere und das Grundrauschen der Gegend. */
final class Umgebung {
    static final int ASPHALT = 0, GRAS = 1, SAND = 2, KIES = 3, HOLZ = 4, TEPPICH = 5, FLIESEN = 6, METALL = 7, WASSER = 8;

    /** Was ich mir pro Figur merke. */
    private static final class Merk { float leben, ruhe, gruss, hund; int schritt; boolean angst, tot; boolean hoch; float stimme; }

    private final AudioSystem a;
    private final Klang[] schritt = new Klang[Klaenge.BODEN.length];
    private static final int SCHRECK = 0, SCHMERZ = 1, TOD = 2, GRUSS = 3, RUF = 4, PLAUDERN = 5;
    private static final String[] ART = {"schreck", "schmerz", "tod", "gruss", "ruf", "plaudern"};
    private final Klang[][] stimme = new Klang[2][ART.length];
    private final Klang stadt, wald, meer, wind, grillen, feld, regen, regenDrin, raum, hund, vogel, moewe, glocke, muh;

    private boolean warAmBoden = true, warImWasser;
    private float luft, meinLeben = -1, verlust, meineRuhe, fallTempo, anfang = 1;
    private int meinSchritt;
    private boolean warTot;
    // Gegend
    private float pruefen, vogelIn = 3, tierIn = 4, moeweIn = 5;
    private float amWasser;
    private byte bezirk;
    private int stunde = -1;

    Umgebung(AudioSystem a) {
        this.a = a;
        for (int i = 0; i < schritt.length; i++) schritt[i] = a.klang("schritt_" + Klaenge.BODEN[i]);
        for (int i = 0; i < ART.length; i++) { stimme[0][i] = a.klang("stimme_tief_" + ART[i]); stimme[1][i] = a.klang("stimme_hoch_" + ART[i]); }
        stadt = a.klang("gegend_stadt"); wald = a.klang("gegend_wald"); meer = a.klang("gegend_meer"); wind = a.klang("gegend_wind"); grillen = a.klang("gegend_grillen"); feld = a.klang("gegend_feld");
        regen = a.klang("gegend_regen"); regenDrin = a.klang("gegend_regen_drin"); raum = a.klang("gegend_raum");
        hund = a.klang("hund"); vogel = a.klang("vogel"); moewe = a.klang("moewe"); glocke = a.klang("kuhglocke"); muh = a.klang("muh");
    }

    /** Worauf jemand an dieser Stelle steht. */
    private final Vector3 stelle = new Vector3();
    private float herdeIn;

    int boden(Vector3 p) {
        CityMap m = a.world.city;
        if (m.fremd != null) return KIES;
        if (m.innen != null && m.innen.drin(p)) return m.innen.bodenklang(p);
        if (p.y - m.boden(p.x, p.z) > 3 && m.heightAt(CityMap.cellOf(p.x), CityMap.cellOf(p.z)) > 0) return KIES; // Flachdach
        if (m.gelaende != null) { // Gipfelwege, Schnee und Fels
            int x = CityMap.cellOf(p.x), z = CityMap.cellOf(p.z);
            if (CityMap.inside(x, z) && (m.gelaende.wegzellen.get(CityMap.idx(x, z)) || m.gelaende.mitte(x, z) > 60 || m.gelaende.steil(x, z) > .75f)) return KIES;
        }
        byte b = m.districtAt(p.x, p.z);
        switch (m.tileAt(p.x, p.z)) {
            case CityMap.WATER: return p.y < 0.2f ? WASSER : HOLZ;
            case CityMap.BEACH: case CityMap.BADESTRAND: return SAND;
            case CityMap.GRASS: case CityMap.PARK: case CityMap.TREE: case CityMap.HECKE: return b == CityMap.D_DESERT ? SAND : GRAS;
            case CityMap.FELDWEG: case CityMap.SCHLEPPER: case CityMap.GLEIS: case CityMap.WERKHOF: return KIES;
            case CityMap.AUSSICHT: return HOLZ;
            case CityMap.PLAZA: return FLIESEN;
            case CityMap.LOT: case CityMap.HOF: return b == CityMap.D_SUBURB || b == CityMap.D_FOREST ? GRAS : ASPHALT;
            default: return ASPHALT;
        }
    }

    void takt(GameWorld w, float dt) {
        ich(w, dt);
        leute(w, dt);
        gegend(w, dt);
    }

    // ---------- Ich ----------
    private void ich(GameWorld w, float dt) {
        Player p = w.player;
        if (meineRuhe > 0) meineRuhe -= dt;
        if (meinLeben < 0) meinLeben = p.health;
        if (p.dead && !warTot) a.spiele(stimme[0][TOD], 0.9f, 0, 1.05f, 3);
        if (anfang > 0) { anfang -= dt; meinLeben = p.health; } // Der Spielstand setzt das Leben erst nach dem ersten Bild
        verlust += Math.max(0, meinLeben - p.health);
        meinLeben = p.health;
        if (p.dead) verlust = 0;
        else if (verlust > 1.5f && meineRuhe <= 0) {
            meineRuhe = 0.7f;
            float weg = verlust;
            verlust = 0;
            if (p.vehicle == null) a.spiele(a.klang("treffer_mensch"), 0.7f, 0, 0.9f, 2);
            if (weg > 4 || MathUtils.randomBoolean(0.5f)) a.spiele(stimme[0][SCHMERZ], 0.7f, 0, 1.05f, 2);
        }
        warTot = p.dead;
        if (p.vehicle != null || p.dead) { warAmBoden = true; luft = 0; warImWasser = false; return; }

        if (p.swimming && !warImWasser) a.spiele(a.klang("platsch"), 0.8f, 0, 1, 2);
        warImWasser = p.swimming;
        if (!p.onGround) {
            if (warAmBoden && p.vel.y > 4) a.spiele(a.klang("springen"), 0.8f, 0, 1, 1);
            luft += dt; fallTempo = Math.max(fallTempo, -p.vel.y);
        } else {
            if (!warAmBoden && luft > 0.25f && !p.swimming) {
                float st = MathUtils.clamp(fallTempo / 11, 0.35f, 1.2f);
                a.spiele(a.klang("landen"), 0.75f * st, 0, 1.15f - 0.2f * st, 1);
                a.spiele(schritt[boden(p.pos)], 0.9f * st, 0, 0.85f, 1);
            }
            luft = fallTempo = 0;
        }
        warAmBoden = p.onGround;
        int n = MathUtils.floor(p.walkPhase / MathUtils.PI + 0.5f);
        float sp2 = p.vel.x * p.vel.x + p.vel.z * p.vel.z;
        if (n != meinSchritt && sp2 > 0.5f && (p.onGround || p.swimming)) {
            float sp = (float) Math.sqrt(sp2);
            a.spiele(schritt[p.swimming ? WASSER : boden(p.pos)], 0.4f + 0.09f * Math.min(7, sp), (n & 1) == 0 ? 0.08f : -0.08f, 0.97f, 1);
            if (WeatherSystem.rain > 0.4f && !ch.blockcity.world.Winter.an() && !a.ichDrin() && (n & 1) == 0) a.spiele(schritt[WASSER], 0.22f, 0, 1.3f, 0);
        }
        meinSchritt = n;
    }

    // ---------- Andere ----------
    private void leute(GameWorld w, float dt) {
        Vector3 ich = w.player.pos;
        for (int i = 0; i < w.npcs.size; i++) {
            Character c = w.npcs.get(i);
            float d2 = c.pos.dst2(ich);
            if (d2 > 50 * 50) { if (c.ton instanceof Merk m) { m.leben = c.health; m.tot = c.dead; } continue; }
            Merk m;
            if (c.ton instanceof Merk) m = (Merk) c.ton;
            else {
                c.ton = m = new Merk();
                int z = System.identityHashCode(c);
                m.hoch = (z >> 3 & 1) == 0; m.stimme = 0.9f + (z >> 4 & 15) / 15f * 0.24f;
                m.leben = c.health; m.tot = c.dead; m.gruss = 2; m.hund = 2 + (z >> 5 & 7);
            }
            if (m.ruhe > 0) m.ruhe -= dt;
            if (m.gruss > 0) m.gruss -= dt;
            if (c.dead) { if (!m.tot) { m.tot = true; sag(c, m, TOD, 1); } continue; }
            m.tot = false;
            if (c.health < m.leben - 0.5f && m.ruhe <= 0) sag(c, m, SCHMERZ, 1);
            m.leben = c.health;
            if (c.vehicle != null) continue;
            boolean angst = false;
            if (c instanceof Pedestrian q) {
                angst = q.state == Pedestrian.State.FLEE || q.state == Pedestrian.State.COWER;
                if (angst && !m.angst && m.ruhe <= 0 && MathUtils.randomBoolean(0.7f)) sag(c, m, SCHRECK, 1);
                else if (q.state == Pedestrian.State.FIGHT && m.ruhe <= 0 && d2 < 200) { sag(c, m, RUF, 0.9f); m.ruhe = 3 + 3 * MathUtils.random(); }
                else if (q.state == Pedestrian.State.CHAT && m.ruhe <= 0 && d2 < 150) { sag(c, m, PLAUDERN, 0.7f); m.ruhe = 2.5f + 4 * MathUtils.random(); }
                else if (d2 < 7 && m.gruss <= 0 && q.isCalm() && w.player.vehicle == null && !w.player.aiming) { m.gruss = 45; if (MathUtils.randomBoolean(0.55f)) sag(c, m, GRUSS, 0.9f); }
                if (q.dogType >= 0 && d2 < 30 * 30 && (m.hund -= dt * (angst ? 4 : 1)) <= 0) {
                    m.hund = 7 + 14 * MathUtils.random();
                    a.an(hund, c.pos, 1, q.dogType == 0 ? 0.85f : q.dogType == 1 ? 1.25f : 1, 1);
                }
            } else if (a.ichDrin() && d2 < 14 && m.gruss <= 0 && w.wantedLevel == 0 && !w.player.aiming && Math.abs(c.pos.y - ich.y) < 1.5f) { m.gruss = 60; sag(c, m, GRUSS, 0.9f); }
            m.angst = angst;
            if (d2 < 13 * 13 && c.onGround) {
                int n = MathUtils.floor(c.walkPhase / MathUtils.PI + 0.5f);
                if (n != m.schritt && c.vel.x * c.vel.x + c.vel.z * c.vel.z > 0.6f) a.an(schritt[boden(c.pos)], c.pos, 0.55f, m.stimme, 0);
                m.schritt = n;
            }
        }
    }
    private void sag(Character c, Merk m, int art, float laut) {
        Klang k = stimme[m.hoch ? 1 : 0][art];
        a.an(k, c.pos, laut, m.stimme, k.rang);
        m.ruhe = Math.max(m.ruhe, 0.9f);
    }

    // ---------- Gegend ----------
    private static boolean acker(byte b) { return b >= CityMap.D_ACKER; }

    private void gegend(GameWorld w, float dt) {
        if (w.city.fremd != null) return; // im All ist es still
        Vector3 p = w.player.pos;
        CityMap c = w.city;
        if ((pruefen -= dt) <= 0) {
            pruefen = 0.5f;
            bezirk = c.districtAt(p.x, p.z);
            // Wie nah ist das Wasser? Drei Ringe mit je acht Punkten
            float n = 0;
            for (int r = 0; r < 3; r++) for (int i = 0; i < 8; i++) {
                float ab = r == 0 ? 10 : r == 1 ? 32 : 64, w0 = i * MathUtils.PI / 4;
                if (c.tileAt(p.x + ab * MathUtils.cos(w0), p.z + ab * MathUtils.sin(w0)) == CityMap.WATER) n += r == 0 ? 0.09f : r == 1 ? 0.06f : 0.035f;
            }
            amWasser = Math.min(1, n);
        }
        float zeit = w.dayTime, hoch = p.y;
        boolean nacht = zeit < 5.6f || zeit > 20.8f, drin = a.ichDrin(), auto = w.player.vehicle != null;
        float nass = ch.blockcity.world.Winter.an() ? 0 : WeatherSystem.rain, daempf = drin ? 0.22f : auto ? 0.45f : 1;
        // Regen, drinnen und im Auto gedämpft
        if (nass > 0.05f) a.schleife(AudioSystem.REGEN, drin || auto ? regenDrin : regen, nass * (drin ? 0.45f : auto ? 0.6f : 0.75f), 1, 0);
        boolean land = acker(bezirk), gruen = bezirk == CityMap.D_FOREST || bezirk == CityMap.D_PARK;
        boolean urban = bezirk == CityMap.D_DOWNTOWN || bezirk == CityMap.D_RESIDENTIAL || bezirk == CityMap.D_INDUSTRIAL || bezirk == CityMap.D_AIRPORT || bezirk == CityMap.D_SUBURB;
        if (drin) { a.schleife(AudioSystem.GEGEND, raum, 0.5f, 1, 0); if (urban) a.schleife(AudioSystem.GEGEND2, stadt, 0.12f, 0.8f, 0); return; }
        // Hauptteppich: Wind in der Höhe, Meer am Wasser, sonst nach Gegend
        float hoehe = MathUtils.clamp((hoch - 9) / 40, 0, 1);
        Klang k; float l, h = 1;
        if (hoehe > 0.15f) { k = wind; l = 0.25f + 0.55f * hoehe; h = 0.9f + 0.25f * hoehe; }
        else if (amWasser > 0.18f && bezirk != CityMap.D_DOWNTOWN) { k = meer; l = 0.18f + 0.6f * amWasser; }
        else if (gruen) { k = wald; l = bezirk == CityMap.D_FOREST ? 0.6f : 0.4f; }
        else if (land) { k = feld; l = nacht ? 0.25f : 0.6f; }
        else if (bezirk == CityMap.D_DESERT) { k = wind; l = 0.35f; h = 0.8f; }
        else if (urban) { k = stadt; l = (bezirk == CityMap.D_DOWNTOWN ? 0.75f : bezirk == CityMap.D_SUBURB ? 0.35f : 0.55f) * (nacht ? 0.55f : 1); }
        else { k = meer; l = 0.35f; }
        a.schleife(AudioSystem.GEGEND, k, l * daempf, h, 0);
        // Zweiter Teppich: nachts Grillen im Grünen, sonst ferne Stadt oder fernes Wasser
        if (nacht && nass < 0.2f && bezirk != CityMap.D_DOWNTOWN && bezirk != CityMap.D_INDUSTRIAL && bezirk != CityMap.D_AIRPORT && hoehe < 0.4f) a.schleife(AudioSystem.GEGEND2, grillen, (bezirk == CityMap.D_SUBURB || bezirk == CityMap.D_RESIDENTIAL ? 0.3f : 0.6f) * daempf, 1, 0);
        else if (k != meer && amWasser > 0.05f) a.schleife(AudioSystem.GEGEND2, meer, 0.5f * amWasser * daempf, 1, 0);
        // Einzelne Tiere aus zufälliger Richtung
        boolean still = nass > 0.35f || nacht;
        if (auto && Math.abs(w.player.vehicle.speed) > 12) return;
        if (!still && (gruen || land || bezirk == CityMap.D_SUBURB || bezirk == CityMap.D_RESIDENTIAL) && hoehe < 0.5f && (vogelIn -= dt) <= 0) {
            vogelIn = (gruen ? 1.2f : 3.5f) + (gruen ? 3.5f : 8) * MathUtils.random();
            a.spiele(vogel, (0.35f + 0.5f * MathUtils.random()) * daempf, MathUtils.random(-0.8f, 0.8f), 0.85f + 0.4f * MathUtils.random(), 0);
        }
        // Steht eine echte Herde in der Nähe, kommen Muhen und Glocken von dort
        if (!nacht && (herdeIn -= dt) <= 0) {
            var kuh = ch.blockcity.npc.Tiere.get(w).naechsteKuh(p, 70);
            herdeIn = kuh == null ? 1 : 1 + 3 * MathUtils.random();
            if (kuh != null) {
                tierIn = 6;
                boolean ruft = MathUtils.randomBoolean(0.18f);
                stelle.set(kuh.x, c.boden(kuh.x, kuh.z) + 1, kuh.z);
                a.an(ruft ? muh : glocke, stelle, (ruft ? 1 : 0.7f) * daempf, 0.88f + 0.25f * MathUtils.random(), 0);
            }
        }
        if (land && !nacht && (tierIn -= dt) <= 0) {
            tierIn = 2.5f + 6 * MathUtils.random();
            boolean kuh = MathUtils.randomBoolean(0.16f);
            a.spiele(kuh ? muh : glocke, (0.3f + 0.5f * MathUtils.random()) * daempf, MathUtils.random(-0.8f, 0.8f), kuh ? 0.92f + 0.16f * MathUtils.random() : 0.85f + 0.35f * MathUtils.random(), 0);
        }
        if (!still && amWasser > 0.15f && (moeweIn -= dt) <= 0) { moeweIn = 5 + 11 * MathUtils.random(); a.spiele(moewe, (0.35f + 0.5f * MathUtils.random()) * daempf, MathUtils.random(-0.8f, 0.8f), 0.9f + 0.2f * MathUtils.random(), 0); }
        // Kirchenglocke viermal am Tag, hörbar wo Leute wohnen
        int jetzt = (int) zeit;
        if (jetzt != stunde) {
            if (stunde >= 0 && (jetzt == 7 || jetzt == 12 || jetzt == 18 || jetzt == 21) && !auto && (urban || land)) for (int i = 0; i < 4; i++) a.spaeter("kirche", 0.1f + 1.5f * i, 0.6f, 0.3f, 1);
            stunde = jetzt;
        }
    }
}
