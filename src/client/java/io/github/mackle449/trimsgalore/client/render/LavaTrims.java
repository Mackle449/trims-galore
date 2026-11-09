package io.github.mackle449.trimsgalore.client.render;

import io.github.mackle449.trimsgalore.client.render.lava.LavaAnimation;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.StyleEffect;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;

/**
 * Glue for the {@code magmatic} style: picks the lava frame to show now and the cache key of the recolored trim
 * texture for it. Magmatic is not an overlay: the trim texture itself is replaced by a per-frame recolor
 * ({@link CustomTrimTextureCache.LavaKey}), drawn full-bright ({@link StyleRenderer#look}). Armor, icons, the dust
 * icon and held/dropped/framed items all take the same key, so they stay in sync on {@link StyleRenderer#clientTime}.
 */
public final class LavaTrims {
	private LavaTrims() {
	}

	/** The magmatic effect of an optional style, if it is one. */
	public static Optional<StyleEffect.Magmatic> magmatic(Optional<Holder<TrimStyle>> style) {
		return style.map(s -> s.value().effect()).filter(StyleEffect.Magmatic.class::isInstance).map(StyleEffect.Magmatic.class::cast);
	}

	/**
	 * The magmatic effect to draw uncolored (the lava's own colors, no palette): a {@link PaletteSource.None} trim
	 * whose style is magmatic and {@code uncolored}. A None palette with any other style is not this (it falls back to
	 * the trim_base palette).
	 */
	public static Optional<StyleEffect.Magmatic> uncolored(PaletteSource palette, Optional<Holder<TrimStyle>> style) {
		return palette instanceof PaletteSource.None
			? style.filter(s -> s.value().uncolored()).flatMap(s -> magmatic(Optional.of(s)))
			: Optional.empty();
	}

	/** The cache key of the uncolored frame of {@code base} now; empty if the lava texture can't be loaded. */
	public static Optional<CustomTrimTextureCache.RawLavaKey> rawKey(Identifier base, StyleEffect.Magmatic effect) {
		return LavaAnimations.get(effect.source()).filter(LavaAnimation::hasColors).map(animation ->
			new CustomTrimTextureCache.RawLavaKey(base, animation, frame(animation, effect, StyleRenderer.clientTime())));
	}

	/**
	 * The cache key for {@code base} (a trim or dust-icon texture whose alpha marks the pixels to recolor) in
	 * {@code palette} at the current lava frame; empty if the lava texture can't be loaded (callers then draw the
	 * ordinary trim).
	 */
	public static Optional<CustomTrimTextureCache.LavaKey> key(Identifier base, TrimPalette palette, StyleEffect.Magmatic effect) {
		return LavaAnimations.get(effect.source()).map(animation ->
			new CustomTrimTextureCache.LavaKey(base, palette, animation, frame(animation, effect, StyleRenderer.clientTime())));
	}

	/** The lava mask frame for a time in ticks (in range, periodic, deterministic). */
	public static int frame(LavaAnimation animation, StyleEffect.Magmatic effect, double timeTicks) {
		return animation.frameAt(timeTicks, effect.speed());
	}
}
