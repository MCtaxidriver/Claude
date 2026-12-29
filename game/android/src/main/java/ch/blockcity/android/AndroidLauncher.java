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
        ch.blockcity.ui.Fotomodus.ablage = this::fotoAblegen;
        ch.blockcity.spass.Clip.geraet = new ch.blockcity.spass.Clip.Geraet() {
            @Override public ch.blockcity.spass.Clip.Schreiber oeffnen(String name, int bps) throws java.io.IOException { return new ch.blockcity.clip.Mp4Schreiber(new java.io.File(getCacheDir(), name), bps); }
            @Override public boolean ablegen(String name) throws java.io.IOException { return clipAblegen(new java.io.File(getCacheDir(), name)); }
            @Override public void teilen() { clipTeilen(); }
        };
        // Die Browser-Version liegt in der App, damit ein iPhone sie von diesem Handy laden kann
        if (ch.blockcity.netz.Netz.leitung == null) ch.blockcity.netz.Netz.leitung = new ch.blockcity.netz.WlanLeitung(p -> com.badlogic.gdx.Gdx.files.internal("web/" + p.replace("assets/sfx/", "assets/toene/")));
        initialize(new BlockCityGame(), config);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    /** Ab Android 10 lege ich Fotos ohne Berechtigung in die Galerie, vorher in den Bilderordner der App. */
    private boolean fotoAblegen(String name, byte[] png) throws java.io.IOException {
        if (android.os.Build.VERSION.SDK_INT < 29) {
            java.io.File dir = getExternalFilesDir(android.os.Environment.DIRECTORY_PICTURES);
            if (dir == null) throw new java.io.IOException("kein Speicher");
            try (java.io.OutputStream o = new java.io.FileOutputStream(new java.io.File(dir, name))) { o.write(png); }
            return false;
        }
        android.content.ContentValues v = new android.content.ContentValues();
        v.put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, name);
        v.put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png");
        v.put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, android.os.Environment.DIRECTORY_PICTURES + "/Block City");
        v.put(android.provider.MediaStore.Images.Media.IS_PENDING, 1);
        android.content.ContentResolver r = getContentResolver();
        android.net.Uri uri = r.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
        if (uri == null) throw new java.io.IOException("Galerie nimmt nichts an");
        try (java.io.OutputStream o = r.openOutputStream(uri)) {
            if (o == null) throw new java.io.IOException("Galerie nimmt nichts an");
            o.write(png);
        } catch (java.io.IOException | RuntimeException e) { r.delete(uri, null, null); throw e; }
        v.clear();
        v.put(android.provider.MediaStore.Images.Media.IS_PENDING, 0);
        r.update(uri, v, null, null);
        return true;
    }

    private volatile android.net.Uri letzterClip;
    /** Das Video kommt in die Galerie unter Filme. */
    private boolean clipAblegen(java.io.File datei) throws java.io.IOException {
        if (android.os.Build.VERSION.SDK_INT < 29) {
            java.io.File dir = getExternalFilesDir(android.os.Environment.DIRECTORY_MOVIES);
            if (dir == null) throw new java.io.IOException("kein Speicher");
            try (java.io.OutputStream o = new java.io.FileOutputStream(new java.io.File(dir, datei.getName()))) { kopiere(datei, o); }
            datei.delete();
            return false;
        }
        android.content.ContentValues v = new android.content.ContentValues();
        v.put(android.provider.MediaStore.Video.Media.DISPLAY_NAME, datei.getName());
        v.put(android.provider.MediaStore.Video.Media.MIME_TYPE, "video/mp4");
        v.put(android.provider.MediaStore.Video.Media.RELATIVE_PATH, android.os.Environment.DIRECTORY_MOVIES + "/Block City");
        v.put(android.provider.MediaStore.Video.Media.IS_PENDING, 1);
        android.content.ContentResolver r = getContentResolver();
        android.net.Uri uri = r.insert(android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI, v);
        if (uri == null) throw new java.io.IOException("Galerie nimmt nichts an");
        try (java.io.OutputStream o = r.openOutputStream(uri)) {
            if (o == null) throw new java.io.IOException("Galerie nimmt nichts an");
            kopiere(datei, o);
        } catch (java.io.IOException | RuntimeException e) { r.delete(uri, null, null); throw e; }
        v.clear();
        v.put(android.provider.MediaStore.Video.Media.IS_PENDING, 0);
        r.update(uri, v, null, null);
        datei.delete();
        letzterClip = uri;
        return true;
    }
    /** In welcher App soll das Video landen? */
    private void clipTeilen() {
        android.net.Uri uri = letzterClip; if (uri == null) return;
        runOnUiThread(() -> {
            try {
                android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_SEND).setType("video/mp4").putExtra(android.content.Intent.EXTRA_STREAM, uri).addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
                i.setClipData(android.content.ClipData.newRawUri("", uri));
                startActivity(android.content.Intent.createChooser(i, null));
            } catch (RuntimeException e) { android.util.Log.w("BlockCity", "teilen", e); }
        });
    }
    private static void kopiere(java.io.File von, java.io.OutputStream o) throws java.io.IOException {
        try (java.io.InputStream e = new java.io.FileInputStream(von)) { byte[] b = new byte[65536]; int n; while ((n = e.read(b)) > 0) o.write(b, 0, n); }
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
