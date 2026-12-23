package io.github.mackle449.trimsgalore.client.render;

import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.PatternSource;
import io.github.mackle449.trimsgalore.trim.ResolvedTrim;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.world.item.ArmorMaterial;

/** A worn trim's palette as colors. The overlay passes (twinkling, echoing) join it in B5. Render thread only. */
public final class TrimOverlays {
	private TrimOverlays() {
	}

	/**
	 * The palette a worn trim draws with, read as colors (Ref palettes are read from resources; a design's takes the
	 * armor's darker variant, {@link BlendPaletteResolver#refPalette}).
	 */
	public static Optional<TrimPalette> palette(ResolvedTrim trim, Optional<Holder<ArmorMaterial>> armor) {
		return switch (trim.palette()) {
			case PaletteSource.Ref ref -> trim.pattern() instanceof PatternSource.Design
				? BlendPaletteResolver.refPalette(ref.paletteId(), armor)
				: BlendPaletteResolver.palette(ref.paletteId());
			case PaletteSource.Colors colors -> Optional.of(colors.palette());
			case PaletteSource.Blend blend -> BlendPaletteResolver.resolve(blend.composition(), armor);
		};
	}
}
