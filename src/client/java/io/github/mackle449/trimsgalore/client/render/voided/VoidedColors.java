package io.github.mackle449.trimsgalore.client.render.voided;

import io.github.mackle449.trimsgalore.client.render.BlendPaletteResolver;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import net.minecraft.util.ARGB;

/**
 * Voided's 16 end-portal layer colors from a trim palette (user, 2026-11-10, "option A"; the workbench mockup's
 * {@code epTints}, v31): layer {@code i} takes palette shade {@code round(7 - i*7/15)} (back layers dark, front layers
 * light) in linear RGB, scaled so its strongest channel equals the strongest channel of vanilla's color for that
 * layer, times the style's {@code brightness}. (v29 matched luminance, which over-drove red palettes.) A black shade
 * keeps the vanilla color. Special trims pass their preset palette (vanilla's colors normalized,
 * {@code SpecialPresets.voidedPalette}). Pure.
 */
public final class VoidedColors {
	/** Layer colors in vanilla's shader (the sky plus 15 star layers share 16 colors). */
	public static final int LAYERS = 16;
	/**
	 * Encoded channel range: values are stored as {@code v / RANGE} in 16 bits. Brightness up to
	 * {@code EndPortal.MAX_BRIGHTNESS} (8) times a peak channel up to 1 stays under it; step 8 / 65535 (about 1.2e-4).
	 */
	public static final int RANGE = 8;
	/** Texels in the encoded color strip: hi and lo byte per layer. */
	public static final int TEXELS = LAYERS * 2;

	private VoidedColors() {
	}

	/** The palette index layer {@code i} takes: {@code round(7 - i*7/15)} (nearest layer shade 0, farthest 7). */
	public static int shadeIndex(int layer) {
		return shadeIndex(layer, 0, 7);
	}

	/**
	 * The palette index layer {@code i} takes when the nearest layer (15) shows shade {@code nearest} and the farthest
	 * (0) shows {@code farthest}: {@code round(farthest + i * (nearest - farthest) / 15)}, either order. At 0 and 7 this is
	 * {@code round(7 - i*7/15)}.
	 */
	public static int shadeIndex(int layer, int nearest, int farthest) {
		return (int) Math.round(farthest + layer * (nearest - farthest) / 15.0);
	}

	/**
	 * The 16 layer colors (48 floats, linear RGB) for {@code palette}, given vanilla's ({@code vanilla}, 48 floats) and
	 * the style's {@code brightness} (1 = vanilla's peak channel per layer).
	 */
	public static float[] layerColors(TrimPalette palette, float[] vanilla, float brightness) {
		return layerColors(palette, vanilla, brightness, 0, 7);
	}

	/** As above with the nearest and farthest layer shades of the style ({@link #shadeIndex(int, int, int)}). */
	public static float[] layerColors(TrimPalette palette, float[] vanilla, float brightness, int nearest, int farthest) {
		float[] out = new float[LAYERS * 3];
		for (int i = 0; i < LAYERS; i++) {
			int argb = palette.color(shadeIndex(i, nearest, farthest));
			double r = BlendPaletteResolver.srgbToLinear(ARGB.red(argb));
			double g = BlendPaletteResolver.srgbToLinear(ARGB.green(argb));
			double b = BlendPaletteResolver.srgbToLinear(ARGB.blue(argb));
			double peak = Math.max(r, Math.max(g, b));
			if (peak <= 1e-6) {
				System.arraycopy(vanilla, i * 3, out, i * 3, 3);
				continue;
			}
			double k = Math.max(vanilla[i * 3], Math.max(vanilla[i * 3 + 1], vanilla[i * 3 + 2])) * brightness / peak;
			out[i * 3] = (float) (r * k);
			out[i * 3 + 1] = (float) (g * k);
			out[i * 3 + 2] = (float) (b * k);
		}
		return out;
	}

	/**
	 * The color strip the patched shader reads ({@link VoidedShaderPatch}): {@link #TEXELS} opaque ARGB texels, layer
	 * {@code i} at {@code 2i} (high byte of {@code round(v / RANGE * 65535)} per channel) and {@code 2i + 1} (low byte).
	 */
	public static int[] encode(float[] colors) {
		int[] out = new int[TEXELS];
		for (int i = 0; i < LAYERS; i++) {
			int[] hi = new int[3];
			int[] lo = new int[3];
			for (int c = 0; c < 3; c++) {
				int q = (int) Math.round(Math.clamp(colors[i * 3 + c] / RANGE, 0.0, 1.0) * 65535.0);
				hi[c] = q >> 8;
				lo[c] = q & 0xFF;
			}
			out[i * 2] = ARGB.color(255, hi[0], hi[1], hi[2]);
			out[i * 2 + 1] = ARGB.color(255, lo[0], lo[1], lo[2]);
		}
		return out;
	}

	/** What the shader decodes from {@link #encode}d texels (for tests). */
	public static float[] decode(int[] texels) {
		float[] out = new float[LAYERS * 3];
		for (int i = 0; i < LAYERS; i++) {
			int hi = texels[i * 2];
			int lo = texels[i * 2 + 1];
			int[] his = {ARGB.red(hi), ARGB.green(hi), ARGB.blue(hi)};
			int[] los = {ARGB.red(lo), ARGB.green(lo), ARGB.blue(lo)};
			for (int c = 0; c < 3; c++) {
				out[i * 3 + c] = (float) ((his[c] * 256 + los[c]) / 65535.0 * RANGE);
			}
		}
		return out;
	}
}
