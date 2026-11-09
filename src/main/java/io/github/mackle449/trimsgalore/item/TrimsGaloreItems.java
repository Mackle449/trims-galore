package io.github.mackle449.trimsgalore.item;

import io.github.mackle449.trimsgalore.TrimsGalore;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;

public final class TrimsGaloreItems {
	public static final Item TRIMMING_DUST = register("trimming_dust", Item::new, new Item.Properties());
	/** Enchantable; the durability tag (data) brings Unbreaking and Mending. No repairable, so the anvil can't mend it. */
	public static final Item MORTAR_AND_PESTLE =
		register("mortar_and_pestle", Item::new, new Item.Properties().stacksTo(1).durability(64).enchantable(10));

	private TrimsGaloreItems() {
	}

	private static Item register(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, TrimsGalore.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
	}

	/** Forces class initialization, which registers the items, and adds them to the creative tabs. */
	public static void register() {
		CreativeModeTabEvents.modifyOutputEvent(
			ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace("ingredients")))
			.register(entries -> entries.accept(TRIMMING_DUST));
		CreativeModeTabEvents.modifyOutputEvent(
			ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace("tools_and_utilities")))
			.register(entries -> entries.accept(MORTAR_AND_PESTLE));
	}
}
