package ch.blockcity.npc;

import ch.blockcity.GameWorld;
import ch.blockcity.systems.GameSystem;

/** Platzhalter: wird vom NPC-Agent ausgebaut (Spawn/Despawn, Reaktionen). */
public class PedestrianSystem implements GameSystem {
    @Override
    public void update(GameWorld world, float dt) {}

    /** Alarmiert Fussgänger im Umkreis (z.B. nach Schüssen oder einem Todesfall). */
    public void alarm(GameWorld world, float x, float z, float radius, int level, Pedestrian source) {}
}
