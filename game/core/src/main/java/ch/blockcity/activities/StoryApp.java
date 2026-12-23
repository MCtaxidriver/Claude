package ch.blockcity.activities;

import ch.blockcity.economy.MenuUi;
import ch.blockcity.missions.Mission;
import ch.blockcity.missions.MissionSystem;
import ch.blockcity.story.StoryHud;
import ch.blockcity.story.StoryMission;
import ch.blockcity.story.StorySystem;
import ch.blockcity.ui.Hud;

/** Handy-App STORY: Kapitel, Fortschritt und die Missionen der Geschichte. */
public class StoryApp extends PhoneApp {
    private static final int B_KAPITEL = 100, B_MISSION = 200, B_LOS = 1, B_VORNE = 2, B_AB = 3;
    private int kapitel = 1;
    private StoryMission wahl;

    @Override public String title() { return "STORY"; }

    @Override public void onOpen() {
        super.onOpen();
        StorySystem s = StorySystem.get(world);
        StoryMission m = s.laeuft() != null ? s.laeuft() : s.naechste();
        if (m == null) m = s.missionen.peek();
        wahl = m; kapitel = m.kapitel;
    }

    @Override protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        StorySystem s = StorySystem.get(world);
        if (wahl == null) onOpen();
        float zh = hud.textHeight(1f), oben = y + h - m * 0.6f;
        int fertig = s.anzahlFertig(), alle = s.missionen.size;
        hud.drawText("STORY", x + m, oben, 1f, GOLD, 0);
        hud.drawText(fertig + " / " + alle, x + w - m, oben, 0.85f, WHITE, 2);
        float bx = x + m + hud.textWidth("STORY", 1f) + m, bb = w - 2 * m - hud.textWidth("STORY", 1f) - hud.textWidth("00 / 00", 0.85f) - 2 * m;
        hud.box(bx, oben - zh * 0.8f, bb, zh * 0.55f, 0.2f, 0.23f, 0.3f, 1);
        hud.box(bx, oben - zh * 0.8f, bb * fertig / alle, zh * 0.55f, 1f, 0.75f, 0.2f, 1);

        // Kapitel als Reiter
        int n = StorySystem.KAPITEL.length;
        float ry = oben - zh * 3.1f, rb = (w - 2 * m - (n - 1) * m * 0.4f) / n, rh = zh * 1.8f;
        for (int k = 1; k <= n; k++) {
            float rx = x + m + (k - 1) * (rb + m * 0.4f);
            boolean an = k == kapitel, offen = offen(s, k);
            btn(hud, rx, ry, rb, rh, k + ". " + (offen ? StorySystem.KAPITEL[k - 1] : "?"), 0.7f, an ? 0.75f : 0.2f, an ? 0.5f : 0.23f, an ? 0.12f : 0.3f, B_KAPITEL + k);
        }

        // Links die Missionen, rechts die Beschreibung
        float lb = w * 0.42f, ly = ry - m * 0.6f, zeile = Math.min(zh * 2.3f, (ly - y - m) / 5.2f);
        int i = 0;
        for (int q = 0; q < alle; q++) {
            StoryMission a = s.missionen.get(q);
            if (a.kapitel != kapitel) continue;
            boolean offen = s.offen(a), da = s.fertig(a), an = a == wahl;
            float zy = ly - (i + 1) * zeile + zeile * 0.1f;
            hud.box(x + m, zy, lb - m, zeile * 0.88f, an ? 0.3f : 0.15f, an ? 0.35f : 0.17f, an ? 0.48f : 0.22f, 1);
            if (a.coup) hud.box(x + m, zy, m * 0.3f, zeile * 0.88f, 1f, 0.75f, 0.2f, 1);
            float mitte = zy + zeile * 0.44f + hud.textHeight(0.75f) / 2;
            fit(hud, offen ? a.title : "???", x + m * 1.6f, mitte, lb - m * 3.2f - hud.textWidth("OFFEN", 0.6f), 0.75f, offen ? WHITE : GRAY, 0);
            hud.drawText(da ? "OK" : offen ? "OFFEN" : "", x + lb - m * 0.4f, mitte, 0.6f, da ? GREEN : GOLD, 2);
            region(x + m, zy, lb - m, zeile * 0.88f, B_MISSION + q);
            i++;
        }

        StoryMission a = wahl;
        float dx = x + lb + m * 0.6f, db = x + w - m - dx, dy = ly - zeile * 0.05f;
        boolean offen = s.offen(a);
        float g = Math.min(h * 0.22f, db * 0.3f);
        if (offen) StoryHud.portraet(hud, a.von, dx, dy - g, g); else hud.box(dx, dy - g, g, g, 0.15f, 0.17f, 0.22f, 1);
        fit(hud, offen ? a.title : "Noch gesperrt", dx + g + m * 0.7f, dy, db - g - m * 0.7f, 0.9f, WHITE, 0);
        if (offen) {
            hud.drawText(a.von.name, dx + g + m * 0.7f, dy - zh * 1.5f, 0.85f, a.von.farbe, 0);
            hud.drawText(MenuUi.chf(s.fertig(a) ? a.reward / 4 : a.reward), dx + g + m * 0.7f, dy - zh * 2.8f, 0.85f, GREEN, 0);
        }
        float ty = dy - g - m * 0.6f, th = hud.textHeight(0.85f) * 1.45f;
        String[] t = StoryHud.umbruch(hud, offen ? s.fertig(a) ? a.successText : a.intro : "Spiel zuerst die Missionen davor.", db, 0.85f);
        for (int k = 0; k < t.length && k < 7; k++) hud.drawText(t[k], dx, ty - k * th, 0.95f, WHITE, 0);
        if (!offen) return;

        float kh = zh * 2.1f, ky = y + m * 0.9f;
        Mission lauft = MissionSystem.get(world).active;
        if (lauft == a) {
            fit(hud, "Läuft: " + a.objective, dx, ky + kh + zh * 1.4f, db, 0.7f, GOLD, 0);
            btn(hud, dx, ky, db, kh, "ABBRECHEN", 0.9f, 0.55f, 0.2f, 0.18f, B_AB);
        } else if (s.stand(a) > 0) {
            btn(hud, dx, ky, db * 0.58f, kh, "AB ZWISCHENSTAND", 0.8f, 0.2f, 0.55f, 0.3f, B_LOS);
            btn(hud, dx + db * 0.62f, ky, db * 0.38f, kh, "VON VORNE", 0.8f, 0.3f, 0.35f, 0.45f, B_VORNE);
        } else btn(hud, dx, ky, db, kh, s.fertig(a) ? "NOCHMAL SPIELEN" : "STARTEN", 1f, 0.2f, 0.55f, 0.3f, B_VORNE);
    }

    private static boolean offen(StorySystem s, int k) { for (StoryMission m : s.missionen) if (m.kapitel == k) return s.offen(m); return false; }

    @Override protected void press(int id) {
        StorySystem s = StorySystem.get(world);
        if (id >= B_MISSION) { wahl = s.missionen.get(id - B_MISSION); return; }
        if (id > B_KAPITEL) {
            kapitel = id - B_KAPITEL;
            wahl = null;
            for (StoryMission m : s.missionen) if (m.kapitel == kapitel && (wahl == null || m == s.naechste())) wahl = m;
            return;
        }
        if (id == B_AB) { MissionSystem.get(world).cancelActive(); return; }
        Mission lauft = MissionSystem.get(world).active;
        if (lauft != null) { say("Beende zuerst: " + lauft.title, 3f); return; }
        if (world.wantedLevel > 0) { say("Zu heiss! Häng erst die Polizei ab.", 3f); return; }
        closePhone.run();
        s.starte(wahl, id == B_VORNE);
    }
}
