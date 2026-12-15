package ch.blockcity;

import com.badlogic.gdx.Game;

/** Einstiegspunkt des Spiels (Android und Desktop). */
public class BlockCityGame extends Game {
    @Override
    public void create() {
        setScreen(new GameScreen(this));
    }
}
