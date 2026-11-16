package io.github.mackle449.trimsgalore.client.render.slime;

import io.github.mackle449.trimsgalore.client.render.CustomTrimTextureCache;
import io.github.mackle449.trimsgalore.client.render.StyleRenderer;
import io.github.mackle449.trimsgalore.client.render.UncoloredPresets;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.StyleEffect;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;

/**
 * Glue for the Slime style ({@link StyleEffect.Slime}): the cache key of the recolored trim texture now. Like magmatic
 * the trim texture itself is replaced (no overlay, no light change); armor, icons, held/dropped items and the dust icon
 * all take the same key on {@link StyleRenderer#clientTime}.
 */
public final class SlimeTrims {
	private SlimeTrims() {
	}

	/** The Slime effect of an optional style, if it is one. */
	public static Optional<StyleEffect.Slime> slime(Optional<Holder<TrimStyle>> style) {
		return style.map(s -> s.value().effect()).filter(StyleEffect.Slime.class::isInstance).map(StyleEffect.Slime.class::cast);
	}

	/** True if the style is Slime. */
	public static boolean isSlime(Optional<Holder<TrimStyle>> style) {
		return slime(style).isPresent();
	}

	/**
	 * The key of {@code base} (a trim texture, or the dust icon with {@code kind} DUST_ICON) now. {@code colors} is the
	 * palette read as colors (an uncolored trim's preset palette); an uncolored trim ({@code source} None on an
	 * uncolored style) draws with the preset's Slime settings ({@link UncoloredPresets#slime}).
	 */
	public static Optional<CustomTrimTextureCache.SlimeKey> key(Identifier base, PaletteSource source, Optional<Holder<TrimStyle>> style,
		Optional<TrimPalette> colors, CustomTrimTextureCache.Kind kind) {
		return slime(style).flatMap(standard -> colors.map(palette -> {
			StyleEffect.Slime effect = UncoloredPresets.isUncolored(source, style) ? UncoloredPresets.slime(standard) : standard;
			int step = SlimeShading.step(StyleRenderer.clientTime(), effect.periodTicks());
			return new CustomTrimTextureCache.SlimeKey(base, palette, effect, step, kind);
		}));
	}
}
