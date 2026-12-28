package ch.blockcity.aircraft;

import ch.blockcity.GameWorld;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.input.TouchControls;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;

/** Cockpit-Anzeige: Höhe, Tempo, Gas, Strömungsabriss; steuert die HOCH/RUNTER-Knöpfe. */
public class AircraftHud implements Hud.Overlay {
    @Override public boolean zeigtImAll() { return true; }
    private final TouchControls touch;
    private final StringBuilder sb = new StringBuilder(64);
    private int lastMode = -1;

    private AircraftHud(TouchControls touch) { this.touch = touch; }

    public static void install(Hud hud, TouchControls touch) { hud.overlays.add(new AircraftHud(touch)); }

    private String letzter = "";
    private static final Color GRUEN = new Color(.5f, 1, .6f, 1);
    private static final Color ROT = new Color(1f, 0.2f, 0.15f, 1f);

    @Override
    public void draw(GameWorld w, Hud hud) {
        Vehicle v = w.player.vehicle;
        Aircraft a = v instanceof Aircraft && !w.player.dead && !Linienflug.get(w).unterwegs() ? (Aircraft) v : null;
        int mode = a == null ? v instanceof ch.blockcity.entity.Wunderwagen q && q.art == ch.blockcity.entity.Wunderwagen.FLIEGT ? 3 : 0 : (a instanceof Helicopter ? 2 : 1);
        TouchControls.TouchButton up = touch.get("up"), dn = touch.get("down");
        if (mode != lastMode) {
            lastMode = mode;
            if (up != null) { up.visible = mode != 0; up.label = mode >= 2 ? "HOCH" : "GAS+"; }
            if (dn != null) { dn.visible = mode != 0; dn.label = mode >= 2 ? "RUNTER" : "GAS-"; }
        }
        TouchControls.TouchButton la = touch.get("landen"); Airplane fl = a instanceof Airplane x ? x : null; if (la != null) { la.visible = fl != null && (!fl.grounded || fl.lotse >= 0); la.label = fl != null && fl.lotse >= 0 ? "ABBRUCH" : "LANDEN"; if (fl != null && la.getippt && !w.paused) { if (fl.lotse >= 0) fl.lotse = -1; else Fluglotse.anfangen(w, fl); } }
        if (a == null) return;
        float W = hud.W(), s = hud.scale;
        boolean heli = mode == 2;
        float by = 70f * s, bw = 150f * s, bx = W * .385f - bw / 2;

        boolean innen = w.camera.firstPerson(w) && ch.blockcity.render.Cockpit.sitz(a) != null; // dort zeigen es die Instrumente
        float f = Math.max(0f, Math.min(1f, a.throttle));
        ShapeRenderer sh = hud.shapes; if (!innen) {
        sh.begin(ShapeRenderer.ShapeType.Filled);
        sh.setColor(0f, 0f, 0f, 1f);
        sh.rect(bx - 2, by - 2, bw + 4, 10f * s);
        if (a.stalled) sh.setColor(1f, 0.2f, 0.15f, 1f); else sh.setColor(0.3f, 0.9f, 1f, 1f);
        sh.rect(bx, by, bw * f, 6f * s);
        sh.end(); }

        sb.setLength(0);
        sb.append("HÖHE ").append(Math.round(a.altAgl)).append(" m   TEMPO ").append(Math.round(Math.abs(a.kmh()))).append(" KM/H");
        if (!heli) sb.append("   GAS ").append(Math.round(f * 100f)).append('%');
        if (!letzter.contentEquals(sb)) letzter = sb.toString();
        if (!innen) hud.drawText(letzter, W * .385f, by + 28f * s, .72f, Color.WHITE, 1);
        if (fl != null && fl.lotse >= 0) hud.drawText("LOTSE LANDET: " + Fluglotse.NAMEN[fl.lotse], W * .385f, by + 45 * s, .72f, GRUEN, 1); else if (fl != null && fl.grounded && ch.blockcity.ui.Settings.flughilfe && fl.speed < 8) hud.drawText("GAS+ HALTEN, ES HEBT VON SELBST AB", W * .385f, by + 45 * s, .72f, GRUEN, 1);
        if (a.stalled && ((int) (w.time * 5f) & 1) == 0) hud.drawText("STRÖMUNGSABRISS", W * 0.5f, hud.H() * 0.62f, 1.1f, ROT, 1);
    }
}
