package ch.blockcity.story;

import ch.blockcity.GameScreen;
import ch.blockcity.GameWorld;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.innen.InnenSystem;
import ch.blockcity.input.TouchControls;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.graphics.Color;

/** Gesprächsfeld mit Porträt, Knackspiele und Fotoblitz. */
public final class StoryHud implements Hud.Overlay {
    private final TouchControls touch;
    private final StorySystem sys;
    private final Color c = new Color();
    private final TouchControls.MenuTouchHandler knackHand;
    private String umbruchVon;
    private String[] zeilen;
    private float umbruchBreite;

    private StoryHud(GameScreen s) {
        touch = s.touch; sys = StorySystem.get(s.world);
        knackHand = (x, y) -> sys.knacken != null && sys.knacken.tippen(s.world, x, y);
    }

    public static void install(GameScreen s) { s.hud.overlays.add(new StoryHud(s)); }

    @Override public void draw(GameWorld w, Hud hud) {
        touch.redeHitW = 0;
        if (touch.redeTap) { touch.redeTap = false; sys.weiter(); }
        Knacken k = sys.knacken;
        if (k == null || w.paused) { if (touch.menuHandler == knackHand) touch.menuHandler = null; }
        else if (touch.menuHandler == null) { touch.menuHandler = knackHand; touch.loslassen(); }
        if (sys.blitz > 0) { hud.begin(); hud.box(0, 0, hud.W(), hud.H(), 1, 1, 1, sys.blitz * 0.9f); }
        if (k != null) { hud.begin(); k.draw(hud); return; }
        if (sys.saetze.size == 0 || MenuUi.isOpen() || w.paused || hud.hideHud || w.player.dead) return;
        StorySystem.Satz satz = sys.saetze.first();
        hud.begin();
        float s = hud.scale, W = hud.W(), H = hud.H(), g = H * 0.15f, pad = 6 * s;
        float links = hud.safeX() + H * (w.player.vehicle != null ? 0.6f : 0.44f), rechts = W - hud.safeX() - H * (w.player.vehicle != null ? 0.45f : 0.49f);
        float b = Math.min(rechts - links, H * 1.05f), x = (links + rechts - b) / 2;
        float y = H * 0.02f;
        InnenSystem in = InnenSystem.get(w);
        if (in != null && in.titel != null) y = H * 0.27f + 8 * s;
        float tb = b - g - 3 * pad;
        if (satz.text != umbruchVon || tb != umbruchBreite) { zeilen = umbruch(hud, satz.text, tb, 0.75f); umbruchVon = satz.text; umbruchBreite = tb; }
        float zh = hud.textHeight(0.75f) * 1.4f, nh = hud.textHeight(0.75f) * 1.5f;
        float h = Math.max(g + 2 * pad, nh + zeilen.length * zh + 2 * pad);
        hud.box(x, y, b, h, .05f, .07f, .1f, .8f);
        hud.box(x, y, 3 * s, h, satz.wer.farbe.r, satz.wer.farbe.g, satz.wer.farbe.b, 1);
        portraet(hud, satz.wer, x + pad + 2 * s, y + h - g - pad, g);
        float tx = x + g + 2 * pad + 2 * s, ty = y + h - pad;
        hud.drawText(satz.wer.name, tx, ty, 0.75f, satz.wer.farbe, 0);
        for (int i = 0; i < zeilen.length; i++) hud.drawText(zeilen[i], tx, ty - nh - i * zh, 0.75f, c.set(1, 1, 1, 1), 0);
        // Restzeit als feiner Strich, antippen geht weiter
        hud.box(x, y, b * Math.max(0, 1 - sys.satzZeit / satz.dauer), 1.5f * s, 1, 1, 1, 0.35f);
        touch.redeHitX = x; touch.redeHitY = y; touch.redeHitW = b; touch.redeHitH = h;
    }

    public static String[] umbruch(Hud hud, String t, float breite, float mul) {
        t = ch.blockcity.ui.Sprache.t(t);
        com.badlogic.gdx.utils.Array<String> a = new com.badlogic.gdx.utils.Array<>(String.class);
        String zeile = "";
        for (String wort : t.split(" ")) {
            String neu = zeile.isEmpty() ? wort : zeile + " " + wort;
            if (!zeile.isEmpty() && hud.rohBreite(neu, mul) > breite) { a.add(zeile); zeile = wort; } else zeile = neu;
        }
        a.add(zeile);
        return ch.blockcity.ui.Sprache.fertig(a.toArray());
    }

    /** Klotziges Gesicht aus Rechtecken, passend zur Figur. */
    public static void portraet(Hud hud, Person p, float x, float y, float g) {
        hud.box(x, y, g, g, p.farbe.r * 0.35f, p.farbe.g * 0.35f, p.farbe.b * 0.35f, 1);
        teil(hud, x, y, g, 0.14f, 0, 0.72f, 0.24f, p.hemd, 1);
        teil(hud, x, y, g, 0.4f, 0.18f, 0.2f, 0.12f, p.haut, 0.85f);
        if (p.frau) teil(hud, x, y, g, 0.2f, 0.2f, 0.6f, 0.68f, p.haar, 0.85f);
        teil(hud, x, y, g, 0.26f, 0.28f, 0.48f, 0.52f, p.haut, 1);
        if (p.haarart != ch.blockcity.entity.HumanLook.BALD) { teil(hud, x, y, g, 0.23f, 0.72f, 0.54f, 0.16f, p.haar, 1); if (p.frau) teil(hud, x, y, g, 0.23f, 0.5f, 0.07f, 0.3f, p.haar, 1); }
        if (p.haarart == ch.blockcity.entity.HumanLook.CAP) { teil(hud, x, y, g, 0.22f, 0.7f, 0.56f, 0.18f, p.hemd, 0.8f); teil(hud, x, y, g, 0.18f, 0.66f, 0.64f, 0.05f, p.hemd, 0.6f); }
        if (p.bart) teil(hud, x, y, g, 0.26f, 0.28f, 0.48f, 0.15f, p.haar, 1);
        hud.box(x + g * 0.35f, y + g * 0.54f, g * 0.08f, g * 0.07f, 0.1f, 0.1f, 0.12f, 1);
        hud.box(x + g * 0.57f, y + g * 0.54f, g * 0.08f, g * 0.07f, 0.1f, 0.1f, 0.12f, 1);
        hud.box(x + g * 0.42f, y + g * 0.36f, g * 0.16f, g * 0.035f, 0.55f, 0.25f, 0.22f, 1);
        if (p.brille) for (int i = 0; i < 2; i++) {
            float bx = x + g * (0.31f + i * 0.22f), by = y + g * 0.5f, d = g * 0.022f, b = g * 0.16f;
            hud.box(bx, by, b, d, 0.08f, 0.08f, 0.1f, 1); hud.box(bx, by + g * 0.13f, b, d, 0.08f, 0.08f, 0.1f, 1);
            hud.box(bx, by, d, g * 0.15f, 0.08f, 0.08f, 0.1f, 1); hud.box(bx + b - d, by, d, g * 0.15f, 0.08f, 0.08f, 0.1f, 1);
        }
    }
    private static void teil(Hud hud, float x, float y, float g, float fx, float fy, float fw, float fh, Color c, float hell) {
        hud.box(x + fx * g, y + fy * g, fw * g, fh * g, c.r * hell, c.g * hell, c.b * hell, 1);
    }
}
