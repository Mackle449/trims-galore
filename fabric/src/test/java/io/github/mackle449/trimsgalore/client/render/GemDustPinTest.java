package io.github.mackle449.trimsgalore.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.mackle449.trimsgalore.client.render.voided.VoidedShaderPatch;
import io.github.mackle449.trimsgalore.client.tuner.TunerPresets;
import io.github.mackle449.trimsgalore.trim.StyleEffect;
import io.github.mackle449.trimsgalore.trim.StyleParams;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Each style's {@code gem_dust} data draws what its built-in preset drew, palette and settings. */
class GemDustPinTest {
	@BeforeAll
	static void bootstrap() {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
	}

	@Test
	void everyStylesGemDustIsItsOldPreset() throws IOException {
		byte[] shader;
		try (var in = getClass().getResourceAsStream("/assets/minecraft/shaders/core/rendertype_end_portal.fsh")) {
			shader = in.readAllBytes();
		}
		check("slime", SpecialPresets.RAINBOW8);
		check("pulsing", SpecialPresets.SPECIAL_PULSING);
		check("twinkling", SpecialPresets.OPAL);
		check("magmatic", VanillaResources.lava("block/lava_flow", 3).texturePalette());
		check("gateway", VanillaResources.lava("block/nether_portal", 1).texturePalette());
		check("echoing", VanillaResources.sculk().palette());
		check("voided", SpecialPresets.voidedPalette(VoidedShaderPatch.vanillaColors(new String(shader, StandardCharsets.UTF_8)).orElseThrow()));
	}

	private static void check(String name, TrimPalette preset) throws IOException {
		JsonObject json = JsonParser.parseString(Files.readString(
			Path.of("../common/src/main/resources/data/trimsgalore/trimsgalore/trim_style/" + name + ".json"))).getAsJsonObject();
		JsonObject gem = json.getAsJsonObject("gem_dust");
		json.remove("gem_dust");
		TrimStyle style = TrimStyle.DIRECT_CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
		TrimPalette palette = TrimPalette.CODEC.parse(JsonOps.INSTANCE, gem.get("palette")).getOrThrow();
		StyleParams params = StyleParams.CODEC.parse(JsonOps.INSTANCE, gem.get("params")).getOrThrow();
		assertEquals(preset, palette, name + " palette");
		assertEquals(SpecialPresets.presetSettings(style.effect()), StyleSettings.apply(style.effect(), params), name + " effect");
		// every declared param, already clean: exactly what the tuner sends back after loading the dust
		assertEquals(style.params().keySet(), params.values().keySet(), name + " params");
		assertEquals(params, StyleParams.sanitize(java.util.Optional.of(params), style.params()).orElseThrow(), name + " sanitized");
		assertEquals(params.values(), TunerPresets.params(SpecialPresets.presetSettings(style.effect()), style.params()).entrySet().stream()
			.collect(java.util.stream.Collectors.toMap(java.util.Map.Entry::getKey, e -> e.getKey().equals("sparkles_per_tick")
				? params.values().get(e.getKey()) : e.getValue())), name + " values");
	}
}
