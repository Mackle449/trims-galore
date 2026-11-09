package io.github.mackle449.trimsgalore.client.render;

import io.github.mackle449.trimsgalore.client.render.overlay.OverlayMask;
import io.github.mackle449.trimsgalore.trim.StyleEffect;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.ItemDisplayContext;

/**
 * How a trim style changes the trim layer, without shaders. Pulsing and glowing only touch the layer's light and
 * color ({@link Look}); twinkling and magmatic (phase 3 step 3) will add an overlay pass driven by the same clock,
 * so they plug in next to {@link Look} rather than into it. Everything but {@link #look(Optional, boolean)} and
 * {@link #clientTime()} is pure.
 *
 * <p>Time is the client level's game time plus the partial tick, so armor, icons and the dust icon stay in sync.
 *
 * <p>Pulsing is a <b>glow pulse</b>: in the world the trim's block and sky light are raised toward 15 by
 * {@link #glow}. 26.3 draws every GUI item full-bright, so a light pulse would be invisible there; GUI icons get a
 * color pulse instead ({@link #guiBrightness}), peaking on the same tick. GUI and world are told apart by the
 * {@link ItemDisplayContext} the item model is updated with: {@code GUI} (inventory, hotbar, any screen) is the GUI
 * look, every other context (held, dropped, framed) is the world look. Worn armor is always world.
 */
public final class StyleRenderer {
	/** Full block and sky light: what glowing trims draw with. */
	public static final int FULL_BRIGHT = LightCoordsUtil.FULL_BRIGHT;
	/** The highest light level (and quad light emission). */
	public static final int MAX_LIGHT = 15;

	/** Test-only fixed clock (ticks); null = the client level's time. */
	private static volatile Double clockOverride;

	private StyleRenderer() {
	}

	/**
	 * A style's effect on the trim layer at one moment: a color multiplier ({@code -1} = none), how far the layer's
	 * light is raised toward full-bright ({@code glow}, 0 = unchanged, 1 = full-bright), and whether it changes over
	 * time in a way GUI item renders must redraw for (GUI items are cached unless marked animated).
	 */
	public record Look(int color, float glow, boolean animated) {
		public static final Look NONE = new Look(-1, 0f, false);

		public boolean isNone() {
			return equals(NONE);
		}

		/** The packed light to draw armor with: block and sky raised toward 15 by {@code glow}. */
		public int light(int packedLight) {
			return raiseLight(packedLight, glow);
		}

		/**
		 * The light emission to bake into item quads. Items can only raise their light to a floor ({@code max}),
		 * which equals {@link #light} when the surroundings are dark and never exceeds it otherwise.
		 */
		public int lightEmission() {
			return Math.round(glow * MAX_LIGHT);
		}
	}

	/** The pulse wave in [0, 1]: 1 at {@code gameTime % period == 0}, 0 half a period later (a cosine). */
	private static double wave(int periodTicks, long gameTime, float partialTick) {
		double phase = (Math.floorMod(gameTime, periodTicks) + (double) partialTick) / periodTicks;
		return 0.5 + 0.5 * Math.cos(2 * Math.PI * phase);
	}

	/**
	 * How far the trim's light is raised toward full-bright, in [0, 1]. Pulsing: the pulse wave scaled by
	 * {@code peak_glow}. Glowing: always 1. Everything else: 0.
	 */
	public static float glow(StyleEffect effect, long gameTime, float partialTick) {
		return switch (effect) {
			case StyleEffect.Pulsing pulsing ->
				(float) Math.clamp(wave(pulsing.periodTicks(), gameTime, partialTick) * pulsing.peakGlow(), 0.0, 1.0);
			case StyleEffect.Glowing glowing -> 1f;
			case StyleEffect.Magmatic magmatic -> 1f; // lava emits light: the whole trim is full-bright
			default -> 0f;
		};
	}

	/**
	 * The GUI color multiplier in [0, 1]. Pulsing: {@code gui_min_brightness} at the trough up to 1 at the peak, on
	 * the same wave as {@link #glow}. Everything else: 1.
	 */
	public static float guiBrightness(StyleEffect effect, long gameTime, float partialTick) {
		if (effect instanceof StyleEffect.Pulsing pulsing) {
			float min = pulsing.guiMinBrightness();
			return (float) Math.clamp(min + (1.0 - min) * wave(pulsing.periodTicks(), gameTime, partialTick), 0.0, 1.0);
		}
		return 1f;
	}

	/** One light component raised toward 15 by {@code glow}: {@code round(c + (15 - c) * glow)}. */
	public static int raiseComponent(int component, float glow) {
		return Math.clamp(Math.round(component + (MAX_LIGHT - component) * Math.clamp(glow, 0f, 1f)), component, MAX_LIGHT);
	}

	/** A packed light with block and sky each raised toward 15 by {@code glow}; unchanged at glow 0. */
	public static int raiseLight(int packedLight, float glow) {
		if (glow <= 0f) {
			return packedLight;
		}
		return LightCoordsUtil.pack(
			raiseComponent(LightCoordsUtil.block(packedLight), glow),
			raiseComponent(LightCoordsUtil.sky(packedLight), glow));
	}

	/** An opaque gray ARGB multiplier for {@code brightness}; exactly {@code -1} (no change) at full brightness. */
	public static int tint(float brightness) {
		int v = Math.round(Math.clamp(brightness, 0f, 1f) * 255f);
		return ARGB.color(255, v, v, v);
	}

	/** The look of {@code effect} at a time (in ticks); {@code gui} selects the GUI icon look over the world look. */
	public static Look look(StyleEffect effect, long gameTime, float partialTick, boolean gui) {
		return switch (effect) {
			case StyleEffect.Pulsing pulsing -> gui
				? new Look(tint(guiBrightness(pulsing, gameTime, partialTick)), 0f, true)
				: new Look(-1, glow(pulsing, gameTime, partialTick), false);
			case StyleEffect.Glowing glowing -> new Look(-1, 1f, false);
			case StyleEffect.Twinkling twinkling -> Look.NONE; // an overlay pass, see overlay()
			// Magmatic recolors the trim texture per lava frame (see LavaTrims) and draws it full-bright; it is
			// animated, so GUI item renders redraw it every frame.
			case StyleEffect.Magmatic magmatic -> new Look(-1, 1f, true);
		};
	}

	/** True for the one display context that always draws full-bright: inventory, hotbar and other GUI items. */
	public static boolean isGui(ItemDisplayContext context) {
		return context == ItemDisplayContext.GUI;
	}

	/** The look of an optional style now, on the client clock ({@code gui}: see {@link #isGui}). */
	public static Look look(Optional<Holder<TrimStyle>> style, boolean gui) {
		if (style.isEmpty()) {
			return Look.NONE;
		}
		double time = clientTime();
		long whole = (long) Math.floor(time);
		return look(style.get().value().effect(), whole, (float) (time - whole), gui);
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

	/**
	 * The overlay pass an effect draws over the trim (phase 3 step 3): twinkling samples its loaded sparkle
	 * animation ({@link TwinklingAnimations}); magmatic is added by its own change; pulsing and glowing have none
	 * (they only change the trim layer's {@link Look}).
	 */
	public static Optional<OverlayMask> overlay(StyleEffect effect) {
		return switch (effect) {
			case StyleEffect.Twinkling twinkling -> TwinklingAnimations.get(twinkling.animation()).<OverlayMask>map(mask -> mask);
			case StyleEffect.Magmatic magmatic -> Optional.empty();
			case StyleEffect.Pulsing pulsing -> Optional.empty();
			case StyleEffect.Glowing glowing -> Optional.empty();
		};
	}

	/** The overlay of an optional style (empty if unstyled). */
	public static Optional<OverlayMask> overlay(Optional<Holder<TrimStyle>> style) {
		return style.flatMap(s -> overlay(s.value().effect()));
	}

	/** Twinkle tint: OKLab lightness at least this (near-white)... */
	public static final double TWINKLE_MIN_LIGHTNESS = 0.97;
	/** ...and at least this much above palette index 0's (light palettes such as gold are already near 0.97)... */
	public static final double TWINKLE_LIGHTNESS_LIFT = 0.015;
	/** ...keeping this fraction of index 0's OKLab chroma (a, b) as a hint of the palette's hue. */
	public static final double TWINKLE_CHROMA = 0.15;

	/**
	 * The opaque vertex color an effect's overlay is tinted with: twinkling flares near-white
	 * ({@link #twinkleTint}); other overlays (magmatic) use the palette's lightest color, index 0.
	 */
	public static int overlayTint(StyleEffect effect, TrimPalette palette) {
		int lightest = palette.color(0);
		return effect instanceof StyleEffect.Twinkling ? twinkleTint(lightest) : ARGB.opaque(lightest);
	}

	/**
	 * {@code argb} in OKLab with lightness raised to {@code max(TWINKLE_MIN_LIGHTNESS, L + TWINKLE_LIGHTNESS_LIFT)}
	 * (at most 1) and a/b scaled by {@link #TWINKLE_CHROMA}, back to opaque sRGB: brighter than the color, with a
	 * hint of its hue.
	 */
	public static int twinkleTint(int argb) {
		double[] lab = BlendPaletteResolver.linearToOklab(
			BlendPaletteResolver.srgbToLinear(ARGB.red(argb)),
			BlendPaletteResolver.srgbToLinear(ARGB.green(argb)),
			BlendPaletteResolver.srgbToLinear(ARGB.blue(argb)));
		double lightness = Math.min(1.0, Math.max(TWINKLE_MIN_LIGHTNESS, lab[0] + TWINKLE_LIGHTNESS_LIFT));
		double[] rgb = BlendPaletteResolver.oklabToLinear(lightness, lab[1] * TWINKLE_CHROMA, lab[2] * TWINKLE_CHROMA);
		return ARGB.color(255, BlendPaletteResolver.linearToSrgb(rgb[0]), BlendPaletteResolver.linearToSrgb(rgb[1]),
			BlendPaletteResolver.linearToSrgb(rgb[2]));
	}
}
