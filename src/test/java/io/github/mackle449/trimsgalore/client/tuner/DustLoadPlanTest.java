package io.github.mackle449.trimsgalore.client.tuner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.mackle449.trimsgalore.journal.JournalEntry;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.StyleParams;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import org.junit.jupiter.api.Test;

/** What loading a saved dust into the tuner changes, per dust kind. */
class DustLoadPlanTest {
	private static final Optional<Identifier> STYLE = Optional.of(Identifier.parse("trimsgalore:pulsing"));
	private static final Optional<StyleParams> PARAMS =
		Optional.of(new StyleParams(Map.of("speed", new StyleParams.Value.Num(2))));

	private static PaletteSource.Blend blend() {
		return new PaletteSource.Blend(DustComposition.of(ResourceKey.create(Registries.TRIM_MATERIAL, Identifier.parse("minecraft:gold"))));
	}

	@Test
	void coloredDustLoadsPaletteStyleAndGlowNoParams() {
		DustLoadPlan plan = DustLoadPlan.of(blend(), STYLE, true, PARAMS);
		assertEquals(Optional.of(blend()), plan.palette());
		assertEquals(STYLE, plan.style());
		assertTrue(plan.glow());
		assertEquals(Optional.empty(), plan.params());
	}

	@Test
	void tunedDustLoadsEverything() {
		PaletteSource.Colors colors = new PaletteSource.Colors(TrimPalette.of(1, 2, 3, 4, 5, 6, 7, 8));
		DustLoadPlan plan = DustLoadPlan.of(colors, STYLE, false, PARAMS);
		assertEquals(Optional.of(colors), plan.palette());
		assertEquals(STYLE, plan.style());
		assertEquals(PARAMS, plan.params());
	}

	@Test
	void specialDustLoadsStyleAndGlowOnly() {
		DustLoadPlan plan = DustLoadPlan.of(new PaletteSource.None(), STYLE, true, PARAMS);
		assertEquals(Optional.empty(), plan.palette());
		assertEquals(STYLE, plan.style());
		assertTrue(plan.glow());
		assertEquals(Optional.empty(), plan.params());
	}

	@Test
	void journalEntryMapsByItsPalette() {
		JournalEntry entry = new JournalEntry("Sun", blend(), STYLE, true, List.of(), Optional.empty());
		DustLoadPlan plan = DustLoadPlan.of(entry);
		assertEquals(Optional.of(blend()), plan.palette());
		assertEquals(STYLE, plan.style());
		assertTrue(plan.glow());
	}
}
