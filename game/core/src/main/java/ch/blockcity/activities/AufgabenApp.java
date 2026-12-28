package ch.blockcity.activities;

import ch.blockcity.minigames.Minigames;
import ch.blockcity.missions.Berufe;
import ch.blockcity.missions.MissionSystem;
import ch.blockcity.story.StoryMission;
import ch.blockcity.story.StorySystem;
import ch.blockcity.ui.Hud;
import ch.blockcity.ui.Icons;
import com.badlogic.gdx.utils.Array;

/** App AUFGABEN: oben die drei Geschichten mit der nächsten Mission, unten sechs Jobs. Ein Tipp und es geht los. */
public final class AufgabenApp extends PhoneApp {
    private static final String[] REIHE = {"NADIA", "AGENT 0,7", "TYRANNEN", "EINSÄTZE"}, ALT = {"STORY", "AGENT", "TYRANNEN", "EINSÄTZE"}; private static final int[] BILD = {Icons.STORY, Icons.AGENT, Icons.AIM, Icons.EINSATZ}, FARBE = {0x8c2659, 0x2a2e3a, 0x7a3a14, 0x1a5c76};
    @Override public String title() { return "AUFGABEN"; }
    @Override public boolean gross() { return true; }
    @Override public void onOpen() { super.onOpen(); Berufe.neuLaden(); }
    private Array<StoryMission> liste(int i) { StorySystem s = StorySystem.get(world); if (i < 2) return i == 0 ? s.missionen : s.agenten; Array<StoryMission> a = new Array<>(); for (StoryMission m : s.einsaetze) if (!ch.blockcity.story.Coup.IDS.contains(m.id) && ch.blockcity.agent.TyrannenApp.IDS.contains(m.id) == (i == 2)) a.add(m); return a; }
    private StoryMission naechste(int i) { StorySystem s = StorySystem.get(world); if (i == 0) return s.naechste(); for (StoryMission m : liste(i)) if (!s.fertig(m) && s.agentOffen(m)) return m; return null; }
    private static float k(int f, int s) { return (f >> s & 255) / 255f; }
    @Override protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        float t1 = hud.textHeight(.95f), t2 = hud.textHeight(.7f); m = Math.max(m, hud.textHeight(.8f)); x += m * .7f; w -= m * 1.4f; y += m * .5f; h -= m; StorySystem s = StorySystem.get(world); MissionSystem ms = MissionSystem.get(world); float o = y + h; if (ms.active != null) { box(hud, x, o - m * 2.8f, w, m * 2.8f, .3f, .24f, .08f, 1); fit(hud, "LÄUFT: " + ms.active.title.toUpperCase(java.util.Locale.ROOT), x + m * .6f, o - m * .8f, w * .66f, 1, GOLD, 0); btn(hud, x + w * .72f, o - m * 2.5f, w * .27f, m * 2.2f, "ABBRECHEN", .9f, .55f, .2f, .2f, 1); o -= m * 3.4f; }
        float g = m * .6f, kw = (w - 2 * g) / 3, kh = (o - y - g) * .47f; float kv = (w - 3 * g) / 4; for (int i = 0; i < 4; i++) { float kx = x + i * (kv + g); StoryMission n = naechste(i); Array<StoryMission> l = liste(i); int da = 0; for (StoryMission q : l) if (s.fertig(q)) da++; box(hud, kx, o - kh, kv, kh, .14f, .18f, .27f, 1); float ic = kh * .34f; box(hud, kx + g, o - g - ic, ic, ic, k(FARBE[i], 16), k(FARBE[i], 8), k(FARBE[i], 0), 1); float tx = kx + ic + g * 1.7f, tb = kv - ic - g * 2.4f; fit(hud, REIHE[i], tx, o - g, tb, .95f, GOLD, 0); fit(hud, da + " VON " + l.size, tx, o - g - t1 * 1.45f, tb, .7f, GRAY, 0); String[] zt = ch.blockcity.story.StoryHud.umbruch(hud, n == null ? "ALLES GESCHAFFT" : n.title.toUpperCase(java.util.Locale.ROOT), kv - 2 * g, .85f); for (int z = 0; z < zt.length && z < 2; z++) hud.drawText(zt[z], kx + g, o - g - ic - m * .5f - z * hud.textHeight(.85f) * 1.35f, .85f, WHITE, 0); float bh = m * 2.7f; if (n != null) btn(hud, kx + g, o - kh + g, kv * .62f, bh, "STARTEN", 1, .16f, .56f, .3f, 10 + i); btn(hud, kx + g + kv * .65f, o - kh + g, kv * .35f - 2 * g, bh, "ALLE", .85f, .2f, .27f, .4f, 20 + i); }
        o -= kh + g; int sp = 3; float jh = (o - y - g) / 2; for (int i = 0; i < Berufe.GRUPPE.length; i++) { float kx = x + i % sp * (kw + g), ky = o - (i / sp + 1) * jh - (i / sp) * g; int f = Berufe.GRUPPE_FARBE[i]; box(hud, kx, ky, kw, jh, .14f, .18f, .27f, 1); float ic = Math.min(jh - 2 * g, kw * .26f); box(hud, kx + g, ky + jh - g - ic, ic, ic, k(f, 16), k(f, 8), k(f, 0), 1); float tx = kx + ic + g * 1.8f, tb = kw - ic - g * 2.6f; fit(hud, Berufe.GRUPPE[i], tx, ky + jh - g * .8f, tb, .95f, WHITE, 0); int b = Berufe.MITGLIED[i][0]; fit(hud, Berufe.GRUPPE_TEXT[i], tx, ky + jh - g * .8f - t1 * 1.4f, tb, .7f, GRAY, 0); int st = Berufe.stufe(b); if (st > 0) fit(hud, Berufe.STUFE[st] + ", LOHN +" + st * 10 + " %", kx + g, ky + g + m * .7f, ic, .5f, GOLD, 0); btn(hud, tx, ky + g * .8f, tb, Math.min(m * 2.5f, Math.max(jh * .3f, jh - g * 2.2f - t1 * 1.4f - t2)), "LOS", .95f, .16f, .5f, .3f, 30 + i); }
        hud.batch.flush(); Icons.start(hud); float o2 = o + kh + g; for (int i = 0; i < 4; i++) { float ic = kh * .34f; Icons.draw(hud.shapes, BILD[i], x + i * ((w - 3 * g) / 4 + g) + g + ic / 2, o2 - g - ic / 2, ic * .9f); } for (int i = 0; i < Berufe.GRUPPE.length; i++) { float ic = Math.min(jh - 2 * g, kw * .26f), kx = x + i % sp * (kw + g), ky = o - (i / sp + 1) * jh - (i / sp) * g; Icons.draw(hud.shapes, Berufe.ICON[Berufe.MITGLIED[i][0]], kx + g + ic / 2, ky + jh - g - ic / 2, ic * .85f); } Icons.ende(hud);
    }
    @Override protected void press(int id) {
        MissionSystem ms = MissionSystem.get(world); if (ms == null || world.player.dead) return; if (id == 1) { ms.cancelActive(); return; } if (id >= 20 && id < 24) { PhoneHud.oeffneAus(ALT[id - 20], title()); return; }
        if (ms.active != null) { say("BRICH ZUERST AB, WAS GERADE LÄUFT", 2.5f); return; } if (Minigames.get(world).isBusy()) { say("ES LÄUFT SCHON ETWAS", 2.5f); return; } if (world.city.fremd != null) { say("HIER OBEN GIBT ES KEINE ARBEIT", 2.5f); return; } if (world.wantedLevel > 0) { say("HÄNG ZUERST DIE POLIZEI AB", 2.5f); return; }
        if (id < 14) { StoryMission m = naechste(id - 10); if (m == null) return; closePhone.run(); StorySystem.get(world).starte(m, false); } else { closePhone.run(); Berufe.starteGruppe(world, id - 30); }
    }
}
