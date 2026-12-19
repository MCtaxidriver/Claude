package ch.blockcity.activities;

import ch.blockcity.missions.AppJob;
import ch.blockcity.missions.Mission;
import ch.blockcity.missions.MissionGen;
import ch.blockcity.missions.MissionSystem;
import ch.blockcity.nav.Navigator;
import ch.blockcity.ui.Hud;

import java.util.Random;

/** Handy-App MISSIONEN: drei zufaellige, mittelgrosse Auftraege. Die einzige Stelle fuer Missionen im Spiel. */
public class MissionenApp extends PhoneApp {
    /** Erledigte Auftraege (gespeichert in SaveSystem). */
    public static int done;
    /** Neue Angebote noetig (nach Ende eines Auftrags). */
    public static boolean dirty = true;

    private final MissionGen.Offer[] offers = new MissionGen.Offer[3];
    private final String[] payStr = {"", "", ""};
    private final String[] line2 = new String[3], d1 = new String[3], d2 = new String[3];
    private boolean wrapped;
    private final Random master = new Random();
    private float lastRefresh = -1000f;
    private String doneStr = "", refreshStr = "NEUE ANGEBOTE";
    private int doneShown = -1, refreshShown = -2;

    @Override public String title() { return "MISSIONEN"; }

    @Override public void onOpen() { super.onOpen(); }

    /** Debug: Angebote neu erzeugen (Seed fest). */
    public void debugRegen(ch.blockcity.GameWorld gw, long seed) { world = gw; master.setSeed(seed); regen(); }
    public MissionGen.Offer offer(int i) { return offers[i]; }

    private void regen() {
        dirty = false; wrapped = false;
        int used = 0; // Bitmaske: jedes Angebot einer Runde hat eine andere Vorlage
        for (int i = 0; i < 3; i++) {
            MissionGen.Offer o = MissionGen.makeAny(world, master, done, used);
            offers[i] = o;
            if (o == null) { line2[i] = ""; continue; }
            used |= 1 << o.template;
            StringBuilder b = new StringBuilder(48);
            b.append(MissionGen.KIND[o.template]).append("   ").append(MissionGen.fmtDist(o.dist));
            payStr[i] = "+ CHF " + o.reward;
            if (o.limit > 0) b.append("   ZEIT ").append(Mission.fmtTime(o.limit));
            if (o.meta != null) b.append("   ").append(o.meta.toUpperCase());
            line2[i] = b.toString();
        }
    }

    /** Zeilenumbruch der Beschreibung auf hoechstens zwei Zeilen (Text wird zur Not gekuerzt). */
    private void wrap(Hud hud, float mw) {
        wrapped = true;
        for (int i = 0; i < 3; i++) {
            d2[i] = null;
            if (offers[i] == null) { d1[i] = ""; continue; }
            String s = up(offers[i].desc);
            if (hud.textWidth(s, 0.6f) <= mw) { d1[i] = s; continue; }
            int cut = -1;
            for (int k = 0; k < s.length(); k++) if (s.charAt(k) == ' ') { if (hud.textWidth(s.substring(0, k), 0.6f) > mw) break; cut = k; }
            if (cut < 0) { d1[i] = s; continue; }
            d1[i] = s.substring(0, cut); d2[i] = s.substring(cut + 1);
            while (d2[i].length() > 3 && hud.textWidth(d2[i], 0.6f) > mw) d2[i] = d2[i].substring(0, d2[i].length() - 1);
        }
    }

    private static String up(String s) { return s.toUpperCase(); }

    @Override
    protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        MissionSystem ms = MissionSystem.get(world);
        if (dirty || offers[0] == null && offers[1] == null && offers[2] == null) regen();
        if (done != doneShown) { doneShown = done; doneStr = "ERLEDIGT: " + done; }
        hud.drawText("MISSIONEN", x + m, y + h - m * 0.5f, 1f, GOLD, 0);
        hud.drawText(doneStr, x + w - m, y + h - m * 0.5f, 0.7f, GREEN, 2);
        float top = y + h - m * 0.5f - hud.textHeight(1f) - m * 0.6f;
        float botH = hud.textHeight(1f) * 2.4f;
        float bot = y + m * 0.4f + botH + m * 0.5f;
        Mission act = ms == null ? null : ms.active;
        if (act != null) {
            hud.box(x + m, bot, w - 2 * m, top - bot, 0.18f, 0.22f, 0.3f, 1f);
            float tx = x + m * 1.6f, mw = w - 3.2f * m, ty = top - m * 0.6f;
            fit(hud, act.title, tx, ty, mw, 0.95f, GOLD, 0);
            fit(hud, act.objective == null ? "" : act.objective, tx, ty - hud.textHeight(1f) * 1.8f, mw, 0.75f, WHITE, 0);
            if (act.timer >= 0) { sb.setLength(0); sb.append("ZEIT ").append(Mission.fmtTime(act.timer)); hud.drawText(sb.toString(), tx, ty - hud.textHeight(1f) * 3.4f, 0.75f, GRAY, 0); }
            sb.setLength(0); sb.append("BELOHNUNG CHF ").append(act.reward);
            hud.drawText(sb.toString(), tx, ty - hud.textHeight(1f) * 5f, 0.75f, GREEN, 0);
            btn(hud, x + m, y + m * 0.4f, w - 2 * m, botH, "ABBRECHEN", 0.9f, 0.6f, 0.2f, 0.2f, 20);
            return;
        }
        float gap = m * 0.4f, ch = (top - bot - gap * 2) / 3f, bw = w * 0.22f;
        for (int i = 0; i < 3; i++) {
            MissionGen.Offer o = offers[i];
            float ry = top - (i + 1) * ch - i * gap;
            hud.box(x + m, ry, w - 2 * m, ch, 0.18f, 0.22f, 0.3f, 1f);
            if (o == null) continue;
            float tx = x + m * 1.6f, mw = w - 2 * m - bw - m * 3.2f;
            if (!wrapped) wrap(hud, mw);
            fit(hud, up(o.title), tx, ry + ch - ch * 0.08f, mw, 0.85f, GOLD, 0);
            hud.drawText(d1[i], tx, ry + ch * 0.68f, 0.6f, WHITE, 0);
            if (d2[i] != null) hud.drawText(d2[i], tx, ry + ch * 0.5f, 0.6f, WHITE, 0);
            fit(hud, line2[i], tx, ry + ch * 0.27f, mw, 0.6f, GRAY, 0);
            float sz = hud.textHeight(0.8f), sx = x + w - m * 1.5f - bw - m * 0.8f - 5 * (sz + 3);
            for (int k = 0; k < 5; k++) hud.box(sx + k * (sz + 3), ry + ch * 0.5f, sz, sz, k < o.stars ? 1f : 0.3f, k < o.stars ? 0.8f : 0.3f, k < o.stars ? 0.2f : 0.35f, 1f);
            hud.drawText(payStr[i], sx + 5 * (sz + 3), ry + ch * 0.38f, 0.9f, GREEN, 2); // Belohnung gut sichtbar
            float bh = ch * 0.62f;
            btn(hud, x + w - m * 1.5f - bw, ry + (ch - bh) / 2, bw, bh, "ANNEHMEN", 0.7f, 0.2f, 0.55f, 0.3f, 10 + i);
        }
        int left = (int) Math.ceil(60f - (world.time - lastRefresh));
        if (left != refreshShown) { refreshShown = left; refreshStr = left > 0 ? "NEUE ANGEBOTE IN " + left + " S" : "NEUE ANGEBOTE"; }
        btn(hud, x + m, y + m * 0.4f, w - 2 * m, botH, refreshStr, 0.85f, left > 0 ? 0.3f : 0.2f, left > 0 ? 0.32f : 0.4f, left > 0 ? 0.38f : 0.65f, 30);
    }

    @Override
    protected void press(int id) {
        MissionSystem ms = MissionSystem.get(world);
        if (ms == null) return;
        if (id == 20) { ms.cancelActive(); dirty = true; return; }
        if (id == 30) {
            if (world.time - lastRefresh < 60f) { say("NOCH KURZ WARTEN", 1.5f); return; }
            lastRefresh = world.time; regen(); return;
        }
        if (id >= 10 && id < 13 && offers[id - 10] != null) {
            if (ms.active != null) { say("SCHON EIN AUFTRAG AKTIV", 2f); return; }
            if (world.player.dead) return;
            accept(ms, offers[id - 10]);
        }
    }

    /** Startet den Auftrag, setzt das GPS-Ziel und schliesst das Handy. */
    public void accept(MissionSystem ms, MissionGen.Offer o) {
        world = ms.world;
        Navigator nav = Navigator.get(world);
        if (nav != null) nav.clearWaypoint();
        ms.begin(new AppJob(o));
        if (nav != null) nav.refresh(world);
        world.toast("Auftrag angenommen: " + o.title, 3f);
        if (closePhone != null) closePhone.run();
    }
}
