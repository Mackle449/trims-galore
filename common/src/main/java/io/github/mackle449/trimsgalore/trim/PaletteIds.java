package io.github.mackle449.trimsgalore.trim;

import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.equipment.trim.TrimMaterial;

/**
 * 26.2 materials carry a bare asset suffix, not 26.3's palette id. This is the one place that maps between them,
 * so saved palette ids ({@code minecraft:trim/gold}) stay the same on every version.
 */
public final class PaletteIds {
	private PaletteIds() {
	}

	/** {@code <material's namespace>:trim/<asset_name>}. */
	public static Identifier of(Holder<TrimMaterial> material) {
		return of(material, material.value().assets().base().suffix());
	}

	/** The palette id of one of {@code material}'s asset suffixes (its own, or an armor override's). */
	public static Identifier of(Holder<TrimMaterial> material, String suffix) {
		String namespace = material.unwrapKey().map(k -> k.identifier().getNamespace()).orElse(Identifier.DEFAULT_NAMESPACE);
		return Identifier.fromNamespaceAndPath(namespace, "trim/" + suffix);
	}

	/** The palette texture of a palette id: {@code <namespace>:textures/trims/color_palettes/<name>.png}. */
	public static Identifier texture(Identifier paletteId) {
		return paletteId.withPath(path -> "textures/trims/color_palettes/" + path.substring(path.lastIndexOf('/') + 1) + ".png");
	}
}
