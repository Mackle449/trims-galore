package io.github.mackle449.trimsgalore.client.station;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.mackle449.trimsgalore.client.render.design.DesignShader;
import io.github.mackle449.trimsgalore.trim.Cells;
import io.github.mackle449.trimsgalore.trim.PieceRegions;
import io.github.mackle449.trimsgalore.trim.TrimDesign;
import java.io.IOException;
import java.io.InputStream;
import java.util.Optional;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class VanillaDesignsTest {
	private static final int[] KEYS = IntStream.range(0, 8).map(DesignShader::argb).toArray();

	@Test
	void theEightKeyColorsBecomeTheirPinnedShades() {
		int[] pixels = new int[Cells.COUNT];
		for (int shade = 0; shade < 8; shade++) {
			pixels[10 * Cells.WIDTH + 8 + shade] = KEYS[shade]; // helmet front, row 10
		}
		pixels[11 * Cells.WIDTH + 8] = 0xFFD0D0D0; // not a key: nearest is shade 0 (224) over shade 1 (192)
		pixels[11 * Cells.WIDTH + 9] = 0x00E0E0E0; // transparent
		pixels[0] = KEYS[3]; // outside every piece region
		Cells cells = VanillaDesigns.convert(Cells.WIDTH, Cells.HEIGHT, pixels, KEYS, 1);
		for (int shade = 0; shade < 8; shade++) {
			assertEquals(Cells.pinned(shade), cells.get(8 + shade, 10), "shade " + shade);
		}
		assertEquals(Cells.pinned(0), cells.get(8, 11));
		assertEquals(Cells.EMPTY, cells.get(9, 11));
		assertEquals(Cells.EMPTY, cells.get(0, 0));
		assertEquals(Cells.EMPTY, VanillaDesigns.convert(Cells.WIDTH, Cells.HEIGHT, pixels, KEYS, 2).get(8, 10),
			"layer 2 has no head region");
	}

	@Test
	void aLargerTextureIsReadCellByCell() {
		int[] pixels = new int[Cells.COUNT * 4];
		pixels[(10 * 2 + 1) * Cells.WIDTH * 2 + 8 * 2 + 1] = KEYS[5];
		assertEquals(Cells.pinned(5), VanillaDesigns.convert(128, 64, pixels, KEYS, 1).get(8, 10));
		assertTrue(VanillaDesigns.convert(100, 50, new int[5000], KEYS, 1).isEmpty());
	}

	/** Against the client jar's own textures: valid, and the design's base equals the pattern's base inside the pieces. */
	@Test
	void aLoadedVanillaDesignValidatesAndDrawsLikeThePattern() throws IOException {
		for (String pattern : new String[] {"coast", "silence", "ward", "vex"}) {
			int[] source1 = texture("humanoid", pattern);
			int[] source2 = texture("humanoid_leggings", pattern);
			TrimDesign design = new TrimDesign(Optional.of(pattern),
				VanillaDesigns.convert(Cells.WIDTH, Cells.HEIGHT, source1, KEYS, 1),
				VanillaDesigns.convert(Cells.WIDTH, Cells.HEIGHT, source2, KEYS, 2));
			assertTrue(design.validate().isSuccess(), pattern);
			for (int layer = 1; layer <= 2; layer++) {
				int[] source = layer == 1 ? source1 : source2;
				int[] shaded = DesignShader.shade(design.layer(layer), layer);
				for (PieceRegions.Region r : PieceRegions.all()) {
					if (r.layer() != layer) {
						continue;
					}
					for (int y = r.y(); y < r.y() + r.h(); y++) {
						for (int x = r.x(); x < r.x() + r.w(); x++) {
							int i = y * Cells.WIDTH + x;
							int expected = (source[i] >>> 24) == 0 ? 0 : source[i];
							assertEquals(expected, shaded[i], pattern + " layer " + layer + " at " + x + "," + y);
						}
					}
				}
			}
		}
	}

	private static int[] texture(String folder, String pattern) throws IOException {
		String path = "/assets/minecraft/textures/trims/entity/" + folder + "/" + pattern + ".png";
		try (InputStream in = VanillaDesignsTest.class.getResourceAsStream(path)) {
			assertNotNull(in, path + " not on the test classpath");
			try (NativeImage image = NativeImage.read(in)) {
				int[] argb = new int[Cells.COUNT];
				for (int i = 0; i < argb.length; i++) {
					argb[i] = image.getPixel(i % Cells.WIDTH, i / Cells.WIDTH);
				}
				return argb;
			}
		}
	}
}
