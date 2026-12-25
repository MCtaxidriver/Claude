package ch.blockcity.netz;

/** Figur oder Auto aus der Stadt eines Mitspielers. Sein Gerät denkt, meins zeichnet und meldet Treffer. */
public interface Fremd {
    Spur spur();
    /** Neuer Stand vom Besitzer. */
    void setze(String[] p);
    void schritt(ch.blockcity.GameWorld w, float dt);
}
