package io.github.mackle449.trimsgalore.item;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.TooltipDisplay;

public final class TrimsGaloreItems {
	public static final Item TRIMMING_DUST = register("trimming_dust", Item::new, new Item.Properties());
	/** Enchantable; the durability tag (data) brings Unbreaking and Mending. No repairable, so the anvil can't mend it. */
	public static final Item MORTAR_AND_PESTLE =
		register("mortar_and_pestle", Item::new, new Item.Properties().stacksTo(1).durability(64).enchantable(10));

	/** Only source: grinding a trim off armor at a grindstone (see {@code Grinding}). */
	public static final Item TRIMMING_ESSENCE = register("trimming_essence", Item::new, new Item.Properties());

	/** Diamond + 4 essence; one gem and one colored styled dust make special dust (see {@code SpecialDustRecipe}). */
	public static final Item STYLISH_GEM = register("stylish_gem", Item::new, new Item.Properties());

	/** Crafted from a netherite upgrade template and later-game materials; the trimming station (step 3) writes it. */
	public static final Item BLANK_TRIM_TEMPLATE = register("blank_trim_template", Item::new, new Item.Properties());
	/**
	 * Carries {@code trimsgalore:design}; smithing uses it up, the copy recipe duplicates it. Always glints (like a
	 * written book); its item name is the design's name (see {@link WrittenTrimTemplateItem}).
	 */
	public static final Item WRITTEN_TRIM_TEMPLATE = register("written_trim_template", WrittenTrimTemplateItem::new,
		new Item.Properties()
			.component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true)
			// The name is the title and the item type is the subtitle, so the design's own name line is hidden here.
			.component(DataComponents.TOOLTIP_DISPLAY,
				new TooltipDisplay(false, new LinkedHashSet<>(List.of(TrimsGaloreComponents.DESIGN)))));

	/** A view of the player's knowledge and saved dusts (never carried state); using it opens the screen on the client. */
	public static final Item TRIMMING_JOURNAL = register("trimming_journal", TrimmingJournalItem::new, new Item.Properties().stacksTo(1));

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
			ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace("ingredients")))
			.register(entries -> entries.accept(BLANK_TRIM_TEMPLATE));
		CreativeModeTabEvents.modifyOutputEvent(
			ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace("ingredients")))
			.register(entries -> {
				entries.accept(TRIMMING_ESSENCE);
				entries.accept(STYLISH_GEM);
			});
		CreativeModeTabEvents.modifyOutputEvent(
			ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace("tools_and_utilities")))
			.register(entries -> {
				entries.accept(MORTAR_AND_PESTLE);
				entries.accept(TRIMMING_JOURNAL);
			});
	}
}
