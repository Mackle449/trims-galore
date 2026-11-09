package io.github.mackle449.trimsgalore.client.render;

import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.client.resources.palette.PalettedTextureManager;
import net.minecraft.resources.Identifier;

/** Texture-id and palette-source logic for worn-armor trims, kept free of mixin code so it is unit-testable. */
public final class ArmorTrimTextures {
	/** Vanilla's base palette; used when a custom palette's texture cannot be built. */
	public static final Identifier BASE_PALETTE = Identifier.withDefaultNamespace("trim_base");

	private ArmorTrimTextures() {
	}

	/**
	 * Vanilla's base texture id ({@code TrimTextureKey.getOrPrepareTexture}):
	 * {@code patternAssetId.withPath(p -> layerType.trimAssetPrefix() + "/" + p)}.
	 */
	public static Identifier baseTexture(Identifier patternAssetId, String trimAssetPrefix) {
		return patternAssetId.withPath(p -> trimAssetPrefix + "/" + p);
	}

	/**
	 * Picks the handle for a palette source: {@code Ref} goes through {@code refLookup} (vanilla's paletted
	 * manager), {@code Colors} through {@code colorsLookup}; an empty result uses {@code fallback}.
	 */
	public static PalettedTextureManager.Handle select(
		PaletteSource source,
		Function<Identifier, PalettedTextureManager.Handle> refLookup,
		Function<TrimPalette, Optional<? extends PalettedTextureManager.Handle>> colorsLookup,
		Supplier<PalettedTextureManager.Handle> fallback
	) {
		return switch (source) {
			case PaletteSource.Ref ref -> refLookup.apply(ref.paletteId());
			case PaletteSource.Colors colors -> colorsLookup.apply(colors.palette())
				.<PalettedTextureManager.Handle>map(h -> h)
				.orElseGet(fallback);
			// Blend rendering lands in phase 2 step 4; until then it shows no custom trim, like an empty cache result.
			case PaletteSource.Blend blend -> fallback.get();
		};
	}
}
