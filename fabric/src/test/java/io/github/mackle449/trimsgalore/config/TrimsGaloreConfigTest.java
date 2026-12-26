package io.github.mackle449.trimsgalore.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.mackle449.trimsgalore.config.TrimsGaloreConfig.Values;
import org.junit.jupiter.api.Test;

class TrimsGaloreConfigTest {
	@Test
	void defaultTextParsesToTheDefaults() {
		assertEquals(new Values(false, true, true, true, true, true, true), TrimsGaloreConfig.parse(TrimsGaloreConfig.defaultText()));
	}

	@Test
	void eachFlagReadsOnItsOwn() {
		assertEquals(new Values(true, true, true, true, true, true, true), TrimsGaloreConfig.parse("{\"useObsidianInsteadOfCryingObsidian\": true}"));
		assertEquals(new Values(false, false, true, true, true, true, true), TrimsGaloreConfig.parse("{\"requireKnowledge\": false}"));
		assertEquals(new Values(false, true, true, true, true, true, false), TrimsGaloreConfig.parse("{\"allowDrawnTrims\": false}"));
		assertEquals(new Values(true, true, true, true, true, true, true),
			TrimsGaloreConfig.parse("{\"useObsidianInsteadOfCryingObsidian\": true, \"requireKnowledge\": \"no\"}"));
	}

	@Test
	void missingKeysAndBadJsonUseDefaults() {
		for (String json : new String[] {"{}", "{not json", "", "[1, 2]", "{\"useObsidianInsteadOfCryingObsidian\": \"yes\"}"}) {
			assertEquals(Values.DEFAULTS, TrimsGaloreConfig.parse(json), json);
		}
	}

	@Test
	void textRoundTrips() {
		for (int bits = 0; bits < 128; bits++) {
			Values v = new Values((bits & 1) != 0, (bits & 2) != 0, (bits & 4) != 0, (bits & 8) != 0, (bits & 16) != 0, (bits & 32) != 0, (bits & 64) != 0);
			assertEquals(v, TrimsGaloreConfig.parse(TrimsGaloreConfig.text(v)));
		}
	}
}
