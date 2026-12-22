package io.github.mackle449.trimsgalore.gametest;

import net.fabricmc.api.ModInitializer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.equipment.trim.TrimMaterial;

/** The gametest mod's own modded trim-material items ({@code test_gem}: no pigment JSON; {@code test_json_gem}: has one). */
public class TestGems implements ModInitializer {
	static final String NS = "trimsgalore-gametest";
	static final Identifier GEM = Identifier.fromNamespaceAndPath(NS, "test_gem");
	static final Identifier JSON_GEM = Identifier.fromNamespaceAndPath(NS, "test_json_gem");

	@Override
	public void onInitialize() {
		for (Identifier id : new Identifier[] {GEM, JSON_GEM}) {
			ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id);
			Registry.register(BuiltInRegistries.ITEM, key, new Item(new Item.Properties().setId(key)
				.trimMaterial(ResourceKey.create(Registries.TRIM_MATERIAL, id))));
		}
	}
}
