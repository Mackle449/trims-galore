package io.github.mackle449.trimsgalore.gametest;

import java.util.function.BiConsumer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

/** Two stand-in "modded" trim templates (their recipes and tag entries are the gametest data). */
public final class GametestItems {
	static Item TEMPLATE;
	/** Also has an explicit {@code smithing_dust_trim} recipe. */
	static Item TEMPLATE_EXPLICIT;

	private GametestItems() {
	}

	/** Creates and registers them; call inside the loader's item registration window. */
	public static void register(BiConsumer<ResourceLocation, Item> registry) {
		TEMPLATE = new Item(new Item.Properties());
		TEMPLATE_EXPLICIT = new Item(new Item.Properties());
		registry.accept(ResourceLocation.fromNamespaceAndPath(TestGems.NS, "test_template"), TEMPLATE);
		registry.accept(ResourceLocation.fromNamespaceAndPath(TestGems.NS, "test_template_explicit"), TEMPLATE_EXPLICIT);
	}
}
