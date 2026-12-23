package io.github.mackle449.trimsgalore.gametest;

import net.fabricmc.api.ModInitializer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

/** Two stand-in "modded" trim templates (their recipes and tag entries are the gametest mod's data). */
public class GametestItems implements ModInitializer {
	public static final Item TEMPLATE = register("test_template");
	/** Also has an explicit {@code smithing_dust_trim} recipe. */
	public static final Item TEMPLATE_EXPLICIT = register("test_template_explicit");

	private static Item register(String path) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("trimsgalore-gametest", path));
		return Registry.register(BuiltInRegistries.ITEM, key, new Item(new Item.Properties().setId(key)));
	}

	@Override
	public void onInitialize() {
	}
}
