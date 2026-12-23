package ch.blockcity.android;

import android.content.Intent;
import android.os.Bundle;
import android.view.WindowManager;

import com.badlogic.gdx.backends.android.AndroidApplication;
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration;

import ch.blockcity.BlockCityGame;

/** Launches the Android application. */
public class AndroidLauncher extends AndroidApplication {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        AndroidApplicationConfiguration config = new AndroidApplicationConfiguration();
        config.useImmersiveMode = true;
        config.useAccelerometer = false;
        config.useCompass = false;
        config.useGyroscope = true;
        config.useRotationVectorSensor = false;
        config.numSamples = 0;
        config.r = 8;
        config.g = 8;
        config.b = 8;
        config.a = 8;
        config.depth = 24; // 16 Bit: Z-Fighting bei Strassenmarkierungen (near 0.3, far 460)
        config.stencil = 8; // Ich sehe durch offene Türen ins Haus
        // Weltwechsel: App neu starten, damit kein Zustand der alten Welt übrig bleibt
        ch.blockcity.Worlds.restarter = () -> runOnUiThread(() -> {
            commitAllPrefs(); // sonst gehen die Daten der neuen Welt beim harten Neustart verloren
            Intent i = new Intent(this, AndroidLauncher.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(i);
            finishAffinity();
            Runtime.getRuntime().exit(0);
        });
        initialize(new BlockCityGame(), config);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    /**
     * libGDX speichert Preferences mit apply(), also im Hintergrund. Runtime.exit() beim Weltwechsel
     * bricht das ab. commit() schreibt den Stand im Speicher sofort und synchron auf die Disk.
     */
    private void commitAllPrefs() {
        try {
            getSharedPreferences("blockcity-worlds", MODE_PRIVATE).edit().commit();
            java.io.File dir = new java.io.File(getApplicationInfo().dataDir, "shared_prefs");
            String[] fs = dir.list();
            if (fs != null) for (String f : fs) {
                if (f.endsWith(".xml")) getSharedPreferences(f.substring(0, f.length() - 4), MODE_PRIVATE).edit().commit();
            }
        } catch (RuntimeException ignored) { }
    }
}
