package io.github.mackle449.trimsgalore.client.render.voided;

import io.github.mackle449.trimsgalore.client.render.BlendPaletteResolver;
import io.github.mackle449.trimsgalore.trim.StyleEffect.EndPortal.Background;
import io.github.mackle449.trimsgalore.trim.StyleEffect.EndPortal.StarBlend;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import net.minecraft.util.FastColor;

/**
 * Voided's 16 end-portal layer colors from a trim palette (user, 2026-11-10, "option A"; the workbench mockup's
 * {@code epTints}, v31): layer {@code i} takes palette shade {@code round(7 - i*7/15)} (back layers dark, front layers
 * light) in linear RGB, scaled so its strongest channel equals the strongest channel of vanilla's color for that
 * layer, times the style's {@code brightness}. (v29 matched luminance, which over-drove red palettes.) Vanilla's colors
 * give a trim its intensity only, never its hue (user, 2026-11-26): a black shade is black, and on the standard
 * {@code sky} background the shader draws the sky texture in gray ({@link #skyGray}); {@code end_sky} keeps vanilla's
 * purple. Special trims are plain settings: the preset palette (vanilla's colors normalized,
 * {@code SpecialPresets.voidedPalette}) on {@code end_sky}. Pure.
 */
public final class VoidedColors {
	/** Layer colors in vanilla's shader (the sky plus 15 star layers share 16 colors). */
	public static final int LAYERS = 16;
	/**
	 * Encoded channel range: values are stored as {@code v / RANGE} in 16 bits. Brightness up to
	 * {@code EndPortal.MAX_BRIGHTNESS} (8) times a peak channel up to 1 stays under it; step 8 / 65535 (about 1.2e-4).
	 */
	public static final int RANGE = 8;
	/** Texels of the 16 layer colors in the encoded strip: hi and lo byte per layer. */
	public static final int TEXELS = LAYERS * 2;
	/**
	 * Texels in the whole strip: the colors, then the ones carrying the style's per-draw settings (a texture instead of a
	 * custom uniform, which a render type can't bind without a mixin): texel 32 = (star speed hi byte, anchor flag, 0),
	 * texel 33 = (star speed lo byte, {@code layerMin - 1}, {@code 15 - layerMax}), texel 34 = (star scale hi byte, lo byte,
	 * background ordinal), texel 35 = the time offset ({@link #TIME_TEXEL}). Speed is {@code round(v * 8192)} and scale
	 * {@code round(v * 4096)} in 16 bits; the flag is 255 for "armor"; the layer range is stored as offsets so the defaults
	 * (1 and 15) leave texels 32 and 33 as they were before the range existed. A color array of {@link #LAYERS} x 3 floats
	 * means speed 1, screen, scale 1, layers 1-15, background {@code sky}; six more floats are speed, anchor, scale, layer
	 * min, layer max and background ordinal (a 50-float array, from before scale, range and background, means their
	 * defaults). Texel 36 = (star blend ordinal, blend strength {@code round(k * 65535)} hi, lo), texel 37 = the
	 * background shade's 8-bit rgb (black for the skies); five more floats are blend ordinal, strength and r, g, b (0-1),
	 * and a shorter array means lighten, strength 1, black.
	 */
	public static final int STRIP_TEXELS = TEXELS + 6;
	/** Texel 36: the star blend and its strength. */
	public static final int BLEND_TEXEL = TEXELS + 4;
	/** Texel 37: the background shade's color. */
	public static final int SHADE_TEXEL = TEXELS + 5;
	/**
	 * Texel 35: the pause offset ({@link #timeTexel}), the one texel not derived from the colors. {@link #encode} leaves it
	 * at 0; the pipeline rewrites it in each strip texture when the offset changes (only while a pause screen is open).
	 */
	public static final int TIME_TEXEL = TEXELS + 3;
	/** The time offset is a fraction of vanilla's {@code GameTime} day ({@link #DAY_TICKS}) in 24 bits (step 0.0014 ticks). */
	public static final int TIME_STEPS = 1 << 24;
	/** Vanilla's shader {@code GameTime} is {@code (gameTime % 24000 + partialTick) / 24000}. */
	public static final double DAY_TICKS = 24000.0;
	/** Star scale is stored as {@code round(scale * 4096)} in 16 bits (scale 1 is exact; the maximum, 8, gives 32768). */
	public static final double SCALE_SCALE = 4096.0;
	/** Rec.709 weights that turn the sky sample gray on the {@code sky} background ({@link #skyGray}). */
	static final double[] LUMA = {0.2126, 0.7152, 0.0722};
	/** Star layers the shader loops over (1-based layer k = loop index + 1): the range 1-15 of {@code StyleEffect.EndPortal}. */
	public static final int STAR_LAYERS = 15;
	/** Star speed is stored as {@code round(speed * 8192)} in 16 bits (a power of two, so speed 1 is exact; 8 clamps to 65535). */
	public static final double SPEED_SCALE = 8192.0;
	/** Floats in a color array that also carries the speed and anchor (from before scale and range existed). */
	public static final int WITH_SPEED_ANCHOR = LAYERS * 3 + 2;
	/** Floats in a color array that carries every setting: 48 colors, star speed, anchor (1 = armor), scale, layer min, layer max, background ordinal. */
	public static final int WITH_SETTINGS = LAYERS * 3 + 6;

	/** Floats in a color array that also carries the star blend, its strength and the background shade's r, g, b. */
	public static final int WITH_BLEND = WITH_SETTINGS + 5;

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
			double r = BlendPaletteResolver.srgbToLinear(FastColor.ARGB32.red(argb));
			double g = BlendPaletteResolver.srgbToLinear(FastColor.ARGB32.green(argb));
			double b = BlendPaletteResolver.srgbToLinear(FastColor.ARGB32.blue(argb));
			double peak = Math.max(r, Math.max(g, b));
			if (peak <= 1e-6) {
				continue; // a black shade stays black (zero)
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
		int[] out = new int[STRIP_TEXELS];
		for (int i = 0; i < LAYERS; i++) {
			int[] hi = new int[3];
			int[] lo = new int[3];
			for (int c = 0; c < 3; c++) {
				int q = (int) Math.round(Math.clamp(colors[i * 3 + c] / RANGE, 0.0, 1.0) * 65535.0);
				hi[c] = q >> 8;
				lo[c] = q & 0xFF;
			}
			out[i * 2] = FastColor.ARGB32.color(255, hi[0], hi[1], hi[2]);
			out[i * 2 + 1] = FastColor.ARGB32.color(255, lo[0], lo[1], lo[2]);
		}
		float speed = colors.length >= WITH_SPEED_ANCHOR ? colors[LAYERS * 3] : 1f;
		boolean armor = colors.length >= WITH_SPEED_ANCHOR && colors[LAYERS * 3 + 1] > 0.5f;
		boolean full = colors.length >= WITH_SETTINGS;
		float scale = full ? colors[LAYERS * 3 + 2] : 1f;
		int min = full ? Math.clamp(Math.round(colors[LAYERS * 3 + 3]), 1, STAR_LAYERS) : 1;
		int max = full ? Math.clamp(Math.round(colors[LAYERS * 3 + 4]), 1, STAR_LAYERS) : STAR_LAYERS;
		int q = (int) Math.round(Math.clamp(speed * SPEED_SCALE, 0.0, 65535.0));
		out[TEXELS] = FastColor.ARGB32.color(255, q >> 8, armor ? 255 : 0, 0);
		out[TEXELS + 1] = FastColor.ARGB32.color(255, q & 0xFF, min - 1, STAR_LAYERS - max);
		int s = (int) Math.round(Math.clamp(scale * SCALE_SCALE, 0.0, 65535.0));
		int background = full ? Math.clamp(Math.round(colors[LAYERS * 3 + 5]), 0, Background.values().length - 1) : 0;
		out[TEXELS + 2] = FastColor.ARGB32.color(255, s >> 8, s & 0xFF, background);
		out[TIME_TEXEL] = timeTexel(0);
		boolean blended = colors.length >= WITH_BLEND;
		int blend = blended ? Math.clamp(Math.round(colors[WITH_SETTINGS]), 0, StarBlend.values().length - 1) : 0;
		int k = blended ? (int) Math.round(Math.clamp(colors[WITH_SETTINGS + 1], 0.0, 1.0) * 65535.0) : 65535;
		out[BLEND_TEXEL] = FastColor.ARGB32.color(255, blend, k >> 8, k & 0xFF);
		out[SHADE_TEXEL] = blended
			? FastColor.ARGB32.color(255, Math.round(colors[WITH_SETTINGS + 2] * 255), Math.round(colors[WITH_SETTINGS + 3] * 255), Math.round(colors[WITH_SETTINGS + 4] * 255))
			: FastColor.ARGB32.color(255, 0, 0, 0);
		return out;
	}

	/**
	 * The strip's time texel for a style clock {@code offsetTicks} ahead of game time ({@code PausableClock#offset}): the
	 * offset as a fraction of {@link #DAY_TICKS}, wrapped to [0, 1), in 24 bits (r high byte, b low). The shader adds it to
	 * {@code GameTime} and wraps ({@code fract}), so stars keep drifting while a singleplayer pause freezes game time.
	 */
	public static int timeTexel(double offsetTicks) {
		double days = offsetTicks / DAY_TICKS;
		days -= Math.floor(days);
		int q = (int) Math.round(days * TIME_STEPS) & (TIME_STEPS - 1);
		return FastColor.ARGB32.color(255, q >> 16, (q >> 8) & 0xFF, q & 0xFF);
	}

	/** What the shader decodes from a {@link #timeTexel}: the offset as a fraction of {@link #DAY_TICKS}, in [0, 1). */
	public static double decodeTimeOffset(int texel) {
		return ((FastColor.ARGB32.red(texel) << 16) | (FastColor.ARGB32.green(texel) << 8) | FastColor.ARGB32.blue(texel)) / (double) TIME_STEPS;
	}

	/** The star scale a strip carries (for tests; what the shader decodes from texel 34). */
	public static float decodeScale(int[] texels) {
		return (float) ((FastColor.ARGB32.red(texels[TEXELS + 2]) * 256 + FastColor.ARGB32.green(texels[TEXELS + 2])) / SCALE_SCALE);
	}

	/** The background a strip carries (what the shader reads from texel 34's blue). */
	public static Background decodeBackground(int[] texels) {
		return Background.values()[FastColor.ARGB32.blue(texels[TEXELS + 2])];
	}

	/** The star blend a strip carries (texel 36, red). */
	public static StarBlend decodeBlend(int[] texels) {
		return StarBlend.values()[FastColor.ARGB32.red(texels[BLEND_TEXEL])];
	}

	/** The blend strength a strip carries (texel 36, green and blue). */
	public static double decodeStrength(int[] texels) {
		return (FastColor.ARGB32.green(texels[BLEND_TEXEL]) * 256 + FastColor.ARGB32.blue(texels[BLEND_TEXEL])) / 65535.0;
	}

	/** The background shade color a strip carries (texel 37), as opaque ARGB. */
	public static int decodeShade(int[] texels) {
		return texels[SHADE_TEXEL];
	}

	/**
	 * One star layer drawn over {@code color}: the Java twin of the patched shader's {@code trimsgalore_blend}. {@code star}
	 * is the star texel as sampled, {@code layer} that layer's color, {@code k} the blend strength.
	 */
	public static double[] blend(double[] color, double[] star, double[] layer, StarBlend blend, double k) {
		double a = k * (LUMA[0] * star[0] + LUMA[1] * star[1] + LUMA[2] * star[2]);
		double[] out = new double[3];
		for (int c = 0; c < 3; c++) {
			out[c] = switch (blend) {
				case LIGHTEN -> color[c] + k * star[c] * layer[c];
				case DARKEN -> color[c] * (1 - a);
				case MIX -> color[c] * (1 - a) + layer[c] * a;
			};
		}
		return out;
	}

	/**
	 * What the {@code sky} background draws for a sky texture sample (0 to 1), so the palette alone sets the hue: the Rec.709-weighted
	 * sum of the texel as sampled, with no sRGB-to-linear step (the shader multiplies the sample by the layer color the
	 * same way; workbench v227). The patched shader does the same ({@link VoidedShaderPatch}).
	 */
	public static double skyGray(double r, double g, double b) {
		return LUMA[0] * r + LUMA[1] * g + LUMA[2] * b;
	}

	/** The first star layer (1-based) a strip draws. */
	public static int decodeLayerMin(int[] texels) {
		return FastColor.ARGB32.green(texels[TEXELS + 1]) + 1;
	}

	/** The last star layer (1-based) a strip draws. */
	public static int decodeLayerMax(int[] texels) {
		return STAR_LAYERS - FastColor.ARGB32.blue(texels[TEXELS + 1]);
	}

	/** The star speed a strip carries (for tests; what the shader decodes from texels 32 and 33). */
	public static float decodeSpeed(int[] texels) {
		return (float) ((FastColor.ARGB32.red(texels[TEXELS]) * 256 + FastColor.ARGB32.red(texels[TEXELS + 1])) / SPEED_SCALE);
	}

	/** True if a strip is anchored to the armor (the flag the vertex shader reads). */
	public static boolean decodeArmor(int[] texels) {
		return FastColor.ARGB32.green(texels[TEXELS]) > 127;
	}

	/** {@code colors} (48 floats) with the settings appended at the defaults for scale and layer range. */
	public static float[] withSettings(float[] colors, float starSpeed, boolean armor) {
		return withSettings(colors, starSpeed, armor, 1f, 1, STAR_LAYERS);
	}

	/** As below on the standard {@code sky} background. */
	public static float[] withSettings(float[] colors, float starSpeed, boolean armor, float starScale, int layerMin, int layerMax) {
		return withSettings(colors, starSpeed, armor, starScale, layerMin, layerMax, Background.SKY);
	}

	/**
	 * {@code colors} (48 floats) with the settings appended: star speed, anchor (true = armor), star scale, the star
	 * layer range {@code layerMin}-{@code layerMax} (1-15; min above max draws only the sky) and the background.
	 */
	public static float[] withSettings(float[] colors, float starSpeed, boolean armor, float starScale, int layerMin, int layerMax,
		Background background) {
		return withSettings(colors, starSpeed, armor, starScale, layerMin, layerMax, background, StarBlend.LIGHTEN, 1f, 0);
	}

	/** As above with the star blend, its strength (0-1) and the background's palette shade (ARGB; ignored for the skies). */
	public static float[] withSettings(float[] colors, float starSpeed, boolean armor, float starScale, int layerMin, int layerMax,
		Background background, StarBlend blend, float strength, int shade) {
		float[] out = java.util.Arrays.copyOf(colors, WITH_BLEND);
		out[LAYERS * 3] = starSpeed;
		out[LAYERS * 3 + 1] = armor ? 1f : 0f;
		out[LAYERS * 3 + 2] = starScale;
		out[LAYERS * 3 + 3] = layerMin;
		out[LAYERS * 3 + 4] = layerMax;
		out[LAYERS * 3 + 5] = background.ordinal();
		out[WITH_SETTINGS] = blend.ordinal();
		out[WITH_SETTINGS + 1] = strength;
		boolean flat = background.shadeIndex() >= 0;
		out[WITH_SETTINGS + 2] = flat ? FastColor.ARGB32.red(shade) / 255f : 0f;
		out[WITH_SETTINGS + 3] = flat ? FastColor.ARGB32.green(shade) / 255f : 0f;
		out[WITH_SETTINGS + 4] = flat ? FastColor.ARGB32.blue(shade) / 255f : 0f;
		return out;
	}

	/** What the shader decodes from {@link #encode}d texels (for tests). */
	public static float[] decode(int[] texels) {
		float[] out = new float[LAYERS * 3];
		for (int i = 0; i < LAYERS; i++) {
			int hi = texels[i * 2];
			int lo = texels[i * 2 + 1];
			int[] his = {FastColor.ARGB32.red(hi), FastColor.ARGB32.green(hi), FastColor.ARGB32.blue(hi)};
			int[] los = {FastColor.ARGB32.red(lo), FastColor.ARGB32.green(lo), FastColor.ARGB32.blue(lo)};
			for (int c = 0; c < 3; c++) {
				out[i * 3 + c] = (float) ((his[c] * 256 + los[c]) / 65535.0 * RANGE);
			}
		}
		return out;
	}
}
