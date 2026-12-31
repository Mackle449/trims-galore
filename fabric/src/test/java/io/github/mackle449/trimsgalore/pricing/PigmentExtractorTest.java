package io.github.mackle449.trimsgalore.pricing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.mackle449.trimsgalore.trim.Oklab;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javax.imageio.ImageIO;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class PigmentExtractorTest {
	private static final int[] EIGHT = {0xFF101010, 0xFF803020, 0xFFC08040, 0xFF30A050, 0xFF3060C0, 0xFF9050D0, 0xFFE0E0A0, 0xFFF8F8F8};

	private static double round(double v) {
		return Math.round(v * 1e5) / 1e5;
	}

	/** 4x4 pixels: each of the 8 colors twice. */
	private static int[] fourByFour(int[] colors) {
		int[] px = new int[16];
		for (int i = 0; i < 16; i++) {
			px[i] = colors[i % colors.length];
		}
		return px;
	}

	@Test
	void moddedMaterialsOffTakesNoModdedPigments() {
		ResourceLocation modded = ResourceLocation.fromNamespaceAndPath("somemod", "tin");
		PigmentTable empty = PigmentTable.of(java.util.List.of());
		org.junit.jupiter.api.Assertions.assertTrue(ModdedPigments.needsFallback(modded, empty));
		org.junit.jupiter.api.Assertions.assertFalse(ModdedPigments.needsFallback(ResourceLocation.fromNamespaceAndPath("trimsgalore", "dust"), empty));
		io.github.mackle449.trimsgalore.config.TrimsGaloreConfig.setModdedMaterialsInDust(false);
		try {
			org.junit.jupiter.api.Assertions.assertFalse(ModdedPigments.needsFallback(modded, empty));
		} finally {
			io.github.mackle449.trimsgalore.config.TrimsGaloreConfig.setModdedMaterialsInDust(true);
		}
	}

	@Test
	void eightColorsComeBackAsThemselvesSortedByLightness() {
		List<Pigment.Lab> shades = PigmentExtractor.extract(fourByFour(EIGHT)).orElseThrow();
		List<Pigment.Lab> expected = new ArrayList<>();
		for (int c : EIGHT) {
			double[] lab = Oklab.fromArgb(c);
			expected.add(new Pigment.Lab(round(lab[0]), round(lab[1]), round(lab[2])));
		}
		expected.sort(Comparator.comparingDouble(Pigment.Lab::l));
		assertEquals(expected, shades);
	}

	@Test
	void pngDecodesTheSameAsPixels() throws IOException {
		BufferedImage image = new BufferedImage(4, 8, BufferedImage.TYPE_INT_ARGB); // tall strip: first square frame only
		int[] px = fourByFour(EIGHT);
		image.setRGB(0, 0, 4, 4, px, 0, 4);
		image.setRGB(0, 4, 4, 4, new int[16], 0, 4);
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ImageIO.write(image, "png", out);
		assertEquals(PigmentExtractor.extract(px), PigmentExtractor.extract(out.toByteArray()));
	}

	@Test
	void threeColorsPadByInterpolation() {
		int[] three = {0xFF000000, 0xFF808080, 0xFFFFFFFF};
		List<Pigment.Lab> shades = PigmentExtractor.extract(fourByFour(three)).orElseThrow();
		assertEquals(Pigment.SHADES, shades.size());
		assertEquals(0.0, shades.get(0).l(), 1e-4);
		assertEquals(1.0, shades.get(7).l(), 1e-3);
		for (int i = 1; i < shades.size(); i++) {
			assertTrue(shades.get(i).l() >= shades.get(i - 1).l());
		}
	}

	@Test
	void transparentTextureHasNoPigment() {
		assertTrue(PigmentExtractor.extract(new int[16]).isEmpty());
		assertTrue(PigmentExtractor.extract(new int[] {0x7FFFFFFF}).isEmpty()); // alpha 127 is not opaque
	}

	@Test
	void manyColorsAreDeterministic() {
		int[] px = new int[16];
		for (int i = 0; i < 16; i++) {
			px[i] = 0xFF000000 | (i * 16) << 16 | (255 - i * 16) << 8 | (i % 4) * 60;
		}
		List<Pigment.Lab> a = PigmentExtractor.extract(px).orElseThrow();
		assertEquals(a, PigmentExtractor.extract(px).orElseThrow());
		assertEquals(Pigment.SHADES, a.size());
		assertEquals(new Pigment.Lab(0.56295, 0.03745, 0.10233), a.get(0));
		assertEquals(new Pigment.Lab(0.64054, -0.01906, -0.06316), a.get(3));
		assertEquals(new Pigment.Lab(0.84703, -0.22389, 0.1667), a.get(7));
	}

	@Test
	void malformedModelJsonGivesNoPigment() {
		java.util.Map<String, String> files = java.util.Map.of(
			"assets/m/items/x.json", "{\"model\":{\"type\":\"minecraft:model\",\"model\":\"m:item/x\"}}",
			"assets/m/models/item/x.json", "{\"parent\":null,\"textures\":{\"layer0\":{\"a\":1}}}");
		var item = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("m", "x");
		assertTrue(ModdedPigments.texture(item, path -> java.util.Optional.ofNullable(files.get(path)).map(String::getBytes)).isEmpty());
		assertTrue(ModdedPigments.texture(item, path -> java.util.Optional.of("{\"model\":{\"type\":5,\"model\":[]}}".getBytes())).isEmpty());
	}
}
