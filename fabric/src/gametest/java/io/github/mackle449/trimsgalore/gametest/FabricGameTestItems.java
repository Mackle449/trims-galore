package io.github.mackle449.trimsgalore.gametest;

import net.fabricmc.api.ModInitializer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;

/** Fabric's setup for the shared GameTests: their items, registered at once. */
public class FabricGameTestItems implements ModInitializer {
	@Override
	public void onInitialize() {
		Tooltips.insertHere = true;
		GametestItems.register((id, item) -> Registry.register(BuiltInRegistries.ITEM, id, item));
		TestGems.register((id, item) -> Registry.register(BuiltInRegistries.ITEM, id, item));
	}
}
