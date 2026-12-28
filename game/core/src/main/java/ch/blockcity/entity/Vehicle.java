package ch.blockcity.entity;

import ch.blockcity.GameWorld;
import ch.blockcity.input.Controls;
import com.badlogic.gdx.math.Vector3;

/** Basis für Fahrzeuge (Autos, Flugzeuge, Helikopter ...). */
public abstract class Vehicle extends Actor {
    public String displayName = "Fahrzeug";
    public Character driver;
    /** Wert in CHF (für Verkauf/Shops). */
    public int price = 5000;
    /** Wenn true, gehört das Fahrzeug der Polizei (Einsteigen gibt Fahndungslevel). */
    public boolean police;
    public float speed; // aktuelle Vorwärtsgeschwindigkeit m/s (signiert)
    public float length = 4.2f, width = 1.8f;
    public boolean exploded;
    /** Hängt gerade an einem Kran und fährt nicht. */
    public boolean amHaken;
    /** Ausstellungsauto im Autohaus: nicht einsteigbar. */
    /** Dienstwagen gehören der Stadt, die Autoverwertung nimmt sie nicht. */
    public boolean dienst;
    public boolean display;
    /** Wer mich abschleppt. Zwischen uns gibt es keine Kollision. */
    public Vehicle zug;
    /** Bin ich schon einmal damit gefahren? Unbenutzte Boote und Flugzeuge stehen in jeder Stadt am gleichen Platz. */
    public boolean benutzt;
    /** Fahrer sichtbar auf dem Fahrzeug sitzen lassen (Motorrad, Boote). Sitzposition relativ zum Modell. */
    public boolean showsRider() { return false; }
    public float riderY, riderZ, riderLegDeg = -80f, riderArmDeg = -50f, riderKnieDeg = 72f, riderEllDeg = -16f, riderBeuge = 4f;

    @Override
    public void damage(float amount, Actor source) {
        if (ch.blockcity.activities.Cheats.protects(this)) return;
        super.damage(amount, source);
    }

    /** Wird jeden Frame aufgerufen, wenn der Spieler fährt. */
    public abstract void updateDriven(GameWorld world, Controls c, float dt);

    /** Wird jeden Frame aufgerufen, wenn niemand (oder eine KI) fährt. Standard: ausrollen. */
    public void updateIdle(GameWorld world, float dt) {
        speed *= Math.max(0, 1 - 2f * dt);
        pos.x += forwardX() * speed * dt;
        pos.z += forwardZ() * speed * dt;
        world.city.resolveCircle(pos, radius, null);
    }

    /** Wo der Spieler beim Aussteigen hingestellt wird. */
    public Vector3 exitPosition(Vector3 out) {
        float rx = (float) Math.cos(yaw), rz = -(float) Math.sin(yaw); // links
        return out.set(pos.x + rx * (width / 2f + 0.8f), 0, pos.z + rz * (width / 2f + 0.8f));
    }

    /** Jemand steigt ein oder aus. */
    public void tuerAuf() { }

    /** Ungefähre Höhe des Dachs über dem Boden. */
    public float dachHoehe() { return 2f; }

    /** Kamera: Abstand und Höhe hinter dem Fahrzeug. */
    public float cameraDistance() { return 9f; }
    public float cameraHeight() { return 3.5f; }
    /** Fliegt das Fahrzeug (Kamera/Gravitation)? */
    public boolean isAircraft() { return false; }
    /** Ist ein Flugzeug gerade in der Luft (dann kein Aussteigen ohne Fallschirm)? */
    public boolean isAircraftAirborne() { return false; }
}
