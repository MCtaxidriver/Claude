package ch.blockcity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Spielstände: Kopie für den Mehrspieler, danach getrennt, Zurücksetzen löscht nur den einen. */
class WeltenTest {
    private final Map<String, Preferences> dateien = new HashMap<>(); private Application vorher;
    private static Preferences datei() {
        Map<String, Object> m = new HashMap<>();
        return (Preferences) Proxy.newProxyInstance(WeltenTest.class.getClassLoader(), new Class<?>[]{Preferences.class}, (p, f, a) -> {
            String n = f.getName();
            if (n.equals("put")) { for (Map.Entry<?, ?> e : ((Map<?, ?>) a[0]).entrySet()) m.put((String) e.getKey(), e.getValue()); return p; } if (n.startsWith("put")) { m.put((String) a[0], a[1]); return p; } if (n.equals("get")) return m; if (n.equals("contains")) return m.containsKey(a[0]);
            if (n.equals("clear")) { m.clear(); return null; } if (n.equals("remove")) { m.remove(a[0]); return null; } if (n.startsWith("get")) { Object o = m.get(a[0]); if (o != null) return o; if (a.length > 1) return a[1]; return n.equals("getInteger") ? 0 : n.equals("getBoolean") ? false : n.equals("getString") ? "" : n.equals("getLong") ? (Object) 0L : 0f; } return null;
        });
    }
    @BeforeEach public void an() { vorher = Gdx.app; Gdx.app = (Application) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{Application.class}, (p, f, a) -> f.getName().equals("getPreferences") ? dateien.computeIfAbsent((String) a[0], k -> datei()) : null); Worlds.current = 0; }
    @AfterEach public void aus() { Gdx.app = vorher; Worlds.current = 0; }

    @Test void kopieUndZuruecksetzen() {
        String geld = ch.blockcity.economy.SaveSystem.PREFS, hof = ch.blockcity.betrieb.Bauernhof.PREFS; Worlds.create(0, false);
        Gdx.app.getPreferences(Worlds.prefs(geld)).putInteger("money", 7700); Gdx.app.getPreferences(Worlds.prefs(hof)).putBoolean("mein", true).putFloat("reift", 12.5f).putInteger("milch", 9);
        Worlds.kopiere(0, 5); assertTrue(Worlds.exists(5)); assertTrue(Worlds.istMehr(5)); assertEquals(7700, Worlds.money(5));
        Worlds.current = 5; Preferences h = Gdx.app.getPreferences(Worlds.prefs(hof)); assertTrue(h.getBoolean("mein", false)); assertEquals(9, h.getInteger("milch", 0)); assertEquals(12.5f, h.getFloat("reift", 0), 0);
        Gdx.app.getPreferences(Worlds.prefs(geld)).putInteger("money", 1); Worlds.current = 0; assertEquals(7700, Worlds.money(0)); assertEquals(1, Worlds.money(5));
        Worlds.zuruecksetzen(5); assertTrue(Worlds.exists(5)); assertEquals(0, Worlds.money(5)); assertEquals(7700, Worlds.money(0));
        Worlds.current = 5; assertFalse(Gdx.app.getPreferences(Worlds.prefs(hof)).getBoolean("mein", false));
    }
}
