package net.petemc.contagion.gametest;

import net.petemc.contagion.config.MainConfig;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;

/**
 * Overrides the cached config values of {@link MainConfig} for a GameTest batch and restores them afterwards.
 * Only touches the static fields that MainConfig fills from the config file, the file itself is not changed.
 */
final class TestConfig {
    private static final Map<String, Object> SAVED = new HashMap<>();

    private TestConfig() {}

    static void set(String field, Object value) {
        try {
            Field f = MainConfig.class.getDeclaredField(field);
            f.setAccessible(true);
            SAVED.putIfAbsent(field, f.get(null));
            f.set(null, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Unknown MainConfig field " + field, e);
        }
    }

    static void restore() {
        for (Map.Entry<String, Object> e : SAVED.entrySet()) {
            try {
                Field f = MainConfig.class.getDeclaredField(e.getKey());
                f.setAccessible(true);
                f.set(null, e.getValue());
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException(ex);
            }
        }
        SAVED.clear();
    }
}
