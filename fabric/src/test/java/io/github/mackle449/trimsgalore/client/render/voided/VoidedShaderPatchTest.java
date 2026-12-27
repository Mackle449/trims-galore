package io.github.mackle449.trimsgalore.client.render.voided;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import io.github.mackle449.trimsgalore.trim.StyleEffect;
import io.github.mackle449.trimsgalore.trim.StyleEffect.EndPortal.StarBlend;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The shader patch against 1.21.1's end portal shader, split from {@link VoidedColorsTest} and {@code TunerStep2bTest}. */
class VoidedShaderPatchTest {
	private static final TrimPalette GOLD = TrimPalette.of(
		0xFFFFFD90, 0xFFECD93F, 0xFFDEB12D, 0xFFB16712, 0xFFA0450A, 0xFF803503, 0xFF712D00, 0xFF572300);

	private static String vanillaSource;
	private static float[] vanilla;

	@BeforeAll
	static void readVanillaShader() throws IOException {
		vanillaSource = resource("/assets/minecraft/shaders/core/rendertype_end_portal.fsh");
		vanilla = VoidedShaderPatch.vanillaColors(vanillaSource).orElseThrow();
	}

	private static String resource(String path) throws IOException {
		try (InputStream in = VoidedShaderPatchTest.class.getResourceAsStream(path)) {
			assertTrue(in != null, path + " not on the test classpath");
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
	}

	/** A shader with another blend entry than its neighbors breaks the blending of what is drawn after it. */
	@Test
	void ourShadersHaveVanillasBlendEntry() throws IOException {
		for (String shader : new String[] {"rendertype_end_portal", "rendertype_armor_entity_glint"}) {
			JsonElement blend = JsonParser.parseString(resource("/assets/minecraft/shaders/core/" + shader + ".json"))
				.getAsJsonObject().get("blend");
			assertTrue(blend != null, shader);
			assertEquals(blend, JsonParser.parseString(VoidedPipeline.JSON).getAsJsonObject().get("blend"), shader);
			assertEquals(blend, JsonParser.parseString(VoidedPipeline.STARS_JSON).getAsJsonObject().get("blend"), shader);
		}
	}

	@Test
	void patchedShaderDecodesScaleAndGraysTheSkyUnlessEndSky() {
		String patched = VoidedShaderPatch.patch(vanillaSource).orElseThrow();
		assertTrue(patched.contains("return floor(t.r * 65280.0 + t.g * 255.0 + 0.5) / 4096.0;"), patched);
		assertTrue(patched.contains("trimsgalore_sky(textureProj(Sampler0, trimsgalore_scaled(texProj0))).rgb"), patched);
		assertTrue(patched.contains("if (int(texelFetch(Sampler2, ivec2(" + (VoidedColors.TEXELS + 2) + ", 0), 0).b * 255.0 + 0.5) == "
			+ StyleEffect.EndPortal.Background.END_SKY.ordinal() + ")"), patched);
		assertTrue(patched.contains("return vec4(vec3(dot(sky.rgb, vec3(0.2126, 0.7152, 0.0722))), sky.a);"), patched);
		assertFalse(patched.contains("trimsgalore_sky(textureProj(Sampler1"), "the star texture is already gray");
	}

	@Test
	void patchRoutesTheStartColorAndStarsThroughOurFunctions() {
		String patched = VoidedShaderPatch.patch(vanillaSource).orElseThrow();
		assertTrue(patched.contains("color = trimsgalore_blend(color, textureProj(Sampler1, "), patched);
		assertTrue(patched.contains("vec3 color = trimsgalore_start(trimsgalore_sky("), patched);
		assertFalse(patched.contains("color +="), patched);
		assertTrue(VoidedShaderPatch.patch(vanillaSource.replace("color +=", "color -=")).isEmpty(), "no star statement");
		assertTrue(VoidedShaderPatch.patch(vanillaSource.replace("vec3 color =", "vec3 tint =")).isEmpty(), "no start statement");
	}

	@Test
	void patchReplacesTheColorsConstantWithTheSampler() {
		assertEquals(48, vanilla.length);
		assertTrue(vanilla[0] > 0 && vanilla[0] < 1);
		String patched = VoidedShaderPatch.patch(vanillaSource).orElseThrow();
		assertFalse(patched.contains("COLORS"), patched);
		assertTrue(patched.contains("uniform sampler2D " + VoidedShaderPatch.COLORS_SAMPLER + ";"));
		assertTrue(patched.contains("trimsgalore_layerColor(int(0))") && patched.contains("trimsgalore_layerColor(int(i))"), patched);
		// The rest is vanilla's: the parallax layer function and the main loop survive.
		assertTrue(patched.contains("end_portal_layer") && patched.contains("i < EndPortalLayers"));
		// A source without the constant isn't patched (the trim then draws unstyled).
		assertTrue(VoidedShaderPatch.patch("void main() {}").isEmpty());
		assertTrue(VoidedShaderPatch.vanillaColors("void main() {}").isEmpty());
		assertEquals(Arrays.toString(vanilla), Arrays.toString(VoidedShaderPatch.vanillaColors(vanillaSource).orElseThrow()));
	}

	@Test
	void voidedShadersReadTheStripForSpeedAndAnchor() throws IOException {
		String fragment = resource("/assets/minecraft/shaders/core/rendertype_end_portal.fsh");
		String patched = VoidedShaderPatch.patch(fragment).orElseThrow();
		assertTrue(patched.contains("(trimsgalore_gameTime() * trimsgalore_starSpeed())"), "star speed scales the shader's game time");
		assertFalse(patched.contains("GameTime *"), patched);
		assertTrue(patched.contains("return fract(GameTime + "), "the pause offset is added to vanilla's game time");
		assertTrue(patched.contains("float trimsgalore_starSpeed()"));
		assertTrue(patched.contains("textureProj(Sampler0, trimsgalore_scaled(texProj0))"), "the sky is scaled too");
		assertTrue(patched.contains("trimsgalore_scaled(texProj0) * end_portal_layer(float(i + 1))"), "so is every star layer");
		assertTrue(patched.contains("if (i + 1 < trimsgalore_layerRange().x || i + 1 > trimsgalore_layerRange().y)"), "the range skips layers");
		String vertex = VoidedShaderPatch.patchVertex(resource("/assets/minecraft/shaders/core/rendertype_end_portal.vsh")).orElseThrow();
		assertTrue(vertex.contains("in vec2 UV0;") && vertex.contains("texProj0 = vec4(UV0, 0.0, 1.0);"), vertex);
		assertTrue(vertex.contains("projection_from_position(gl_Position)"), "the screen position stays the default");
		assertTrue(VoidedShaderPatch.patchVertex("void main() {}").isEmpty());
	}
}
