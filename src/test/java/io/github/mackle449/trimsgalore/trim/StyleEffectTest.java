package io.github.mackle449.trimsgalore.trim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

class StyleEffectTest {
	private static com.mojang.serialization.DataResult<StyleEffect> parse(String json) {
		return StyleEffect.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json));
	}

	private static StyleEffect ok(String json) {
		return parse(json).getOrThrow();
	}

	@Test
	void defaultsApplyWhenFieldsAreOmitted() {
		assertEquals(new StyleEffect.Pulsing(40, 1f, 0.75f), ok("{\"type\":\"trimsgalore:pulsing\"}"));
		assertEquals(new StyleEffect.Glowing(), ok("{\"type\":\"trimsgalore:glowing\"}"));
		assertEquals(new StyleEffect.Twinkling(Identifier.fromNamespaceAndPath("trimsgalore", "overlay/twinkling")),
			ok("{\"type\":\"trimsgalore:twinkling\"}"));
		assertEquals(new StyleEffect.Magmatic(80, 0.25f), ok("{\"type\":\"trimsgalore:magmatic\"}"));
	}

	@Test
	void explicitValuesOverrideDefaults() {
		assertEquals(new StyleEffect.Pulsing(100, 0.5f, 0f), ok("{\"type\":\"trimsgalore:pulsing\",\"period_ticks\":100,\"peak_glow\":0.5,\"gui_min_brightness\":0}"));
		assertEquals(new StyleEffect.Twinkling(Identifier.fromNamespaceAndPath("mypack", "overlay/stars")),
			ok("{\"type\":\"trimsgalore:twinkling\",\"animation\":\"mypack:overlay/stars\"}"));
		assertEquals(new StyleEffect.Magmatic(7, 1f), ok("{\"type\":\"trimsgalore:magmatic\",\"period_ticks\":7,\"width\":1}"));
		// Only some fields given: the rest default.
		assertEquals(new StyleEffect.Pulsing(40, 1f, 1f), ok("{\"type\":\"trimsgalore:pulsing\",\"gui_min_brightness\":1}"));
	}

	@Test
	void dispatchRejectsMissingOrUnknownType() {
		assertTrue(parse("{}").isError());
		assertTrue(parse("{\"type\":\"trimsgalore:sparkly\"}").isError());
		assertTrue(parse("{\"type\":\"minecraft:pulsing\"}").isError());
		assertTrue(parse("{\"type\":5}").isError());
	}

	@Test
	void pulsingRangesAreValidated() {
		assertTrue(parse("{\"type\":\"trimsgalore:pulsing\",\"period_ticks\":0}").isError());
		assertTrue(parse("{\"type\":\"trimsgalore:pulsing\",\"period_ticks\":-5}").isError());
		assertTrue(parse("{\"type\":\"trimsgalore:pulsing\",\"gui_min_brightness\":-0.01}").isError());
		assertTrue(parse("{\"type\":\"trimsgalore:pulsing\",\"gui_min_brightness\":1.01}").isError());
		assertTrue(parse("{\"type\":\"trimsgalore:pulsing\",\"gui_min_brightness\":0}").isSuccess());
		assertTrue(parse("{\"type\":\"trimsgalore:pulsing\",\"gui_min_brightness\":1}").isSuccess());
		assertTrue(parse("{\"type\":\"trimsgalore:pulsing\",\"peak_glow\":0}").isError());
		assertTrue(parse("{\"type\":\"trimsgalore:pulsing\",\"peak_glow\":1.01}").isError());
		assertTrue(parse("{\"type\":\"trimsgalore:pulsing\",\"peak_glow\":0.01}").isSuccess());
		assertTrue(parse("{\"type\":\"trimsgalore:pulsing\",\"peak_glow\":1}").isSuccess());
		assertTrue(parse("{\"type\":\"trimsgalore:pulsing\",\"min_brightness\":0.5}").isSuccess()); // unknown field ignored
	}

	@Test
	void twinklingAnimationIsValidated() {
		assertTrue(parse("{\"type\":\"trimsgalore:twinkling\",\"animation\":\"Not An Id\"}").isError());
		assertTrue(parse("{\"type\":\"trimsgalore:twinkling\",\"animation\":5}").isError());
		// The pre-asset params are no longer read; old style JSONs still load with the default loop.
		assertEquals(new StyleEffect.Twinkling(), ok("{\"type\":\"trimsgalore:twinkling\",\"density\":0.5,\"duration_ticks\":3}"));
	}

	@Test
	void magmaticRangesAreValidated() {
		assertTrue(parse("{\"type\":\"trimsgalore:magmatic\",\"period_ticks\":0}").isError());
		assertTrue(parse("{\"type\":\"trimsgalore:magmatic\",\"width\":0}").isError());
		assertTrue(parse("{\"type\":\"trimsgalore:magmatic\",\"width\":1.2}").isError());
		assertTrue(parse("{\"type\":\"trimsgalore:magmatic\",\"width\":1}").isSuccess());
	}

	@Test
	void constructorsRejectBadValuesToo() {
		assertThrows(IllegalArgumentException.class, () -> new StyleEffect.Pulsing(0, 0.5f, 0.5f));
		assertThrows(IllegalArgumentException.class, () -> new StyleEffect.Pulsing(10, Float.NaN, 0.5f));
		assertThrows(IllegalArgumentException.class, () -> new StyleEffect.Pulsing(10, 0f, 0.5f));
		assertThrows(IllegalArgumentException.class, () -> new StyleEffect.Pulsing(10, 0.5f, Float.NaN));
		assertThrows(IllegalArgumentException.class, () -> new StyleEffect.Twinkling(null));
		assertThrows(IllegalArgumentException.class, () -> new StyleEffect.Magmatic(80, 2f));
	}

	@Test
	void roundTripKeepsTypeAndValues() {
		for (StyleEffect effect : new StyleEffect[] {
			new StyleEffect.Pulsing(12, 0.25f, 0.5f), new StyleEffect.Glowing(),
			new StyleEffect.Twinkling(Identifier.fromNamespaceAndPath("mypack", "overlay/stars")), new StyleEffect.Magmatic(200, 0.75f)}) {
			JsonElement json = StyleEffect.CODEC.encodeStart(JsonOps.INSTANCE, effect).getOrThrow();
			assertEquals("trimsgalore:" + effect.kind().id().getPath(), json.getAsJsonObject().get("type").getAsString());
			assertEquals(effect, StyleEffect.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
		}
	}
}
