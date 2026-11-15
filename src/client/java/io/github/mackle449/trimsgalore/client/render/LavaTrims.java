package io.github.mackle449.trimsgalore.client.render;

import io.github.mackle449.trimsgalore.client.render.lava.LavaAnimation;
import io.github.mackle449.trimsgalore.client.render.lava.LavaShading;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.StyleEffect;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;

/**
 * Glue for the {@code magmatic} and {@code gateway} styles ({@link StyleEffect.Animated}): picks the lava frame to show now and the cache key of the recolored trim
 * texture for it (Gateway frames cross-fade in {@link LavaAnimation#STEPS} sub-steps per frame: the workbench's
 * smoothing). Uncolored trims draw their preset palette ({@link UncoloredPresets}). Magmatic is not an overlay: the trim texture itself is replaced by a per-frame recolor
 * ({@link CustomTrimTextureCache.LavaKey}), drawn full-bright ({@link StyleRenderer#look}). Armor, icons, the dust
 * icon and held/dropped/framed items all take the same key, so they stay in sync on {@link StyleRenderer#clientTime}.
 */
public final class LavaTrims {
	private LavaTrims() {
	}

	/** The animated-texture effect (magmatic or gateway) of an optional style, if it is one. */
	public static Optional<StyleEffect.Animated> animated(Optional<Holder<TrimStyle>> style) {
		return style.map(s -> s.value().effect()).filter(StyleEffect.Animated.class::isInstance).map(StyleEffect.Animated.class::cast);
	}

	/**
	 * The shade range a trim's field spans ({@link UncoloredPresets#range}): uncolored Magmatic 0 to 7, else the style's
	 * standard (Magmatic 0 to 5, Gateway 0 to 7).
	 */
	public static LavaShading.Range range(StyleEffect.Animated effect, PaletteSource source, Optional<Holder<TrimStyle>> style) {
		return UncoloredPresets.range(effect, UncoloredPresets.isUncolored(source, style));
	}

	/**
	 * The cache key for {@code base} (a trim or dust-icon texture whose alpha marks the pixels to recolor) in
	 * {@code palette} over {@code range} at the current frame; empty if the texture can't be loaded (callers then draw
	 * the ordinary trim).
	 */
	public static Optional<CustomTrimTextureCache.LavaKey> key(Identifier base, TrimPalette palette, LavaShading.Range range,
		StyleEffect.Animated effect) {
		return LavaAnimations.get(effect.texture()).map(animation ->
			new CustomTrimTextureCache.LavaKey(base, palette, range, animation, frame(animation, effect, StyleRenderer.clientTime())));
	}

	/** The lava mask frame for a time in ticks (in range, periodic, deterministic). */
	public static int frame(LavaAnimation animation, StyleEffect.Animated effect, double timeTicks) {
		return animation.frameAt(timeTicks, effect.speed());
	}
}
