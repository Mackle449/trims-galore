package io.github.mackle449.trimsgalore.trim;

import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.armortrim.TrimMaterial;

/**
 * 1.21.1 materials carry a bare {@code asset_name}, not 26.3's palette id. This is the one place that maps between
 * them, so saved palette ids ({@code minecraft:trim/gold}) stay the same on every version.
 */
public final class PaletteIds {
	private PaletteIds() {
	}

	/** {@code <material's namespace>:trim/<asset_name>}. */
	public static ResourceLocation of(Holder<TrimMaterial> material) {
		String namespace = material.unwrapKey().map(k -> k.location().getNamespace()).orElse(ResourceLocation.DEFAULT_NAMESPACE);
		return ResourceLocation.fromNamespaceAndPath(namespace, "trim/" + material.value().assetName());
	}

	/** The palette texture of a palette id: {@code <namespace>:textures/trims/color_palettes/<name>.png}. */
	public static ResourceLocation texture(ResourceLocation paletteId) {
		return paletteId.withPath(path -> "textures/trims/color_palettes/" + path.substring(path.lastIndexOf('/') + 1) + ".png");
	}
}
