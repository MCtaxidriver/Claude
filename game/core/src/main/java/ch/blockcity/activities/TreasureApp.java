package ch.blockcity.activities;

import ch.blockcity.nav.Navigator;
import ch.blockcity.ui.Hud;
import ch.blockcity.world.Landmarks;

/** Handy-App SCHATZSUCHE: Fortschritt der Geldkoffer, Heiss/Kalt-Hinweis und GPS-Hinweis. */
public class TreasureApp extends PhoneApp {
    private static final int HINT = 1, COST = 200;

    @Override public String title() { return "SCHATZSUCHE"; }

    private int nearest(Landmarks lm) {
        float px = world.player.pos.x, pz = world.player.pos.z, best = Float.MAX_VALUE; int bi = -1;
        for (int i = 0; i < Landmarks.KOFFER; i++) {
            if (!lm.kofferAvail(i)) continue;
            float dx = lm.kx[i] - px, dz = lm.kz[i] - pz, d = dx * dx + dz * dz;
            if (d < best) { best = d; bi = i; }
        }
        return bi;
    }

    @Override
    protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        Landmarks lm = Landmarks.get(world);
        hud.drawText("SCHATZSUCHE", x + m, y + h - m * 0.5f, 1f, GOLD, 0);
        if (lm == null) return;
        float ly = y + h - m * 0.5f - hud.textHeight(1f) * 1.8f, step = hud.textHeight(0.85f) * 1.9f;
        sb.setLength(0); sb.append("Geldkoffer gefunden ").append(lm.kfound).append('/').append(lm.kofferTotal());
        hud.drawText(sb.toString(), x + m, ly, 0.85f, WHITE, 0);
        sb.setLength(0); sb.append("Gefunden: CHF ").append(lm.kofferValueFound());
        hud.drawText(sb.toString(), x + m, ly - step, 0.75f, GREEN, 0);
        int n = nearest(lm);
        if (n < 0) {
            hud.drawText("Alle Koffer gefunden!", x + m, ly - step * 2, 0.8f, GOLD, 0);
            return;
        }
        float dx = lm.kx[n] - world.player.pos.x, dz = lm.kz[n] - world.player.pos.z;
        int d = (int) Math.sqrt(dx * dx + dz * dz);
        String t = d < 60 ? "Sehr heiss! " : d < 250 ? "Warm " : "Kalt ";
        sb.setLength(0); sb.append(t).append(d).append(" m");
        hud.drawText(sb.toString(), x + m, ly - step * 2, 0.9f, d < 60 ? RED : d < 250 ? GOLD : GRAY, 0);
        hud.drawText("Nächster Koffer wird im GPS markiert", x + m, ly - step * 3, 0.5f, GRAY, 0);
        float bh = Math.min(hud.textHeight(1f) * 3f, (ly - step * 3 - y - m * 3f));
        btn(hud, x + m, y + m * 1.5f, w - 2 * m, bh, "HINWEIS (CHF " + COST + ")", 0.8f, 0.15f, 0.5f, 0.3f, HINT);
    }

    @Override
    protected void press(int id) {
        if (id != HINT) return;
        Landmarks lm = Landmarks.get(world);
        Navigator nav = Navigator.get(world);
        if (lm == null || nav == null) return;
        int n = nearest(lm);
        if (n < 0) { say("Alles gefunden", 2f); return; }
        if (world.money < COST) { say("Zu wenig Geld", 2f); return; }
        world.money -= COST;
        nav.setWaypoint(lm.kx[n], lm.kz[n], "Geldkoffer");
        say("GPS gesetzt", 2f);
    }
}
