package io.github.mackle449.trimsgalore.trim;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.platform.Services;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ProvidesTrimMaterial;
import net.minecraft.world.item.equipment.trim.TrimMaterial;

/**
 * The coal trim material (user, 2026-11-20): {@code data/trimsgalore/trim_material/coal.json}; coal and charcoal
 * provide it, by key as vanilla's own ingredients do, so this uses the loader's default item component event (no
 * mixin); a pack that removes the material leaves a key nothing resolves.
 */
public final class CoalMaterial {
	public static final ResourceKey<TrimMaterial> KEY = ResourceKey.create(Registries.TRIM_MATERIAL, TrimsGalore.id("coal"));

	private CoalMaterial() {
	}

	public static void register() {
		Services.CONTENT.setDefaultComponent(item -> item == Items.COAL || item == Items.CHARCOAL,
			DataComponents.PROVIDES_TRIM_MATERIAL, new ProvidesTrimMaterial(KEY));
	}
}
