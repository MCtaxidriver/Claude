package ch.blockcity.city;

import com.badlogic.gdx.utils.IntFloatMap;
import static ch.blockcity.city.CityMap.*;

/** Ich verknüpfe die Querungen einmal mit denselben Strassenkanten, auf denen ich Streifen zeichne. */
public final class Fusswege {
    public static final float ABSTAND = 5.6f;
    private final IntFloatMap streifen = new IntFloatMap();
    private final CityMap karte;

    Fusswege(CityMap m) { karte = m; }

    void markieren() {
        RoadNetwork n = karte.roads;
        for (int e=0; e<n.edgeCount; e++) {
            if (!n.eGrid[e] || n.eBridge[e]) continue;
            for (int ende=0; ende<2; ende++) {
                int a = ende==0 ? n.eFrom[e] : n.eTo[e];
                int b = n.otherNode(e,a);
                if (n.degree(a)<3) continue;
                float anteil = ABSTAND/n.eLen[e];
                float x = n.nx[a]+(n.nx[b]-n.nx[a])*anteil;
                float z = n.nz[a]+(n.nz[b]-n.nz[a])*anteil;
                boolean querX = n.nx[a]==n.nx[b];
                streifen.put(schluessel(cellOf(x),cellOf(z),querX),querX ? z : x);
            }
        }
    }

    private int schluessel(int x,int z,boolean querX) { return 2*idx(x,z)+(querX ? 1 : 0); }
    public float querung(int x,int z,boolean querX) {
        return streifen.get(schluessel(x,z,querX),-1f);
    }

    public int dichte(int x,int z) {
        if (!inside(x,z)) return 0;
        byte art = karte.district[idx(x,z)];
        if (art==D_AIRPORT || art>=D_ACKER || karte.tile(x,z)==RUNWAY) return 0;
        if (x>=512 || z>=512) {
            if (Neuland.in(Neuland.HOCHWIL,x,z)) return 38;
            if (x>=794 && x<=834 && z>=438 && z<=478) return 9;
            if (x>=584 && x<=687 && z>=149 && z<=238) return 34;
            if (x>=564 && x<=628 && z>=409 && z<=461) return 9;
            if (x>=594 && x<=688 && z>=612 && z<=688) return 9;
            if (x>=388 && x<=504 && z>=574 && z<=658) return 12;
            if (x>=134 && x<=210 && z>=655 && z<=707) return 12;
            return 0;
        }
        return switch (art) {
            case D_DOWNTOWN -> 42;
            case D_RESIDENTIAL -> 25;
            case D_SUBURB, D_INDUSTRIAL -> 12;
            case D_PARK, D_BEACH, D_RESORT -> 9;
            default -> 0;
        };
    }

    public boolean erlaubt(int x,int z) {
        byte t = karte.tile(x,z);
        return (t==SIDEWALK || t==PLAZA) && dichte(x,z)>0;
    }
}
