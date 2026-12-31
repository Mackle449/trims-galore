package io.github.mackle449.trimsgalore.gametest;

import java.util.Collection;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.TestFunction;

/** The one server suite, run by both loaders. A new test class goes in this list. */
public class SharedGameTests {
	@GameTestGenerator
	public static Collection<TestFunction> shared() {
		return TestFunctions.of(AdvancementGameTests.class, AllItemsTrimGameTests.class, DataLoadGameTests.class, DesignGameTests.class, DustAnyPatternGameTests.class,
			DynamicLightGameTests.class, GemDustGameTests.class, GrindstoneGameTests.class, JournalGameTests.class, KnowledgeGameTests.class,
			LoaderGlueGameTests.class, ModdedPigmentGameTests.class, MortarGameTests.class, PayloadFuzzGameTests.class,
			PlaytestPacksGameTests.class,
			SaveCarryOverGameTests.class, ShardTemplateCopyGameTests.class, SmithingGameTests.class,
			StationGameTests.class, StyleGameTests.class, TrimmedLootGameTests.class,
			TrimsGaloreGameTests.class, TunerGameTests.class);
	}
}
