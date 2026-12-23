package ch.blockcity;

import ch.blockcity.economy.EconomySystem;
import ch.blockcity.vehicles.VehicleType;
import java.util.HashSet;
import java.util.Random;
import ch.blockcity.city.CityGenerator;
import static ch.blockcity.city.CityMap.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FuhrparkTest {
    @Test void ichFindeDieNeuenAutosImVerkehrUndBeiEinemHaendler() {
        Random zufall = new Random(123);
        var verkehr = new HashSet<VehicleType>();
        for (int i = 0; i < 40000; i++) verkehr.add(VehicleType.randomTraffic(zufall, (byte) 0));
        for (String id : new String[]{"flink", "kurier", "brise", "grat", "ferien", "keil"}) {
            VehicleType typ = VehicleType.get(id);
            assertNotNull(typ, id);
            assertTrue(verkehr.contains(typ), id);
            assertTrue(typ.price > 0 && typ.accel > 0 && typ.brake > 0, id);
            assertNotEquals(EconomySystem.sells("car_shop", typ), EconomySystem.sells("luxury_shop", typ), id);
        }
    }

    @Test void ichErreicheDiePisteMitBeidenMaschinen() {
        var m = new CityGenerator(20261215).generate();
        int flaeche=0;
        for (int z=0;z<SIZE;z++) for (int x=0;x<300;x++) if (m.tile(x,z)==VORFELD) flaeche++;
        assertTrue(flaeche>=56*14 && flaeche<=135*29/2);
        for (int x : new int[]{144,162}) {
            for (int z=599;z>=594;z--) for (int i=x-1;i<=x+1;i++)
                assertEquals(VORFELD,m.tile(i,z));
            for (int i=Math.min(x,153);i<=Math.max(x,153);i++)
                assertEquals(VORFELD,m.tile(i,594));
        }
        for (int i=152;i<=154;i++) for (int z=594;z>=581;z--) {
            assertEquals(z>=592?VORFELD:z>=585?ROLLWEG:RUNWAY,m.tile(i,z));
            assertFalse(m.fusswege.erlaubt(i,z));
        }
        for (int x=74;x<=235;x++) for (int z=578;z<=584;z++) assertEquals(RUNWAY,m.tile(x,z));
    }
}
