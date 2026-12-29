package ch.blockcity.web;

import ch.blockcity.BlockCityGame;
import com.github.xpenatan.gdx.teavm.backends.web.WebApplication;
import com.github.xpenatan.gdx.teavm.backends.web.WebApplicationConfiguration;
import org.teavm.jso.JSBody;

/** Startet das Spiel im Browser. */
public final class WebLauncher {
    private WebLauncher() { }

    public static void main(String[] args) {
        ch.blockcity.audio.AudioSystem.mitgeliefert = true; ch.blockcity.ui.Sprache.geraet = sprache();
        ch.blockcity.netz.Netz.leitung = new WebLeitung();
        if (WebLeitung.vomHandy()) { ch.blockcity.Worlds.nurMehr = true; ch.blockcity.netz.Netz.leitung.beitreten(null); }
        ch.blockcity.Worlds.restarter = WebLauncher::neuLaden;
        WebApplicationConfiguration c = new WebApplicationConfiguration("canvas");
        c.width = 0; c.height = 0;
        c.stencil = true;
        c.useGL30 = true;
        c.usePhysicalPixels = true;
        c.storagePrefix = "blockcity";
        new WebApplication(new BlockCityGame() {
            @Override public void create() { super.create(); bereit(); }
        }, c);
    }

    @JSBody(script = "return (navigator.language || 'de').toLowerCase().substring(0, 2);")
    private static native String sprache();

    @JSBody(script = "location.reload();")
    private static native void neuLaden();

    @JSBody(script = "blockCityBereit();")
    private static native void bereit();
}
