package io.github.mackle449.trimsgalore.trim;

import io.github.mackle449.trimsgalore.TrimsGalore;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.armortrim.TrimMaterial;

/**
 * The coal trim material (user, 2026-11-20): {@code data/trimsgalore/trim_material/coal.json}. Its ingredient is coal;
 * charcoal provides it through {@code TrimMaterialsMixin} (1.21.1 materials name one item).
 */
public final class CoalMaterial {
	public static final ResourceKey<TrimMaterial> KEY = ResourceKey.create(Registries.TRIM_MATERIAL, TrimsGalore.id("coal"));

	private CoalMaterial() {
	}
}
