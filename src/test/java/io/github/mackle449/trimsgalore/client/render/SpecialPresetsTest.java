package io.github.mackle449.trimsgalore.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.mackle449.trimsgalore.client.render.lava.LavaAnimation;
import io.github.mackle449.trimsgalore.client.render.lava.LavaShading;
import io.github.mackle449.trimsgalore.client.render.voided.VoidedColors;
import io.github.mackle449.trimsgalore.client.render.voided.VoidedShaderPatch;
import io.github.mackle449.trimsgalore.trim.StyleEffect;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.imageio.ImageIO;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

/**
 * Special presets against the workbench (v96: {@code RAINBOW8}, {@code uncPulse}, {@code texPal}, {@code uncPreset}).
 * Vanilla palettes, textures and the end portal shader are read from the Minecraft client jar on the test classpath,
 * never copied here; the pinned numbers are the workbench's outputs.
 */
class SpecialPresetsTest {
	private static final int[][] RAINBOW8 = {
		{237, 118, 103}, {206, 146, 0}, {124, 177, 69}, {0, 187, 167}, {0, 171, 237}, {151, 142, 247}, {216, 119, 192}, {237, 118, 103}};

	@Test
	void rainbow8MatchesTheWorkbench() {
		assertPalette(RAINBOW8, SpecialPresets.RAINBOW8, 1);
	}

	@Test
	void rainbowPulseMatchesTheWorkbench() throws IOException {
		RainbowPulse pulse = new RainbowPulse(vanillaMaterials());
		TrimPalette rainbow = SpecialPresets.RAINBOW8;
		assertPalette(flat(99, 62, 81), pulse.palette(rainbow, 0), 1);
		assertPalette(new int[][] {{255, 145, 125}, {255, 134, 114}, {237, 118, 103}, {204, 106, 91}, {183, 98, 85}, {162, 93, 83},
			{130, 81, 73}, {99, 70, 64}}, pulse.palette(rainbow, 20), 1);
		assertPalette(flat(83, 42, 32), pulse.palette(rainbow, 40), 1);
		assertPalette(new int[][] {{199, 255, 244}, {97, 237, 208}, {0, 187, 167}, {0, 151, 154}, {0, 120, 143}, {0, 101, 121},
			{0, 81, 96}, {0, 60, 72}}, pulse.palette(rainbow, 140), 1);
		assertPalette(flat(52, 87, 138), pulse.palette(rainbow, 200), 1);
		// One loop is 280 ticks.
		assertEquals(pulse.palette(rainbow, 20), pulse.palette(rainbow, 300));
	}

	@Test
	void texturePaletteBinsByValueAndFillsEmptyBandsFromNeighbours() {
		// Bands: v 1 -> 0, v 0.5 -> round(3.5) = 4, v 0 -> 7; two texels in band 0 average in OKLab.
		int white = 0xFFFFFFFF;
		int black = 0xFF000000;
		int red = 0xFFFF0000;
		int[][] frames = {{white, black}, {red, white}};
		float[][] values = {{1f, 0f}, {0.5f, 1f}};
		TrimPalette p = SpecialPresets.texturePalette(frames, values);
		assertEquals(white, p.color(0));
		assertEquals(red, p.color(4));
		assertEquals(black, p.color(7));
		// Empty bands copy the nearest filled band below (lower index), else above.
		for (int k : new int[] {1, 2, 3}) {
			assertEquals(white, p.color(k), "band " + k);
		}
		assertEquals(red, p.color(5));
		assertEquals(red, p.color(6));
		// Only a dark band filled: the lighter bands take it from above.
		TrimPalette dark = SpecialPresets.texturePalette(new int[][] {{black}}, new float[][] {{0f}});
		for (int k = 0; k < 8; k++) {
			assertEquals(black, dark.color(k));
		}
		// The OKLab mean of a band, not the sRGB mean.
		TrimPalette mixed = SpecialPresets.texturePalette(new int[][] {{white, black}}, new float[][] {{0.5f, 0.5f}});
		double[] q = SpecialPresets.oklab(mixed.color(4));
		assertEquals(0.5, q[0], 0.01);
	}

	@Test
	void vanillaTexturePalettesMatchTheWorkbench() throws IOException {
		assertPalette(new int[][] {{240, 202, 91}, {234, 181, 76}, {229, 162, 63}, {223, 142, 49}, {218, 122, 36}, {211, 102, 23},
			{205, 82, 14}, {200, 69, 9}}, animation("block/lava_flow", 3).texturePalette(), 3);
		assertPalette(new int[][] {{172, 87, 231}, {162, 74, 228}, {152, 60, 224}, {139, 45, 219}, {124, 31, 214}, {107, 18, 206},
			{85, 6, 193}, {63, 0, 174}}, animation("block/nether_portal", 1).texturePalette(), 3);
	}

	@Test
	void voidedPresetPaletteAndLayerColorsMatchTheWorkbench() throws IOException {
		float[] vanilla;
		try (InputStream in = SpecialPresetsTest.class.getResourceAsStream("/assets/minecraft/shaders/core/rendertype_end_portal.fsh")) {
			assertTrue(in != null, "vanilla end portal shader not on the test classpath");
			vanilla = VoidedShaderPatch.vanillaColors(new String(in.readAllBytes(), StandardCharsets.UTF_8)).orElseThrow();
		}
		TrimPalette preset = SpecialPresets.voidedPalette(vanilla);
		assertPalette(new int[][] {{192, 255, 228}, {245, 213, 255}, {243, 247, 255}, {195, 214, 255}, {189, 214, 255}, {196, 255, 234},
			{142, 255, 253}, {123, 242, 255}}, preset, 1);
		StyleEffect.EndPortal settings = (StyleEffect.EndPortal) SpecialPresets.settings(new StyleEffect.EndPortal(0.5f));
		assertEquals(SpecialPresets.VOIDED_BRIGHTNESS, settings.brightness());
		assertEquals(2f, StyleEffect.EndPortal.DEFAULT_BRIGHTNESS);
		// Workbench pin taken at brightness 2 (the standard default); the special preset itself is 1 (user 2026-11-22).
		float[] layers = VoidedColors.layerColors(preset, vanilla, StyleEffect.EndPortal.DEFAULT_BRIGHTNESS);
		double[][] expected = {{0.0439, 0.1968, 0.2216}, {0.038, 0.1703, 0.1918}, {0.055, 0.2034, 0.1998}, {0.0621, 0.2297, 0.2256}};
		for (int i = 0; i < expected.length; i++) {
			for (int c = 0; c < 3; c++) {
				assertEquals(expected[i][c], layers[i * 3 + c], 0.002, "layer " + i + " channel " + c);
			}
		}
		// Brightness 8 on the brightest vanilla layer still encodes without clipping.
		float[] max = VoidedColors.layerColors(preset, vanilla, StyleEffect.EndPortal.MAX_BRIGHTNESS);
		float[] decoded = VoidedColors.decode(VoidedColors.encode(max));
		for (int i = 0; i < max.length; i++) {
			assertTrue(max[i] < VoidedColors.RANGE, "channel " + i + " under the range");
			assertEquals(max[i], decoded[i], VoidedColors.RANGE / 65535.0, "channel " + i);
		}
	}

	@Test
	void presetSettingsPerStyle() {
		StyleEffect.Slime slime = (StyleEffect.Slime) SpecialPresets.settings(new StyleEffect.Slime(80, 16f, 0.5f));
		assertEquals(new StyleEffect.Slime(80, 16f, 0f, StyleEffect.Slime.Shape.SAW, 1f), slime);
		StyleEffect.Magmatic magmatic = new StyleEffect.Magmatic();
		StyleEffect.AnimatedTexture gateway = new StyleEffect.AnimatedTexture(Identifier.withDefaultNamespace("block/nether_portal"), 1f, 11);
		assertEquals(magmatic, SpecialPresets.settings(magmatic));
		assertEquals(LavaShading.Range.FULL, SpecialPresets.range(magmatic, true), "special Magmatic spans 0 to 7");
		assertEquals(LavaShading.Range.MAGMATIC, SpecialPresets.range(magmatic, false));
		assertEquals(LavaShading.Range.FULL, SpecialPresets.range(gateway, true), "special Gateway = the Gateway defaults");
		assertEquals(LavaShading.Range.FULL, SpecialPresets.range(gateway, false));
	}

	// ---- helpers ----

	private static int[][] flat(int r, int g, int b) {
		int[][] out = new int[8][];
		Arrays.fill(out, new int[] {r, g, b});
		return out;
	}

	private static void assertPalette(int[][] expected, TrimPalette actual, int tolerance) {
		for (int k = 0; k < 8; k++) {
			int argb = actual.color(k);
			int[] rgb = {(argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF};
			for (int c = 0; c < 3; c++) {
				assertEquals(expected[k][c], rgb[c], tolerance, "shade " + k + " channel " + c + ": " + Arrays.toString(rgb));
			}
		}
	}

	private static BufferedImage image(String path) throws IOException {
		try (InputStream in = SpecialPresetsTest.class.getResourceAsStream(path)) {
			assertTrue(in != null, path + " not on the test classpath");
			return ImageIO.read(in);
		}
	}

	/** The vanilla material palettes in the workbench's order (the game's own copies). */
	static List<TrimPalette> vanillaMaterials() throws IOException {
		List<TrimPalette> out = new ArrayList<>();
		for (String m : SpecialPresets.MATERIALS) {
			Identifier id = SpecialPresets.materialPalette(m);
			BufferedImage image = image("/assets/" + id.getNamespace() + "/textures/palettes/" + id.getPath() + ".png");
			int[] colors = new int[8];
			for (int i = 0; i < 8; i++) {
				colors[i] = image.getRGB(i, 0) | 0xFF000000;
			}
			out.add(TrimPalette.of(colors));
		}
		return out;
	}

	/** A vanilla animated texture as the game's loader reads it (square frames, Rec.709 luma, frames in order). */
	private static LavaAnimation animation(String texture, int frametime) throws IOException {
		BufferedImage image = image("/assets/minecraft/textures/" + texture + ".png");
		int w = image.getWidth();
		int count = image.getHeight() / w;
		float[][] luma = new float[count][w * w];
		int[][] colors = new int[count][w * w];
		for (int f = 0; f < count; f++) {
			for (int y = 0; y < w; y++) {
				for (int x = 0; x < w; x++) {
					int argb = image.getRGB(x, f * w + y);
					colors[f][y * w + x] = argb | 0xFF000000;
					luma[f][y * w + x] = 0.2126f * ((argb >> 16) & 0xFF) + 0.7152f * ((argb >> 8) & 0xFF) + 0.0722f * (argb & 0xFF);
				}
			}
		}
		int[] order = new int[count];
		int[] durations = new int[count];
		for (int i = 0; i < count; i++) {
			order[i] = i;
			durations[i] = frametime;
		}
		return new LavaAnimation(w, w, luma, colors, order, durations);
	}
}
