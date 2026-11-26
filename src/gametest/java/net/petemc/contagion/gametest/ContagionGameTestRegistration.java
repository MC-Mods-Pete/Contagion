package net.petemc.contagion.gametest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Unit;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.petemc.contagion.Contagion;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Registers the methods of {@link ContagionGameTests} marked with {@link ContagionGameTest} as GameTests
 * (1.21.5+ registry based system): one test function and one test instance per method, one test environment per batch.
 * The environment runs the {@link BatchSetup}/{@link BatchTeardown} methods of its batch.
 */
@EventBusSubscriber(modid = Contagion.MOD_ID)
public final class ContagionGameTestRegistration {
    private static final Identifier STRUCTURE = id("platform");
    private static final Identifier BATCH_ENVIRONMENT_TYPE = id("batch");

    private ContagionGameTestRegistration() {}

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(Contagion.MOD_ID, path);
    }

    private static List<Method> tests() {
        return Arrays.stream(ContagionGameTests.class.getDeclaredMethods())
                .filter(m -> m.isAnnotationPresent(ContagionGameTest.class))
                .sorted(Comparator.comparing(Method::getName))
                .toList();
    }

    private static Identifier testId(Method method) {
        return id(method.getName().toLowerCase(Locale.ROOT));
    }

    @SubscribeEvent
    public static void onRegister(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, helper -> {
            for (Method method : tests()) {
                helper.register(testId(method), (Consumer<GameTestHelper>) gameTestHelper -> invoke(method, gameTestHelper));
            }
        });
        event.register(Registries.TEST_ENVIRONMENT_DEFINITION_TYPE, helper -> helper.register(BATCH_ENVIRONMENT_TYPE, BatchEnvironment.CODEC));
    }

    @SubscribeEvent
    public static void onRegisterGameTests(RegisterGameTestsEvent event) {
        Map<String, Holder<TestEnvironmentDefinition<?>>> environments = new HashMap<>();
        for (Method method : tests()) {
            ContagionGameTest test = method.getAnnotation(ContagionGameTest.class);
            Holder<TestEnvironmentDefinition<?>> environment = environments.computeIfAbsent(test.batch(),
                    batch -> event.registerEnvironment(id(batch), new BatchEnvironment(batch)));
            ResourceKey<Consumer<GameTestHelper>> function = ResourceKey.create(Registries.TEST_FUNCTION, testId(method));
            event.registerTest(testId(method), new FunctionGameTestInstance(function,
                    new TestData<>(environment, STRUCTURE, test.timeoutTicks(), 0, true)));
        }
    }

    private static void invoke(Method method, Object argument) {
        try {
            method.invoke(null, argument);
        } catch (InvocationTargetException e) {
            // the GameTest framework needs to see its own exceptions (failed assertions)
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
