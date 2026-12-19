package ch.blockcity;

import com.badlogic.gdx.Game;

/** Einstiegspunkt des Spiels (Android und Desktop). */
public class BlockCityGame extends Game {
    @Override
    public void create() {
        // libGDX-Listen erlauben sonst nur zwei verschachtelte for-each-Schleifen (dritte = Absturz
        // "#iterator() cannot be used nested", z.B. Gangster getötet -> Geld -> Meldung). Eigene Iteratoren verhindern das überall.
        com.badlogic.gdx.utils.Collections.allocateIterators = true;
        setScreen(new GameScreen(this));
    }
}
