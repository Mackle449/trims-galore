package io.github.mackle449.trimsgalore.trim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The glow flag's data: optional and false by default, and the removed Glowing style reads as glow with no style. */
class GlowDataTest {
	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	private static JsonElement json(String text) {
		return JsonParser.parseString(text);
	}

	@Test
	void legacyGlowingStyleIdReadsAsGlowWithNoStyle() {
		TrimStyleComponent c = TrimStyleComponent.CODEC.parse(JsonOps.INSTANCE, json("\"trimsgalore:glowing\"")).result().orElseThrow();
		assertEquals(new TrimStyleComponent(Optional.empty(), true), c);
		TrimStyleComponent object = TrimStyleComponent.CODEC.parse(JsonOps.INSTANCE, json("{\"style\":\"trimsgalore:glowing\"}")).result().orElseThrow();
		assertEquals(c, object);
	}

	@Test
	void glowFieldIsOptionalAndWrittenOnlyWhenNeeded() {
		TrimStyleComponent glowOnly = TrimStyleComponent.CODEC.parse(JsonOps.INSTANCE, json("{\"glow\":true}")).result().orElseThrow();
		assertTrue(glowOnly.glow());
		assertTrue(glowOnly.style().isEmpty());
		assertFalse(TrimStyleComponent.CODEC.parse(JsonOps.INSTANCE, json("{}")).result().orElseThrow().glow());
		JsonElement written = TrimStyleComponent.CODEC.encodeStart(JsonOps.INSTANCE, glowOnly).result().orElseThrow();
		assertEquals(glowOnly, TrimStyleComponent.CODEC.parse(JsonOps.INSTANCE, written).result().orElseThrow());
		assertTrue(written.isJsonObject());
	}

	@Test
	void withGlowKeepsTheStyle() {
		TrimStyleComponent plain = new TrimStyleComponent(Optional.empty(), false);
		assertTrue(plain.withGlow(true).glow());
		assertFalse(plain.withGlow(true).withGlow(false).glow());
	}
}
