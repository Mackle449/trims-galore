package io.github.mackle449.trimsgalore.client.render.slime;

import io.github.mackle449.trimsgalore.client.render.BodyMap;
import io.github.mackle449.trimsgalore.client.render.DustIconMapper;
import io.github.mackle449.trimsgalore.client.render.RainbowRamp;
import io.github.mackle449.trimsgalore.client.render.lava.LavaShading;
import io.github.mackle449.trimsgalore.trim.StyleEffect;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import java.util.Map;

/**
 * Slime's colors (pure; ported from the workbench {@code slimeColor} and {@code slimeRainbow}). A texel's phase is
 * {@code fract(bodyY / band - t / period)}; colored: shade = {@code tri(phase) * 7 * (1 - mix) + own * mix} through the
 * palette (OKLab between shades), {@code tri} the triangle wave 0..1..0; uncolored: hue = phase x 360 degrees (one wheel
 * per band, seamless) with lightness/chroma from the texel's own shade on the {@link RainbowRamp} ramp.
 * Time is quantized to {@link #STEPS} per period for the texture cache ({@link #step}).
 */
public final class SlimeShading {
	/** Cached frames per period (the time phase is quantized to 1/32). */
	public static final int STEPS = 32;

	private SlimeShading() {
	}

	/** The cache phase of {@code timeTicks}: {@code round(t / period * 32) mod 32}. */
	public static int step(double timeTicks, int periodTicks) {
		return (int) Math.floorMod(Math.round(timeTicks / periodTicks * STEPS), (long) STEPS);
	}

	/** Position in the band cycle, 0..1 (wraps seamlessly), for a body height and a time phase (0..1 of a period). */
	public static double phase(double bodyY, float bandPx, double timePhase) {
		double p = bodyY / bandPx - timePhase;
		return p - Math.floor(p);
	}

	/** Triangle wave of a phase: 0 at 0, 1 at 0.5, back to 0 at 1. */
	public static double triangle(double phase) {
		return 1 - Math.abs(2 * phase - 1);
	}

	/** The (continuous) shade index 0..7 a colored texel takes: gradient mixed with its own shade. */
	public static double shadeIndex(double phase, double ownShade, float mix) {
		return triangle(phase) * (TrimPalette.SIZE - 1) * (1 - mix) + ownShade * mix;
	}

	/** An opaque colored Slime texel. */
	public static int color(TrimPalette palette, int ownShade, double bodyY, StyleEffect.Slime effect, double timePhase) {
		return LavaShading.shadeAt(palette, shadeIndex(phase(bodyY, effect.bandPx(), timePhase), ownShade, effect.mix()));
	}

	/** An opaque uncolored (rainbow) Slime texel. */
	public static int rainbow(int ownShade, double bodyY, StyleEffect.Slime effect, double timePhase) {
		return RainbowRamp.color(ownShade, phase(bodyY, effect.bandPx(), timePhase) * 2 * Math.PI);
	}

	/** Each texel's own shade 0..7 of a trim texture: the nearest of {@code basePalette} (-1 where alpha is 0). */
	public static int[] trimShades(int[] argb, int[] basePalette) {
		int[] out = new int[argb.length];
		for (int i = 0; i < out.length; i++) {
			out[i] = (argb[i] >>> 24) == 0 ? -1 : nearest(argb[i], basePalette);
		}
		return out;
	}

	/** Each texel's own shade of the dust icon (luminance ranks, {@link DustIconMapper}); -1 where alpha is 0. */
	public static int[] dustShades(int[] argb) {
		Map<Integer, Integer> indices = DustIconMapper.shadeIndices(argb);
		int[] out = new int[argb.length];
		for (int i = 0; i < out.length; i++) {
			out[i] = (argb[i] >>> 24) == 0 ? -1 : indices.get(argb[i] & 0xFFFFFF);
		}
		return out;
	}

	/**
	 * The Slime frame: {@code alpha} is the base's ARGB (alpha says which texels are trim), {@code shades} each texel's
	 * own shade; {@code palette} null = uncolored rainbow. {@code step} is the tick step 0..period-1 ({@link #step}).
	 */
	public static int[] paint(int[] alpha, int[] shades, int width, int height, TrimPalette palette, StyleEffect.Slime effect, int step) {
		double timePhase = step / (double) Math.max(1, effect.periodTicks());
		int[] out = new int[alpha.length];
		for (int i = 0; i < out.length; i++) {
			int a = alpha[i] >>> 24;
			if (a == 0 || shades[i] < 0) {
				out[i] = alpha[i];
				continue;
			}
			double bodyY = BodyMap.bodyY(i % width, i / width, width);
			int c = palette == null
				? rainbow(shades[i], bodyY, effect, timePhase)
				: color(palette, shades[i], bodyY, effect, timePhase);
			out[i] = a << 24 | (c & 0xFFFFFF); // the base's alpha is kept
		}
		return out;
	}

	private static int nearest(int argb, int[] palette) {
		int best = 0;
		long bestDistance = Long.MAX_VALUE;
		for (int k = 0; k < palette.length; k++) {
			int dr = ((argb >> 16) & 0xFF) - ((palette[k] >> 16) & 0xFF);
			int dg = ((argb >> 8) & 0xFF) - ((palette[k] >> 8) & 0xFF);
			int db = (argb & 0xFF) - (palette[k] & 0xFF);
			long d = (long) dr * dr + (long) dg * dg + (long) db * db;
			if (d < bestDistance) {
				bestDistance = d;
				best = k;
			}
		}
		return best;
	}
}
