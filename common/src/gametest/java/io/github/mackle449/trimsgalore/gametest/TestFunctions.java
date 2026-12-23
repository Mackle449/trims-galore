package io.github.mackle449.trimsgalore.gametest;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;

/** Turns the {@link SharedTest} methods of test classes into vanilla test functions on our own empty structure. */
final class TestFunctions {
	private static final String STRUCTURE = "trimsgalore:empty";

	private TestFunctions() {
	}

	static List<TestFunction> of(Class<?>... classes) {
		List<TestFunction> functions = new ArrayList<>();
		for (Class<?> type : classes) {
			Method[] tests = Arrays.stream(type.getDeclaredMethods()).filter(m -> m.isAnnotationPresent(SharedTest.class))
				.sorted(Comparator.comparing(Method::getName)).toArray(Method[]::new);
			if (tests.length == 0) {
				throw new IllegalStateException(type.getName() + " has no @SharedTest");
			}
			for (Method test : tests) {
				String name = (type.getSimpleName() + "." + test.getName()).toLowerCase(Locale.ROOT);
				functions.add(new TestFunction("defaultBatch", name, STRUCTURE, test.getAnnotation(SharedTest.class).maxTicks(), 0L, true, helper -> run(type, test, helper)));
			}
		}
		return functions;
	}

	private static void run(Class<?> type, Method test, GameTestHelper helper) {
		try {
			test.invoke(type.getConstructor().newInstance(), helper);
		} catch (InvocationTargetException e) {
			// A failed assertion must reach the framework as it was thrown.
			throw sneaky(e.getCause());
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	@SuppressWarnings("unchecked")
	private static <T extends Throwable> RuntimeException sneaky(Throwable thrown) throws T {
		throw (T) thrown;
	}
}
