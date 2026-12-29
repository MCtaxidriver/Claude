package ch.blockcity.netz;

import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.Player;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.input.TouchControls;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/** Was das Zusammenspielen rund macht: Autoschaden bei allen gleich, Aufhelfen, Plaudern, Antwortzeit, von selbst wieder verbinden und wer mir wehtun darf. */
public final class Gemeinsam {
    private static final Color GOLD = new Color(1, .85f, .3f, 1), GRUEN = new Color(.45f, 1, .55f, 1), ROT = new Color(1, .45f, .4f, 1), WEISS = new Color(1, 1, 1, 1);
    private static final int VERSUCHE = 10; private final GameWorld w; private final Netz n; private float zustandT, pingT, wieder; private int versuch; private String adresse; private boolean warAuf, gewollt;
    private final float[] auto = new float[32]; private float autoT; private int letzterZustand = -1; private final Vector3 v = new Vector3(); private TouchControls.TouchButton knopf;
    /** Plaudern: die letzten Zeilen, oben die älteste. */
    private static final class Zeile { String text; Color farbe; float zeit; } private final Array<Zeile> zeilen = new Array<>();
    Gemeinsam(GameWorld w, Netz n) { this.w = w; this.n = n; }

    // ---------------------------------------------------------------- Einstellungen, gelten auf diesem Gerät
    private static boolean lies(String k) { var p = Netz.prefs(); return p != null && p.getBoolean(k, false); }
    private static void setz(String k, boolean ja) { var p = Netz.prefs(); if (p != null) { p.putBoolean(k, ja); p.flush(); } }
    private static Boolean frieden, leihen;
    /** Freunde können mir nicht wehtun. */
    public static boolean frieden() { return frieden == null ? frieden = lies("frieden") : frieden; } public static void frieden(boolean ja) { frieden = ja; setz("frieden", ja); }
    /** Freunde dürfen mit meinen Autos fahren. */
    public static boolean leihen() { return leihen == null ? leihen = lies("leihen") : leihen; } public static void leihen(boolean ja) { leihen = ja; setz("leihen", ja); }

    // ---------------------------------------------------------------- Verbindung
    /** Ich gehe mit Absicht. Dann versuche ich es nicht wieder. */
    public void trennen() { gewollt = true; versuch = 0; adresse = null; if (Netz.leitung != null) Netz.leitung.schliessen(); }
    /** Reisst die Verbindung ab, probiere ich es zehnmal von selbst. */
    void leitung(float dt) {
        Leitung l = Netz.leitung; boolean auf = l.lage() == Leitung.OFFEN; if (auf) { if (versuch > 0) { w.toast("Wieder verbunden", 3, GRUEN); AudioSystem.play(w, "nachricht", .7f); } versuch = 0; warAuf = true; gewollt = false; if (!l.gastgeber() && l.adresse() != null) adresse = l.adresse().replaceFirst("^[a-z]+://", "").replaceFirst("/.*$", ""); if (l.gastgeber()) adresse = null; return; }
        if (gewollt || adresse == null || l.lage() == Leitung.SUCHT) { if (l.lage() == Leitung.ZU) warAuf = false; return; } if (warAuf && versuch == 0) { warAuf = false; versuch = 1; wieder = 1.5f; w.toast("Verbindung weg. Ich versuche es von selbst wieder.", 4, ROT); return; }
        if (versuch > 0 && (wieder -= dt) <= 0) { if (versuch > VERSUCHE) { versuch = 0; adresse = null; w.toast("Die Stadt ist nicht mehr da. Du spielst allein weiter.", 5, ROT); return; } versuch++; wieder = 4; l.beitreten(adresse); }
    }

    // ---------------------------------------------------------------- Senden
    void schritt(float dt) {
        Player p = w.player; Vehicle f = p.vehicle; if (f != null && !(f instanceof Geist) && f.maxHealth > 0) {
            int hp = MathUtils.clamp(Math.round(f.health / f.maxHealth * 100), 0, 100); Car c = f instanceof Car k ? k : null; int m = (f.exploded ? 1 : 0) | (c != null && c.sirenOn ? 2 : 0) | (c != null && c.hornTimer > 0 ? 4 : 0) | (w.controls.brake || w.controls.moveY < -.3f ? 8 : 0), z = hp << 4 | m; zustandT -= dt; if (z != letzterZustand && zustandT <= 0 || zustandT < -2) { zustandT = .12f; letzterZustand = z; n.sende("VS|" + hp + "|" + m); }
        } else letzterZustand = -1;
        if ((autoT -= dt) <= 0) { autoT = .1f; for (int i = 0; i < auto.length; i++) if (auto[i] > 0) { n.sende("VD|" + i + "|" + Math.round(auto[i] * 10) / 10f); auto[i] = 0; } }
        if ((pingT -= dt) <= 0) { pingT = 3; n.sende("PI|" + (System.currentTimeMillis() % 1000000)); }
        for (int i = zeilen.size - 1; i >= 0; i--) if ((zeilen.get(i).zeit -= dt) <= 0) zeilen.removeIndex(i);
        // Aufhelfen: Wer am Boden liegt, muss nicht ins Spital
        if (p.dead && !Raeuber.get(w).laeuft) { for (Mitspieler m : n.leute) if (m.hier(w) && !m.dead && m.pos.dst2(p.pos) < 45 * 45 && !p.wartetAufHilfe) { p.wartetAufHilfe = true; p.respawnTimer = Math.max(p.respawnTimer, 14); } } else p.wartetAufHilfe = false;
        if (!p.dead && p.vehicle == null) for (Mitspieler m : n.leute) if (m.dead && m.hier(w) && m.pos.dst2(p.pos) < 3.2f * 3.2f) { p.claimAction("AUFHELFEN"); if (w.controls.actionPressed) { w.controls.actionPressed = false; n.sende("AH|" + m.nr); p.punchTimer = .28f; w.toast("Du hilfst " + m.name + " auf", 3, GRUEN); } break; }
    }
    /** Ich habe das Auto eines Mitspielers getroffen. Rechnen muss er. */
    void autoTreffer(Mitspieler m, float menge) { auto[m.nr & 31] += menge; }

    // ---------------------------------------------------------------- Lesen
    void lies(Mitspieler m, String[] p) {
        switch (p[1]) {
            case "VS" -> { m.autoLeben = MathUtils.clamp(Integer.parseInt(p[2]), 0, 100) / 100f; m.autoMerker = Integer.parseInt(p[3]); }
            case "VD" -> { Vehicle f = w.player.vehicle; if (Integer.parseInt(p[2]) == n.ich && f != null && !(f instanceof Geist) && !w.player.dead && !frieden() && !n.truppe.beiMir(m)) { f.damage(MathUtils.clamp(Netz.f(p[3]), 0, 500), null); w.camera.shake(.12f); } }
            case "AH" -> { Player q = w.player; if (Integer.parseInt(p[2]) == n.ich && q.dead) { q.dead = false; q.health = q.maxHealth * .5f; q.knockdownTimer = 0; q.wartetAufHilfe = false; w.camera.snapTo(w); w.toast(m.name + " hat dir aufgeholfen", 4, m.farbe); AudioSystem.play(w, "erfolg", .6f); } }
            case "C" -> { String t = sauber(p[2]); if (!t.isEmpty()) { zeile(m.name + ": " + t, m.farbe); m.spruch = t; m.spruchZeit = 6; AudioSystem.play(w, "nachricht", .6f); } }
            case "PI" -> n.sende("PO|" + m.nr + "|" + p[2]);
            case "PO" -> { if (Integer.parseInt(p[2]) == n.ich) { long a = Long.parseLong(p[3]), b = System.currentTimeMillis() % 1000000; if (b < a) b += 1000000; int d = (int) Math.min(9999, b - a); m.ping = m.ping < 0 ? d : (m.ping * 3 + d) / 4; } }
            default -> { }
        }
    }

    // ---------------------------------------------------------------- Plaudern
    static String sauber(String s) { s = s.replace('|', ' ').replaceAll("[\\r\\n\\t]", " ").replaceAll("[^\\p{L}0-9 .,!?:;()'+*/=%-]", "").trim(); return s.length() > 60 ? s.substring(0, 60) : s; }
    private void zeile(String t, Color f) { Zeile z = new Zeile(); z.text = t.toUpperCase(java.util.Locale.ROOT); z.farbe = f; z.zeit = 12; zeilen.add(z); if (zeilen.size > 5) zeilen.removeIndex(0); }
    public void sage(String s) { String t = sauber(s); if (t.isEmpty() || !n.dabei()) return; n.sende("C|" + t); zeile("DU: " + t, WEISS); }
    public void schreiben() { Gdx.input.getTextInput(new Input.TextInputListener() { @Override public void input(String s) { Gdx.app.postRunnable(() -> sage(s)); } @Override public void canceled() { } }, ch.blockcity.ui.Sprache.t("Nachricht an alle"), "", ch.blockcity.ui.Sprache.t("Höchstens 60 Zeichen")); }

    // ---------------------------------------------------------------- Anzeige
    void knopf(TouchControls t) { knopf = t.addButton("chat", "CHAT", .52f, .905f, .042f, TouchControls.ALWAYS); knopf.visible = false; }
    void zeichne(Hud hud) {
        boolean da = n.dabei(); knopf.visible = da && !w.paused && !hud.hideHud; if (!da) { if (versuch > 0) balken(hud, "VERBINDE NEU, VERSUCH " + Math.max(1, versuch - 1) + " VON " + VERSUCHE, hud.W() / 2, hud.H() * .93f, ROT); return; } if (knopf.getippt && knopf.visible || Gdx.input.isKeyJustPressed(Input.Keys.ENTER) && !w.paused) schreiben(); if (w.paused || hud.hideHud) return;
        float W = hud.W(), H = hud.H(), h = hud.textHeight(.72f), y = H * .45f; for (int i = zeilen.size - 1; i >= 0; i--) { Zeile z = zeilen.get(i); float b = hud.textWidth(z.text, .72f), x = Math.max(hud.safeX(), 8 * hud.scale) + 62 * hud.scale; ch.blockcity.activities.PhoneApp.box(hud, x - h * .5f, y - h * 1.35f, b + h, h * 1.8f, 0, 0, 0, .5f * Math.min(1, z.zeit)); hud.drawText(z.text, x, y, .72f, z.farbe, 0); y += h * 2; }
        if (w.player.dead && w.player.wartetAufHilfe) balken(hud, "DEIN FREUND KANN DIR AUFHELFEN: " + MathUtils.ceil(w.player.respawnTimer) + " S", W / 2, H * .4f, GOLD);
        // Pfeil am Rand zu allen, die ich gerade nicht sehe
        var cam = w.camera.cam; int k = 0; for (Mitspieler m : n.leute) {
            if (!m.hier(w) || k > 5) continue; v.set(m.pos).add(0, 1.6f, 0); float weit = v.dst(w.player.pos); if (weit < 12) continue; float vx = v.x - cam.position.x, vy = v.y - cam.position.y, vz = v.z - cam.position.z, tief = vx * cam.direction.x + vy * cam.direction.y + vz * cam.direction.z; float qx = 0, qy = 0; boolean sicht = false; if (tief > .5f) { cam.project(v, 0, 0, W, H); qx = v.x; qy = v.y; sicht = qx > W * .04f && qx < W * .96f && qy > H * .04f && qy < H * .96f; } if (sicht) continue; k++;
            float seite = -vx * cam.direction.z + vz * cam.direction.x; boolean rechts = seite > 0; String t = m.name + " " + Math.round(weit) + " M"; float x = rechts ? W * .72f : Math.max(hud.safeX(), 8 * hud.scale) + 62 * hud.scale, ty = H * (.62f - k * .05f);
            hud.drawText((rechts ? "" : "< ") + t + (rechts ? " >" : ""), x, ty, .65f, m.farbe, rechts ? 2 : 0);
        }
    }
    private static void balken(Hud hud, String t, float x, float y, Color c) { float h = hud.textHeight(.85f), b = hud.textWidth(t, .85f); ch.blockcity.activities.PhoneApp.box(hud, x - b / 2 - h, y - h * 1.5f, b + 2 * h, h * 2.1f, .05f, .07f, .1f, .8f); hud.drawText(t, x, y, .85f, c, 1); }
    /** Balken unter dem Namen: grün Leben, orange das Auto. */
    static void leben(Hud hud, Mitspieler m, float x, float y, float gr) { float b = 46 * hud.scale * gr, h = 4 * hud.scale * gr, k = MathUtils.clamp(m.health / Math.max(1, m.maxHealth), 0, 1); hud.box(x - b / 2 - 1, y - 1, b + 2, h + 2, .05f, .07f, .1f, .8f); hud.box(x - b / 2, y, b * k, h, k < .35f ? 1 : .3f, k < .35f ? .3f : .9f, .35f, 1); if (m.geist != null) { y -= h + 3; hud.box(x - b / 2 - 1, y - 1, b + 2, h + 2, .05f, .07f, .1f, .8f); hud.box(x - b / 2, y, b * m.autoLeben, h, 1, .6f, .15f, 1); } }
}
