package io.github.mackle449.trimsgalore.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TrimsGaloreConfigTest {
	@Test
	void defaultTextParsesToFalse() {
		assertFalse(TrimsGaloreConfig.parseUseObsidian(TrimsGaloreConfig.defaultText()));
	}

	@Test
	void flagOn() {
		assertTrue(TrimsGaloreConfig.parseUseObsidian("{\"useObsidianInsteadOfCryingObsidian\": true}"));
	}

	@Test
	void missingKeyAndBadJsonUseDefaults() {
		assertFalse(TrimsGaloreConfig.parseUseObsidian("{}"));
		assertFalse(TrimsGaloreConfig.parseUseObsidian("{not json"));
		assertFalse(TrimsGaloreConfig.parseUseObsidian(""));
		assertFalse(TrimsGaloreConfig.parseUseObsidian("[1, 2]"));
		assertFalse(TrimsGaloreConfig.parseUseObsidian("{\"useObsidianInsteadOfCryingObsidian\": \"yes\"}"));
	}
}
