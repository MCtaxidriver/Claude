package ch.blockcity.agent;

import ch.blockcity.activities.PhoneApp;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.missions.MissionSystem;
import ch.blockcity.story.StoryHud;
import ch.blockcity.story.StoryMission;
import ch.blockcity.story.StorySystem;
import ch.blockcity.ui.Hud;

/** Handy-App AGENT: die Akten vom Amt als Baum. Grün ist erledigt, Gold ist offen, Grau ist noch geheim. */
public class AgentApp extends PhoneApp {
    /** Welcher Baum gezeigt wird. Die App EINSÄTZE überschreibt das. */
    protected com.badlogic.gdx.utils.Array<StoryMission> liste() { return StorySystem.get(world).agenten; }
    protected String kopf() { return "FALL NULLKOMMASIEBEN"; }
    protected String zaehl() { return "AKTEN"; }
    protected boolean ruf() { return true; }
    private static final int B_LOS = 1, B_VORNE = 2, B_AB = 3, B_WAGEN = 4, B_AKTE = 100; private StoryMission wahl;
    @Override public String title() { return "AGENT"; }
    @Override public boolean gross() { return true; }
    @Override public void onOpen() { super.onOpen(); StorySystem s = StorySystem.get(world); wahl = null; for (StoryMission m : liste()) if (s.laeuft() == m || wahl == null && !s.fertig(m) && s.agentOffen(m)) wahl = m; if (wahl == null) wahl = liste().peek(); }
    @Override protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        StorySystem s = StorySystem.get(world); if (wahl == null) onOpen(); m = Math.max(m, hud.textHeight(.7f) * 1.12f); x += m; w -= 2 * m; y += m; h -= m * 1.6f; int fertig = 0; for (StoryMission a : liste()) if (s.fertig(a)) fertig++;
        fit(hud, kopf(), x, y + h, w * .5f, 1.1f, GOLD, 0); fit(hud, fertig + " VON " + liste().size + " " + zaehl(), x + w * .66f, y + h - m * .2f, w * .2f, .8f, WHITE, 2);
        Agentur ag = Agentur.get(world); if (ruf()) btn(hud, x + w * .7f, y + h - m * 2.4f, w * .3f, m * 2.7f, ag.habeWagen() ? ag.warten() > 0 ? "WAGEN IN " + ag.warten() + " S" : "WAGEN RUFEN" : "WAGEN GESPERRT", .8f, ag.habeWagen() ? .15f : .2f, ag.habeWagen() ? .5f : .22f, ag.habeWagen() ? .5f : .26f, B_WAGEN);
        // Baum: zuerst die Linien, dann die Akten
        float tief = 99, hoch = -99, spalten = 4; for (StoryMission a : liste()) { tief = Math.min(tief, a.by); hoch = Math.max(hoch, a.by); spalten = Math.max(spalten, a.bx + 1); } if (hoch - tief < 2) { float q = 1 - (hoch - tief) / 2; tief -= q; hoch += q; } float reihen = hoch - tief + 1, bh = h * (reihen > 3 ? .56f : .5f), by = y + h - m * 3.4f - bh, sw = w / spalten, kw = sw * .84f, kh = Math.min(bh / reihen * .74f, m * 5);
        for (StoryMission a : liste()) for (String v : a.vor) { StoryMission q = s.agent(v); boolean da = s.fertig(q); float x0 = x + q.bx * sw + kw, y0 = by + (q.by - tief + .5f) * bh / reihen, x1 = x + a.bx * sw, y1 = by + (a.by - tief + .5f) * bh / reihen, mx = x1 - (sw - kw) * .5f, d = m * .24f; float r = da ? .35f : .3f, g = da ? .75f : .34f, b = da ? .45f : .42f; box(hud, x0, y0 - d / 2, mx - x0 + d / 2, d, r, g, b, 1); if (y0 != y1) box(hud, mx - d / 2, Math.min(y0, y1), d, Math.abs(y1 - y0), r, g, b, 1); box(hud, mx, y1 - d / 2, x1 - mx, d, r, g, b, 1); }
        for (int i = 0; i < liste().size; i++) {
            StoryMission a = liste().get(i); boolean da = s.fertig(a), offen = s.agentOffen(a), an = a == wahl; float ax = x + a.bx * sw, ay = by + (a.by - tief + .5f) * bh / reihen - kh / 2; if (an) box(hud, ax - m * .3f, ay - m * .3f, kw + m * .6f, kh + m * .6f, 1, 1, 1, 1);
            box(hud, ax, ay, kw, kh, da ? .13f : offen ? .5f : .16f, da ? .42f : offen ? .33f : .18f, da ? .27f : offen ? .08f : .23f, 1); float t = 0; String[] z = StoryHud.umbruch(hud, offen || da ? a.title : "GEHEIM", kw - m, .75f); float zh = hud.textHeight(.75f) * 1.35f; t = ay + kh / 2 + z.length * zh / 2 - zh * .12f; for (int k = 0; k < z.length && k < 3; k++) hud.drawText(z[k], ax + kw / 2, t - k * zh, .75f, offen || da ? WHITE : GRAY, 1);
            region(ax, ay, kw, kh, B_AKTE + i);
        }
        // Akte
        StoryMission a = wahl; float dh = by - y - m * .6f; box(hud, x, y, w, dh, .16f, .21f, .29f, 1); boolean offen = s.agentOffen(a) || s.fertig(a); float g = dh - m * 1.2f; if (offen) StoryHud.portraet(hud, a.von, x + m * .6f, y + m * .6f, g); else box(hud, x + m * .6f, y + m * .6f, g, g, .1f, .12f, .16f, 1);
        float tx = x + g + m * 1.4f, tb = w * .7f - g - m * 2, ty = y + dh - m * .7f; fit(hud, offen ? a.title : "Das ist noch geheim", tx, ty, tb, 1, offen ? GOLD : GRAY, 0); String[] t = StoryHud.umbruch(hud, offen ? s.fertig(a) ? a.successText : a.intro : "Schliess zuerst ab, was im Baum davor kommt.", tb, .8f); for (int k = 0; k < t.length && k < 5; k++) hud.drawText(t[k], tx, ty - m * 1.9f - k * hud.textHeight(.8f) * 1.45f, .8f, WHITE, 0);
        if (!offen) return; float kx = x + w * .72f, kb = w * .26f, k2 = Math.min(m * 3.4f, dh * .34f); hud.drawText(MenuUi.chf(s.fertig(a) ? a.reward / 4 : a.reward), x + w - m, ty, .9f, GREEN, 2);
        if (MissionSystem.get(world).active == a) btn(hud, kx, y + m * .6f, kb, k2, "ABBRECHEN", .9f, .55f, .2f, .18f, B_AB); else { btn(hud, kx, y + m * .6f, kb, k2, s.fertig(a) ? "NOCHMAL" : s.stand(a) > 0 ? "VON VORNE" : "STARTEN", .9f, .2f, .55f, .3f, B_VORNE); if (s.stand(a) > 0) btn(hud, kx, y + m + k2, kb, k2, "ZWISCHENSTAND", .85f, .2f, .45f, .55f, B_LOS); }
    }
    @Override protected void press(int id) {
        StorySystem s = StorySystem.get(world); if (id >= B_AKTE) { wahl = liste().get(id - B_AKTE); return; } if (id == B_WAGEN) { say(Agentur.get(world).rufen(), 3); return; } if (id == B_AB) { MissionSystem.get(world).cancelActive(); return; }
        if (MissionSystem.get(world).active != null) { say("BEENDE ZUERST: " + MissionSystem.get(world).active.title, 3); return; } if (world.wantedLevel > 0) { say("ZU HEISS! HÄNG ERST DIE POLIZEI AB", 3); return; } closePhone.run(); s.starte(wahl, id == B_VORNE);
    }
}
