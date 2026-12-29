package ch.blockcity.story;

import ch.blockcity.GameWorld;
import ch.blockcity.input.Controls;
import ch.blockcity.missions.MarkerRenderer;
import ch.blockcity.render.RenderContext;

/** Ein Abschnitt einer Story-Mission, zum Beispiel hinfahren, reden oder einen Tresor leeren. */
abstract class Schritt {
    StoryMission m;
    GameWorld w;
    float t;
    /** Ab hier geht es nach einem Misserfolg weiter. */
    boolean halt;
    /** Nur spielen, wenn das stimmt, zum Beispiel nach einer Entscheidung. */
    java.util.function.BooleanSupplier falls;
    private Object[] dazu;

    /** Zwischenstand vor diesem Schritt. */
    Schritt halt() { halt = true; return this; }
    Schritt falls(java.util.function.BooleanSupplier f) { falls = f; return this; }
    /** Diese Sätze laufen, während ich den Schritt schon spiele: abwechselnd Person und Text. */
    Schritt dazu(Object... saetze) { dazu = saetze; return this; }

    final void los(StoryMission m) {
        this.m = m; w = m.welt(); t = 0;
        m.timer = -1; m.progress = -1; m.info = null; m.extra.clear(); m.keinZiel(); m.targetPillar = true;
        m.targetColor.set(1f, 0.85f, 0.1f, 1);
        if (dazu != null) { if (m == m.sys.einstieg) m.sys.stoppe(); m.sys.sage(dazu); } // am Anfang geht es schnell, alte Sätze stören da nur
        start();
    }
    void start() { }
    /** Gibt true zurück, sobald der Schritt geschafft ist. */
    abstract boolean lauf(float dt);
    void zeichne(RenderContext ctx, MarkerRenderer mr) { }
    void ende() { }
    /** Selbstspieler für die Tests: erfüllt die echte Bedingung mit Eingaben oder Ortswechseln. */
    void probe(Controls c, float dt) { }
}
