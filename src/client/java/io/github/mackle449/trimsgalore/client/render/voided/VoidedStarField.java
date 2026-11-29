package io.github.mackle449.trimsgalore.client.render.voided;

import io.github.mackle449.trimsgalore.trim.StyleEffect.EndPortal.Background;
import java.util.Arrays;
import net.minecraft.util.ARGB;

/**
 * What vanilla's end portal shader draws over the screen, painted on the CPU into one square texture that repeats
 * ({@link VoidedProjected}, under shader packs): the sky sample times layer color 0, plus star layer {@code l} (1-15) of
 * the end portal texture times layer color {@code l - 1}, each layer scaled, rotated, offset and drifting as in the
 * shader. The texture covers one unit of the star coordinate (a screen, before the star scale, which the vertex UVs
 * apply). To repeat seamlessly each layer's rotation and scale is rounded to a whole-number matrix, so angles and sizes
 * are close to vanilla's, not equal. Deterministic. Pure.
 *
 * <p>Painting is cheap because only lit star texels are drawn: their places are worked out once, and a layer's drift is
 * a whole-texel shift of them.
 */
final class VoidedStarField {
	/** The painted texture's side (a power of two). */
	static final int SIZE = 512;
	/**
	 * {@code {color wanted on screen, value to paint}} (0-255), straight lines between: Complementary raises the emissive
	 * entity program's color to 1.5, takes it as linear light and tone maps it, which brightens dark colors (by
	 * calculation a 10 painted as is would show as about 60). Calculated for its default tone settings on grays; nothing
	 * above 206 can be shown. <b>In game it takes too much off the darks</b> (client run 2026-11-28): dim background
	 * tints and faint stars come out nearly black.
	 */
	static final double[][] PACK_CURVE = {
		{0, 0}, {2, 0.3}, {4, 0.8}, {6, 1.5}, {10, 2.9}, {14, 4.4}, {20, 6.9}, {28, 10.7}, {38, 16.1}, {50, 23.5},
		{64, 32.8}, {90, 51.8}, {128, 89.8}, {150, 119}, {170, 155}, {185, 191}, {200, 234}, {206, 255}, {255, 255}};
	/** Star texels no brighter than this (0-255, strongest channel) are left out: too faint to show. */
	static final int FAINT = 8;

	private static final int MASK = SIZE - 1;
	private static final int SHIFT = Integer.numberOfTrailingZeros(SIZE);
	/** {@link #painted} for 4096 steps of a color channel. */
	private static final int[] OUTPUT = output();

	/**
	 * One star layer: the whole-number matrix {@code [[a, -b], [b, a]]} from texture coordinate to star texture
	 * coordinate, and the lit texels at offset zero ({@code at} = texel index, {@code star} = index into the lit colors).
	 */
	private record Layer(int a, int b, float weight, int[] at, int[] star) {
	}

	private final Layer[] layers = new Layer[VoidedColors.STAR_LAYERS];
	/** Lit star texel colors, 0-1, three per star. */
	private final float[] starRgb;
	private final int[] sky;
	private final int skyWidth;
	private final int skyHeight;
	private final float[] sum = new float[SIZE * SIZE * 3];

	/** From the end portal star texture and the end sky texture (ARGB, row-major, as read from the resources). */
	VoidedStarField(int[] stars, int starWidth, int starHeight, int[] sky, int skyWidth, int skyHeight) {
		this.sky = sky.clone();
		this.skyWidth = skyWidth;
		this.skyHeight = skyHeight;
		int lit = 0;
		int[] texel = new int[stars.length];
		for (int i = 0; i < stars.length; i++) {
			if (Math.max(ARGB.red(stars[i]), Math.max(ARGB.green(stars[i]), ARGB.blue(stars[i]))) > FAINT) {
				texel[lit++] = i;
			}
		}
		starRgb = new float[lit * 3];
		for (int s = 0; s < lit; s++) {
			int argb = stars[texel[s]];
			starRgb[s * 3] = ARGB.red(argb) / 255f;
			starRgb[s * 3 + 1] = ARGB.green(argb) / 255f;
			starRgb[s * 3 + 2] = ARGB.blue(argb) / 255f;
		}
		for (int l = 1; l <= layers.length; l++) {
			layers[l - 1] = layer(l, Arrays.copyOf(texel, lit), starWidth, starHeight);
		}
	}

	/** Vanilla's scale of star layer {@code l} (star texture repeats per unit of star coordinate). */
	static double layerScale(int l) {
		return 4.5 - l / 4.0;
	}

	/** The whole-number matrix {@code {a, b}} nearest vanilla's scale and rotation of star layer {@code l}. */
	static int[] layerMatrix(int l) {
		double angle = Math.toRadians((l * l * 4321.0 + l * 9.0) * 2.0);
		return new int[] {(int) Math.round(layerScale(l) * Math.cos(angle)), (int) Math.round(layerScale(l) * Math.sin(angle))};
	}

	/** Vanilla's star texture offset of layer {@code l} at {@code time} (its {@code GameTime} times the star speed). */
	static double[] layerOffset(int l, double time) {
		return new double[] {0.5 * 17.0 / l + 0.25, 0.5 * (2.0 + l / 1.5) * (time * 1.5) + 0.25};
	}

	/** Places every lit texel of layer {@code l} at offset zero: each shows {@code a*a + b*b} times across the texture. */
	private static Layer layer(int l, int[] texels, int width, int height) {
		int[] m = layerMatrix(l);
		int a = m[0], b = m[1];
		int copies = a * a + b * b;
		// The copies: the whole-number points mapped back, distinct modulo 1 (in units of 1 / copies).
		int[][] repeat = new int[copies][];
		boolean[] seen = new boolean[copies * copies];
		int found = 0;
		for (int kx = 0; kx < copies; kx++) {
			for (int ky = 0; ky < copies; ky++) {
				int x = Math.floorMod(a * kx + b * ky, copies);
				int y = Math.floorMod(-b * kx + a * ky, copies);
				if (!seen[x * copies + y]) {
					seen[x * copies + y] = true;
					repeat[found++] = new int[] {x, y};
				}
			}
		}
		// A star texel's side in painted texels; a smaller one still gets a texel, dimmed.
		double side = SIZE / (Math.sqrt(copies) * width);
		int footprint = Math.max(1, (int) Math.round(side));
		float weight = (float) Math.min(1.0, side);
		int[] at = new int[texels.length * found * footprint * footprint];
		int[] star = new int[at.length];
		int n = 0;
		for (int s = 0; s < texels.length; s++) {
			double u = (texels[s] % width + 0.5) / width;
			double v = (texels[s] / width + 0.5) / height;
			double x = (a * u + b * v) / copies;
			double y = (-b * u + a * v) / copies;
			for (int c = 0; c < found; c++) {
				double tx = x + repeat[c][0] / (double) copies;
				double ty = y + repeat[c][1] / (double) copies;
				int px = (int) Math.floor((tx - Math.floor(tx)) * SIZE) - (footprint - 1) / 2;
				int py = (int) Math.floor((ty - Math.floor(ty)) * SIZE) - (footprint - 1) / 2;
				for (int dy = 0; dy < footprint; dy++) {
					for (int dx = 0; dx < footprint; dx++) {
						at[n] = (((py + dy) & MASK) << SHIFT) | ((px + dx) & MASK);
						star[n++] = s;
					}
				}
			}
		}
		return new Layer(a, b, weight, at, star);
	}

	/**
	 * Paints {@code out} ({@link #SIZE} squared, opaque ARGB, row 0 at v = 0) for a Voided color array
	 * ({@link VoidedColors#withSettings}: layer colors, star speed, layer range, background; the anchor and star scale are
	 * the vertex UVs' business) at {@code gameTime} (vanilla's: the day's fraction, 0-1).
	 */
	void paint(float[] colors, double gameTime, int[] out) {
		float speed = colors[VoidedColors.LAYERS * 3];
		int min = Math.clamp(Math.round(colors[VoidedColors.LAYERS * 3 + 3]), 1, VoidedColors.STAR_LAYERS);
		int max = Math.clamp(Math.round(colors[VoidedColors.LAYERS * 3 + 4]), 1, VoidedColors.STAR_LAYERS);
		boolean gray = Math.round(colors[VoidedColors.LAYERS * 3 + 5]) != Background.END_SKY.ordinal();
		paintSky(colors, gray);
		for (int l = min; l <= max; l++) {
			Layer layer = layers[l - 1];
			float r = colors[(l - 1) * 3] * layer.weight;
			float g = colors[(l - 1) * 3 + 1] * layer.weight;
			float b = colors[(l - 1) * 3 + 2] * layer.weight;
			if (r <= 0 && g <= 0 && b <= 0) {
				continue;
			}
			// The offset moved into texture coordinates: -inverse(matrix) * offset, as whole texels.
			double[] offset = layerOffset(l, gameTime * speed);
			int copies = layer.a * layer.a + layer.b * layer.b;
			double sx = -(layer.a * offset[0] + layer.b * offset[1]) / copies;
			double sy = -(-layer.b * offset[0] + layer.a * offset[1]) / copies;
			int dx = (int) Math.round((sx - Math.floor(sx)) * SIZE) & MASK;
			int dy = (int) Math.round((sy - Math.floor(sy)) * SIZE) & MASK;
			int[] at = layer.at;
			int[] star = layer.star;
			for (int i = 0; i < at.length; i++) {
				int x = ((at[i] & MASK) + dx) & MASK;
				int y = ((at[i] >> SHIFT) + dy) & MASK;
				int to = ((y << SHIFT) | x) * 3;
				int from = star[i] * 3;
				sum[to] += starRgb[from] * r;
				sum[to + 1] += starRgb[from + 1] * g;
				sum[to + 2] += starRgb[from + 2] * b;
			}
		}
		for (int i = 0; i < SIZE * SIZE; i++) {
			out[i] = 0xFF000000 | out(sum[i * 3]) << 16 | out(sum[i * 3 + 1]) << 8 | out(sum[i * 3 + 2]);
		}
	}

	/** The sky sample times layer color 0, gray (Rec.709) on the {@code sky} background. */
	private void paintSky(float[] colors, boolean gray) {
		for (int y = 0; y < SIZE; y++) {
			int row = y * skyHeight / SIZE * skyWidth;
			for (int x = 0; x < SIZE; x++) {
				int argb = sky[row + x * skyWidth / SIZE];
				float r = ARGB.red(argb) / 255f, g = ARGB.green(argb) / 255f, b = ARGB.blue(argb) / 255f;
				if (gray) {
					r = g = b = (float) VoidedColors.skyGray(r, g, b);
				}
				int to = ((y << SHIFT) | x) * 3;
				sum[to] = r * colors[0];
				sum[to + 1] = g * colors[1];
				sum[to + 2] = b * colors[2];
			}
		}
	}

	private static int out(float v) {
		return OUTPUT[(int) (Math.min(v, 1f) * (OUTPUT.length - 1) + 0.5f)];
	}

	/** The value to paint (0-255) for a color channel meant to show as {@code shown} (0-255): {@link #PACK_CURVE}. */
	static double painted(double shown) {
		int i = 1;
		while (i < PACK_CURVE.length - 1 && PACK_CURVE[i][0] < shown) {
			i++;
		}
		double[] a = PACK_CURVE[i - 1], b = PACK_CURVE[i];
		return a[1] + (b[1] - a[1]) * Math.clamp((shown - a[0]) / (b[0] - a[0]), 0.0, 1.0);
	}

	private static int[] output() {
		int[] table = new int[4096];
		for (int i = 0; i < table.length; i++) {
			table[i] = (int) Math.round(painted(i * 255.0 / (table.length - 1)));
		}
		return table;
	}
}
