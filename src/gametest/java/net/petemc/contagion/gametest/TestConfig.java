package net.petemc.contagion.gametest;

import net.petemc.contagion.config.MainConfig;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;

/**
 * Overrides values of the loaded config ({@link MainConfig#INSTANCE}) for a GameTest batch and restores them afterwards.
 * Only touches the fields in memory, the config file is not changed.
 */
final class TestConfig {
    private static final Map<String, Object> SAVED = new HashMap<>();

    private TestConfig() {}

    static void set(String field, Object value) {
        try {
            Field f = MainConfig.class.getDeclaredField(field);
            f.setAccessible(true);
            SAVED.putIfAbsent(field, f.get(MainConfig.INSTANCE));
            f.set(MainConfig.INSTANCE, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Unknown MainConfig field " + field, e);
        }
    }

    static void restore() {
        for (Map.Entry<String, Object> e : SAVED.entrySet()) {
            try {
                Field f = MainConfig.class.getDeclaredField(e.getKey());
                f.setAccessible(true);
                f.set(MainConfig.INSTANCE, e.getValue());
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException(ex);
            }
        }
        SAVED.clear();
    }
}
