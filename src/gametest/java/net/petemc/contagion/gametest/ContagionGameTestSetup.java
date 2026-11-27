package net.petemc.contagion.gametest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.api.ModInitializer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Unit;
import net.petemc.contagion.Contagion;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

/**
 * Registers the test environment type {@code contagion:batch}. Since 1.21.5 GameTests run per test environment
 * instead of per batch; every batch of {@link ContagionGameTests} has an environment of this type
 * ({@code data/contagion/test_environment/<batch>.json}), which runs the {@link BatchSetup}/{@link BatchTeardown}
 * methods of its batch before and after its tests.
 */
public class ContagionGameTestSetup implements ModInitializer {
    @Override
    public void onInitialize() {
        Registry.register(BuiltInRegistries.TEST_ENVIRONMENT_DEFINITION_TYPE,
                Identifier.fromNamespaceAndPath(Contagion.MOD_ID, "batch"), BatchEnvironment.CODEC);
    }

    private static void invoke(Method method, Object argument) {
        try {
            method.invoke(null, argument);
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof RuntimeException runtime) throw runtime;
            throw new IllegalStateException(e.getCause());
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Test environment of one batch: runs its {@link BatchSetup} methods before and its {@link BatchTeardown} methods after the batch. */
    record BatchEnvironment(String batch) implements TestEnvironmentDefinition<Unit> {
        static final MapCodec<BatchEnvironment> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.STRING.fieldOf("batch").forGetter(BatchEnvironment::batch)).apply(i, BatchEnvironment::new));

        @Override
        public Unit setup(ServerLevel level) {
            for (Method method : ContagionGameTests.class.getDeclaredMethods()) {
                BatchSetup setup = method.getAnnotation(BatchSetup.class);
                if (setup != null && setup.value().equals(batch)) invoke(method, level);
            }
            return Unit.INSTANCE;
        }

        @Override
        public void teardown(ServerLevel level, Unit saveData) {
            for (Method method : ContagionGameTests.class.getDeclaredMethods()) {
                BatchTeardown teardown = method.getAnnotation(BatchTeardown.class);
                if (teardown != null && teardown.value().equals(batch)) invoke(method, level);
            }
        }

        @Override
        public MapCodec<BatchEnvironment> codec() {
            return CODEC;
        }
    }
}
