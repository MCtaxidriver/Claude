package ch.blockcity.systems;

import ch.blockcity.GameWorld;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Character;
import ch.blockcity.entity.Vehicle;
import com.badlogic.gdx.math.Vector3;

/** Ereignisse im Spiel. Ein GameSystem, das dieses Interface implementiert, wird automatisch benachrichtigt. */
public interface GameListener {
    default void onCrime(GameWorld w, String type, Vector3 where, int severity) {}
    default void onActorKilled(GameWorld w, Actor victim, Actor killer) {}
    default void onPlayerEnteredVehicle(GameWorld w, Vehicle v) {}
    default void onCarjack(GameWorld w, Vehicle v, Character previousDriver) {}
    default void onPlayerRespawn(GameWorld w) {}
    default void onMoneyChanged(GameWorld w, int delta) {}
}
