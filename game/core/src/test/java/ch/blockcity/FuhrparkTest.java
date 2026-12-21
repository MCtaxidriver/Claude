package ch.blockcity;

import ch.blockcity.economy.EconomySystem;
import ch.blockcity.vehicles.VehicleType;
import java.util.HashSet;
import java.util.Random;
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
}
