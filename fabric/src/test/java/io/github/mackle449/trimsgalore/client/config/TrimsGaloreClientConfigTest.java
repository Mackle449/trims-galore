package io.github.mackle449.trimsgalore.client.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.mackle449.trimsgalore.client.config.TrimsGaloreClientConfig.Options;
import org.junit.jupiter.api.Test;

class TrimsGaloreClientConfigTest {
	@Test
	void writtenTextRoundTrips() {
		for (Options o : new Options[] {Options.DEFAULTS, new Options(false, true, false, true, 0.25f, false, false)}) {
			assertEquals(o, TrimsGaloreClientConfig.parse(TrimsGaloreClientConfig.text(o)));
		}
	}

	@Test
	void theOldKeyTurnsAllFourEffectsOffAndIsNotWrittenBack() {
		Options migrated = TrimsGaloreClientConfig.parse("{\"reduceTrimEffects\": true}");
		assertEquals(Options.DEFAULTS.withEffects(false), migrated);
		assertFalse(TrimsGaloreClientConfig.text(migrated).contains(TrimsGaloreClientConfig.REDUCE_KEY));
		assertEquals(Options.DEFAULTS, TrimsGaloreClientConfig.parse("{\"reduceTrimEffects\": false}"));
	}

	@Test
	void newKeysWinOverTheOldOne() {
		assertEquals(new Options(true, false, false, false, 0.7f, true, true),
			TrimsGaloreClientConfig.parse("{\"reduceTrimEffects\": true, \"animateStyles\": true}"));
	}

	@Test
	void strengthIsClamped() {
		assertEquals(1f, TrimsGaloreClientConfig.parse("{\"shaderGlowStrength\": 7}").shaderGlowStrength());
		assertEquals(0f, TrimsGaloreClientConfig.parse("{\"shaderGlowStrength\": -1}").shaderGlowStrength());
		assertEquals(0.7f, TrimsGaloreClientConfig.parse("{\"shaderGlowStrength\": \"NaN\"}").shaderGlowStrength());
	}

	@Test
	void missingKeysWrongTypesAndBadJsonUseDefaults() {
		for (String json : new String[] {"{}", "{not json", "", "[true]", "{\"animateStyles\": \"no\"}", "{\"reduceTrimEffects\": 1}"}) {
			assertEquals(Options.DEFAULTS, TrimsGaloreClientConfig.parse(json), json);
		}
	}

	@Test
	void drawnTrimsShowUnlessTurnedOffAndTheEffectsSwitchLeavesThemAlone() {
		assertTrue(TrimsGaloreClientConfig.parse("{\"trimItemIcons\": true}").showDrawnTrims());
		Options hidden = TrimsGaloreClientConfig.parse("{\"showDrawnTrims\": false}");
		assertFalse(hidden.showDrawnTrims());
		assertFalse(hidden.withEffects(true).showDrawnTrims());
	}
}
