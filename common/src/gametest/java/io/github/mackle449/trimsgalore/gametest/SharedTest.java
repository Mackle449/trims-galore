package io.github.mackle449.trimsgalore.gametest;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * A server GameTest both loaders run (see {@link SharedGameTests}). Not vanilla's {@code @GameTest}: NeoForge files
 * those under {@code minecraft} and filters them out. Write it alone on its line
 * (a trailing comment aside): the build counts them.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface SharedTest {
	int maxTicks() default 100;
}
