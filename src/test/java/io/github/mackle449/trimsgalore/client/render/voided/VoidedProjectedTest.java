package io.github.mackle449.trimsgalore.client.render.voided;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.mackle449.trimsgalore.client.render.IrisCompat;
import io.github.mackle449.trimsgalore.trim.StyleEffect.EndPortal.Background;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** Voided under a shader pack: which draws take the projected route, its screen coordinate and its painted texture. */
class VoidedProjectedTest {
	private static final int SIZE = VoidedStarField.SIZE;

	@Test
	void onlyWorldDrawsUnderAPackLeaveTheShader() {
		for (boolean gui : new boolean[] {false, true}) {
			for (boolean shadow : new boolean[] {false, true}) {
				assertEquals(VoidedRoute.SHADER, VoidedRoute.choose(IrisCompat.State.ABSENT, gui, shadow));
				assertEquals(VoidedRoute.SHADER, VoidedRoute.choose(IrisCompat.State.NO_PACK, gui, shadow));
			}
		}
		assertEquals(VoidedRoute.PROJECTED, VoidedRoute.choose(IrisCompat.State.PACK, false, false));
		assertEquals(VoidedRoute.SHADER, VoidedRoute.choose(IrisCompat.State.PACK, true, false));
		assertEquals(VoidedRoute.NONE, VoidedRoute.choose(IrisCompat.State.PACK, false, true));
		assertEquals(VoidedRoute.NONE, VoidedRoute.choose(IrisCompat.State.PACK, true, true), "the shadow map is orthographic");
	}

	@Test
	void screenCoordinateIsTheShadersProjection() {
		float tan = (float) Math.tan(Math.toRadians(70) / 2);
		float aspect = 16f / 9f;
		float[] uv = new float[2];
		VoidedProjection.screenUv(0, 0, -4, tan, aspect, uv);
		assertArrayEquals(new float[] {0.5f, 0.5f}, uv, 1e-6f);
		// The top right corner of the view at any depth is (1, 1).
		for (float depth : new float[] {1, 7}) {
			VoidedProjection.screenUv(depth * tan * aspect, depth * tan, -depth, tan, aspect, uv);
			assertArrayEquals(new float[] {1f, 1f}, uv, 1e-5f);
		}
		VoidedProjection.screenUv(1, 1, 2, tan, aspect, uv);
		assertTrue(Float.isFinite(uv[0]) && uv[0] > 0.5f && uv[1] > 0.5f, "behind the camera stays finite and unflipped");
	}

	/** A star texture with one lit texel, and a black sky. */
	private static VoidedStarField oneStar(int x, int y) {
		int[] stars = new int[256 * 256];
		Arrays.fill(stars, 0xFF000000);
		stars[y * 256 + x] = 0xFFFFFFFF;
		return new VoidedStarField(stars, 256, 256, new int[] {0xFF000000}, 1, 1);
	}

	/** A color array with every layer white, drawing the layers {@code min}-{@code max}. */
	private static float[] white(int min, int max, float speed) {
		float[] colors = new float[48];
		Arrays.fill(colors, 1f);
		return VoidedColors.withSettings(colors, speed, false, 1f, min, max, Background.SKY);
	}

	@Test
	void aStarLandsWhereTheShaderSamplesIt() {
		int starX = 40, starY = 200;
		VoidedStarField field = oneStar(starX, starY);
		int[] out = new int[SIZE * SIZE];
		for (int layer = 1; layer <= VoidedColors.STAR_LAYERS; layer++) {
			for (double time : new double[] {0, 0.3721}) {
				field.paint(white(layer, layer, 1f), time, out);
				int[] m = VoidedStarField.layerMatrix(layer);
				double[] offset = VoidedStarField.layerOffset(layer, time);
				double scale = Math.hypot(m[0], m[1]);
				// Painted texels are placed and shifted in whole texels: within a few of them, in star texture units.
				double tolerance = 3 * scale / SIZE + 0.5 / 256;
				int lit = 0;
				for (int py = 0; py < SIZE; py++) {
					for (int px = 0; px < SIZE; px++) {
						if ((out[py * SIZE + px] & 0xFFFFFF) == 0) {
							continue;
						}
						lit++;
						double u = (px + 0.5) / SIZE, v = (py + 0.5) / SIZE;
						double su = m[0] * u - m[1] * v + offset[0];
						double sv = m[1] * u + m[0] * v + offset[1];
						assertTrue(wrapped(su - (starX + 0.5) / 256) <= tolerance && wrapped(sv - (starY + 0.5) / 256) <= tolerance,
							"layer " + layer + " at " + time + ": painted texel " + px + "," + py + " samples " + su + "," + sv);
					}
				}
				int copies = m[0] * m[0] + m[1] * m[1];
				assertTrue(lit >= copies && lit <= copies * 9, "layer " + layer + ": " + lit + " texels for " + copies + " copies");
			}
		}
	}

	private static double wrapped(double d) {
		return Math.abs(d - Math.round(d));
	}

	@Test
	void layerRangeAndBlackColorsDrawNothingMore() {
		VoidedStarField field = oneStar(3, 5);
		int[] out = new int[SIZE * SIZE];
		field.paint(white(9, 3, 1f), 0.5, out);
		assertTrue(Arrays.stream(out).allMatch(argb -> argb == 0xFF000000), "min above max draws only the (black) sky");
		field.paint(VoidedColors.withSettings(new float[48], 1f, false, 1f, 1, 15, Background.END_SKY), 0.5, out);
		assertTrue(Arrays.stream(out).allMatch(argb -> argb == 0xFF000000), "black layer colors are black");
	}

	private static int[] texture(String path) throws IOException {
		try (InputStream in = VoidedProjectedTest.class.getResourceAsStream("/assets/minecraft/textures/" + path)) {
			var image = ImageIO.read(in);
			return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
		}
	}

	private static VoidedStarField vanillaField() throws IOException {
		int[] stars = texture("entity/end_portal/end_portal.png");
		int[] sky = texture("environment/end_sky.png");
		int starSide = (int) Math.sqrt(stars.length), skySide = (int) Math.sqrt(sky.length);
		return new VoidedStarField(stars, starSide, starSide, sky, skySide, skySide);
	}

	@Test
	void framesAreDeterministicAndDrift() throws IOException {
		VoidedStarField field = vanillaField();
		float[] colors = white(1, 15, 1f);
		for (int i = 0; i < 48; i++) {
			colors[i] = 0.2f;
		}
		int[] first = new int[SIZE * SIZE], again = new int[SIZE * SIZE], later = new int[SIZE * SIZE], fresh = new int[SIZE * SIZE];
		field.paint(colors, 0.25, first);
		long start = System.nanoTime();
		field.paint(colors, 0.26, later);
		System.out.println("[Voided projected] one repaint: " + (System.nanoTime() - start) / 1_000_000 + " ms");
		field.paint(colors, 0.25, again);
		vanillaField().paint(colors, 0.25, fresh);
		assertArrayEquals(first, again, "the same settings and time paint the same texture, whatever was painted between");
		assertArrayEquals(first, fresh);
		assertFalse(Arrays.equals(first, later), "stars drift with time");
		int[] still = new int[SIZE * SIZE];
		float[] stopped = colors.clone();
		stopped[48] = 0f;
		field.paint(stopped, 0.25, still);
		field.paint(stopped, 0.9, later);
		assertArrayEquals(still, later, "star speed 0 holds still");
	}

	@Test
	void theSkyBackgroundIsGrayAndEndSkyKeepsItsColors() throws IOException {
		VoidedStarField field = vanillaField();
		float[] colors = new float[48];
		colors[0] = colors[1] = colors[2] = 1f; // only the sky has a color
		int[] gray = new int[SIZE * SIZE], colored = new int[SIZE * SIZE];
		field.paint(VoidedColors.withSettings(colors, 1f, false, 1f, 2, 1, Background.SKY), 0, gray);
		field.paint(VoidedColors.withSettings(colors, 1f, false, 1f, 2, 1, Background.END_SKY), 0, colored);
		// Every gray texel is a gray painted through the pack's inverse (which isn't gray itself: the pack's fog is blue).
		Set<Integer> grays = IntStream.rangeClosed(0, 4095)
			.mapToObj(i -> VoidedPackColor.paint(i / 4095f, i / 4095f, i / 4095f)).collect(Collectors.toSet());
		assertTrue(Arrays.stream(gray).allMatch(grays::contains));
		assertFalse(Arrays.equals(gray, colored));
		// Painted through the pack's inverse.
		int sample = texture("environment/end_sky.png")[0];
		int expected = VoidedPackColor.paint(((sample >> 16) & 0xFF) / 255f, ((sample >> 8) & 0xFF) / 255f, (sample & 0xFF) / 255f);
		assertEquals(expected, colored[0]);
	}

	@Test
	void theBlackVoidIsThePacksFogAndWhatItCantShowClamps() {
		assertArrayEquals(new double[] {4.66, 5.51, 7.14}, VoidedPackColor.shown(0, 0, 0), 0.05);
		assertEquals(0xFF000000, VoidedPackColor.paint(0f, 0f, 0f));
		assertEquals(0xFFFFFFFF, VoidedPackColor.paint(1f, 1f, 1f));
		assertEquals(0xFFFFFFFF, VoidedPackColor.paint(1.5f, 2f, 1.5f));
		assertEquals(201.5, VoidedPackColor.shown(255, 255, 255)[1], 0.5);
	}

	@Test
	void paintedColorsShowAsWanted() {
		int[] values = {10, 16, 23, 40, 64, 96, 140, 180};
		for (int r : values) {
			for (int g : values) {
				for (int b : values) {
					double[] painted = VoidedPackColor.painted(r, g, b);
					double[] shown = VoidedPackColor.shown(painted[0], painted[1], painted[2]);
					boolean reachable = Arrays.stream(painted).allMatch(c -> c > 0.01 && c < 254.99);
					if (reachable) {
						assertArrayEquals(new double[] {r, g, b}, shown, 0.5, r + "," + g + "," + b);
					}
					if (r == g && g == b) {
						assertTrue(reachable, "every gray here can be shown: " + r);
					}
				}
			}
		}
		// Through the table, rounded to whole painted values: the dim sky tints and a light background.
		for (int[] wanted : new int[][] {{5, 2, 23}, {3, 12, 21}, {16, 19, 20}, {23, 4, 0}, {60, 60, 70}, {180, 175, 160}}) {
			int argb = VoidedPackColor.paint(wanted[0] / 255f, wanted[1] / 255f, wanted[2] / 255f);
			double[] shown = VoidedPackColor.shown((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF);
			double[] floor = VoidedPackColor.shown(0, 0, 0);
			for (int c = 0; c < 3; c++) {
				assertEquals(Math.max(wanted[c], floor[c]), shown[c], 2.5, Arrays.toString(wanted) + " shows " + Arrays.toString(shown));
			}
		}
	}
}
