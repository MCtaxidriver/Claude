package ch.blockcity.agent;

import ch.blockcity.story.StoryMission;
import ch.blockcity.story.StorySystem;
import com.badlogic.gdx.utils.Array;

/** Handy-App EINSÄTZE: von oben nach unten Schiene, Wasser, Luft und die drei Tyrannen. */
public final class EinsatzApp extends AgentApp {
    @Override public String title() { return "EINSÄTZE"; }
    @Override protected Array<StoryMission> liste() { return StorySystem.get(world).einsaetze; }
    @Override protected String kopf() { return "SCHIENE, WASSER, LUFT, TYRANNEN"; }
    @Override protected String zaehl() { return "EINSÄTZEN"; }
    @Override protected boolean ruf() { return false; }
}
