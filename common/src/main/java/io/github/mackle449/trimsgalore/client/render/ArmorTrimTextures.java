package io.github.mackle449.trimsgalore.client.render;

import io.github.mackle449.trimsgalore.client.render.design.DesignShader;
import io.github.mackle449.trimsgalore.client.render.design.DesignTextureCache;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.PatternSource;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.ResolvedTrim;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;

/** Texture-id and palette-source logic for worn-armor trims, kept free of mixin code so it is unit-testable. */
public final class ArmorTrimTextures {
	/** Vanilla's gray palette as a palette id; used when a custom palette's texture cannot be built. */
	public static final ResourceLocation BASE_PALETTE = ResourceLocation.withDefaultNamespace("trim/trim_palette");

	private ArmorTrimTextures() {
	}

	/** Vanilla's base texture id ({@code ArmorTrim.innerTexture/outerTexture}, without the material suffix). */
	public static ResourceLocation baseTexture(ResourceLocation patternAssetId, boolean leggings) {
		return patternAssetId.withPath(p -> "trims/models/armor/" + p + (leggings ? "_leggings" : ""));
	}

	/** The 8 trim_base grays as a palette: what a design draws with if its real palette can't be read. */
	public static final TrimPalette GRAY_PALETTE =
		TrimPalette.of(java.util.stream.IntStream.range(0, TrimPalette.SIZE).map(DesignShader::argb).toArray());

	/**
	 * The one base-texture lookup for a worn trim, whatever its pattern source: a vanilla pattern's resource texture,
	 * or a design's generated base for this layer (leggings = layer 2, else layer 1).
	 */
	public static ResourceLocation baseTexture(ResolvedTrim trim, boolean leggings) {
		return switch (trim.pattern()) {
			case PatternSource.Vanilla vanilla -> baseTexture(vanilla.pattern().value().assetId(), leggings);
			case PatternSource.Design design -> DesignTextureCache.shared().base(design.design(), leggings ? 2 : 1);
		};
	}

	/**
	 * Picks the texture for a palette source: {@code Ref} goes through {@code refLookup} (the palette's file),
	 * {@code Colors} through {@code colorsLookup}, {@code Blend} through {@code blendResolver} (for the armor being
	 * rendered) and then {@code colorsLookup}, {@code None} takes {@code nonePalette} (a special trim's preset palette,
	 * {@link SpecialPresets}) through {@code colorsLookup}; an empty result uses {@code fallback} (trim_palette).
	 */
	public static <T> T select(
		PaletteSource source,
		Function<ResourceLocation, T> refLookup,
		Function<TrimPalette, Optional<T>> colorsLookup,
		Function<DustComposition, Optional<TrimPalette>> blendResolver,
		Optional<TrimPalette> nonePalette,
		Supplier<T> fallback
	) {
		return switch (source) {
			case PaletteSource.Ref ref -> refLookup.apply(ref.paletteId());
			case PaletteSource.Colors colors -> colorsLookup.apply(colors.palette()).orElseGet(fallback);
			case PaletteSource.None none -> nonePalette.flatMap(colorsLookup).orElseGet(fallback);
			case PaletteSource.Blend blend -> blendResolver.apply(blend.composition()).flatMap(colorsLookup).orElseGet(fallback);
		};
	}
}
