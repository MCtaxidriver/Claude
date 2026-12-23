package ch.blockcity.systems;

import ch.blockcity.GameWorld;

/**
 * Ein Spielsystem (Verkehr, Polizei, Missionen ...). Wird jeden Frame nach dem Spieler aktualisiert.
 * Neue Systeme in GameWorld.registerSystems() eintragen.
 */
public interface GameSystem {
    void update(GameWorld world, float dt);

    /** Läuft das System weiter, während ich auf dem Mond oder in der Raumstation bin? */
    default boolean auchImAll() { return false; }

    /** Optional: zusätzliche 3D-Darstellung (Marker usw.). Wird vom WorldRenderer aufgerufen. */
    default void render3d(GameWorld world, ch.blockcity.render.RenderContext ctx) {}
}
