package io.github.mackle449.trimsgalore.client.render;

import io.github.mackle449.trimsgalore.trim.StyleEffect;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;

/**
 * How a trim style changes the trim layer, without shaders. Pulsing and glowing only touch the layer's color and
 * light ({@link Look}); twinkling and magmatic (phase 3 step 3) will add an overlay pass driven by the same clock,
 * so they plug in next to {@link Look} rather than into it. Everything but {@link #look(Optional)} and
 * {@link #clientTime()} is pure.
 *
 * <p>Time is the client level's game time plus the partial tick, so armor, icons and the dust icon stay in sync.
 */
public final class StyleRenderer {
	/** Full block and sky light: what glowing trims draw with. */
	public static final int FULL_BRIGHT = LightCoordsUtil.FULL_BRIGHT;
	/** The quad light emission ({@code BakedQuad.MaterialInfo.lightEmission}) that makes an item quad full-bright. */
	public static final int FULL_EMISSION = 15;

	/** Test-only fixed clock (ticks); null = the client level's time. */
	private static volatile Double clockOverride;

	private StyleRenderer() {
	}

	/**
	 * A style's effect on the trim layer at one moment: a color multiplier ({@code -1} = none), whether the layer
	 * is full-bright, and whether it changes over time (GUI item renders are cached unless marked animated).
	 */
	public record Look(int color, boolean glowing, boolean animated) {
		public static final Look NONE = new Look(-1, false, false);

		public boolean isNone() {
			return equals(NONE);
		}

		/** The packed light to draw with. */
		public int light(int packedLight) {
			return glowing ? FULL_BRIGHT : packedLight;
		}

		/** The light emission to bake into item quads. */
		public int lightEmission() {
			return glowing ? FULL_EMISSION : 0;
		}
	}

	/**
	 * The brightness multiplier in [0, 1]. Pulsing: a cosine from 1 (at {@code gameTime % period == 0}) down to
	 * {@code min_brightness} (half a period later) and back. Everything else: 1.
	 */
	public static float brightness(StyleEffect effect, long gameTime, float partialTick) {
		if (effect instanceof StyleEffect.Pulsing pulsing) {
			int period = pulsing.periodTicks();
			double phase = (Math.floorMod(gameTime, period) + (double) partialTick) / period;
			double wave = 0.5 + 0.5 * Math.cos(2 * Math.PI * phase);
			float min = pulsing.minBrightness();
			return (float) Math.clamp(min + (1.0 - min) * wave, 0.0, 1.0);
		}
		return 1f;
	}

	/** The packed light to draw with: full-bright for glowing, else unchanged. */
	public static int light(StyleEffect effect, int packedLight) {
		return effect instanceof StyleEffect.Glowing ? FULL_BRIGHT : packedLight;
	}

	/** An opaque gray ARGB multiplier for {@code brightness}; exactly {@code -1} (no change) at full brightness. */
	public static int tint(float brightness) {
		int v = Math.round(Math.clamp(brightness, 0f, 1f) * 255f);
		return ARGB.color(255, v, v, v);
	}

	/** The look of {@code effect} at a time (in ticks). */
	public static Look look(StyleEffect effect, long gameTime, float partialTick) {
		return switch (effect) {
			case StyleEffect.Pulsing pulsing -> new Look(tint(brightness(pulsing, gameTime, partialTick)), false, true);
			case StyleEffect.Glowing glowing -> new Look(-1, true, false);
			// Phase 3 step 3 renders these as an overlay pass; until then they look unstyled.
			case StyleEffect.Twinkling twinkling -> Look.NONE;
			case StyleEffect.Magmatic magmatic -> Look.NONE;
		};
	}

	/** The look of an optional style now, on the client clock. */
	public static Look look(Optional<Holder<TrimStyle>> style) {
		if (style.isEmpty()) {
			return Look.NONE;
		}
		double time = clientTime();
		long whole = (long) Math.floor(time);
		return look(style.get().value().effect(), whole, (float) (time - whole));
	}

	/** The client level's game time plus partial tick (0 without a level), or the test override. */
	public static double clientTime() {
		Double override = clockOverride;
		if (override != null) {
			return override;
		}
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.level == null) {
			return 0;
		}
		return minecraft.level.getGameTime() + (double) minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
	}

	/** Pins the style clock to {@code ticks} (null restores the level clock). For client GameTests only. */
	public static void overrideClock(Double ticks) {
		clockOverride = ticks;
	}
}
