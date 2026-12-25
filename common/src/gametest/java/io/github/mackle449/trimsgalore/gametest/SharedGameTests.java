package io.github.mackle449.trimsgalore.gametest;

import java.util.Collection;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.TestFunction;

/** The one server suite, run by both loaders. A new test class goes in this list ({@code PlaytestPacksGameTests}: C7). */
public class SharedGameTests {
	@GameTestGenerator
	public static Collection<TestFunction> shared() {
		return TestFunctions.of(AdvancementGameTests.class, DataLoadGameTests.class, DesignGameTests.class, DustAnyPatternGameTests.class,
			DynamicLightGameTests.class, GemDustGameTests.class, GrindstoneGameTests.class, JournalGameTests.class, KnowledgeGameTests.class,
			LoaderGlueGameTests.class, ModdedPigmentGameTests.class, MortarGameTests.class, PayloadFuzzGameTests.class,
			SaveCarryOverGameTests.class, ShardTemplateCopyGameTests.class, SmithingGameTests.class,
			StationGameTests.class, StyleGameTests.class, TrimmedLootGameTests.class,
			TrimsGaloreGameTests.class, TunerGameTests.class);
	}
}
