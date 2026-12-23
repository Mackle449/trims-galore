package io.github.mackle449.trimsgalore.client.compat.rei;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.client.DevSceneCapture;
import io.github.mackle449.trimsgalore.client.compat.viewer.ViewerRecipes;
import io.github.mackle449.trimsgalore.client.compat.viewer.ViewerRecipes.Category;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import java.util.stream.Stream;
import me.shedaniel.rei.api.client.REIRuntime;
import me.shedaniel.rei.api.client.plugins.REIClientPlugin;
import me.shedaniel.rei.api.client.registry.category.CategoryRegistry;
import me.shedaniel.rei.api.client.registry.display.DisplayRegistry;
import me.shedaniel.rei.api.client.registry.entry.EntryRegistry;
import me.shedaniel.rei.api.client.view.ViewSearchBuilder;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.util.EntryIngredients;
import me.shedaniel.rei.api.common.util.EntryStacks;
import me.shedaniel.rei.plugin.common.BuiltinPlugin;
import me.shedaniel.rei.plugin.common.displays.DefaultInformationDisplay;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * REI (optional; nothing outside this package refers to it): the same pages as the JEI plugin. REI finds it by the
 * {@code rei_client} entrypoint (Fabric) or the annotated subclass (NeoForge).
 */
public class TrimsGaloreReiPlugin implements REIClientPlugin {
	private static CategoryIdentifier<ReiDisplay> id(Category category) {
		return CategoryIdentifier.of(TrimsGalore.id(category.path()));
	}

	@Override
	public void registerCategories(CategoryRegistry registry) {
		for (Category category : Category.values()) {
			registry.add(new ReiCategory(id(category), category));
			registry.addWorkstations(id(category), EntryStacks.of(category.station()));
		}
	}

	@Override
	public void registerEntries(EntryRegistry registry) {
		registry.addEntriesAfter(EntryStacks.of(TrimsGaloreItems.TRIMMING_DUST.get()),
			ViewerRecipes.exampleDusts(RandomSource.create()).stream().map(EntryStacks::of).toList());
	}

	@Override
	public void registerDisplays(DisplayRegistry registry) {
		for (String name : ViewerRecipes.INFO_ITEMS) {
			Item item = BuiltInRegistries.ITEM.getValue(TrimsGalore.id(name));
			registry.add(DefaultInformationDisplay.createFromEntries(EntryIngredients.ofItemStacks(ViewerRecipes.infoStacks(item)),
				item.getName(item.getDefaultInstance())).line(Component.translatable("jei.trimsgalore.info." + name)));
		}
		ViewerRecipes.recipes(RandomSource.create()).forEach((category, recipes) ->
			recipes.forEach(recipe -> registry.add(new ReiDisplay(id(category), recipe))));
		addSceneShots();
	}

	/** Dev only: with the scene capture running, shots of the pages after it. */
	private static void addSceneShots() {
		if (System.getProperty("trimsgalore.sceneShots") == null) {
			return;
		}
		Stream.concat(Stream.of(Category.values()).map(TrimsGaloreReiPlugin::id), Stream.of(BuiltinPlugin.INFO)).forEach(category ->
			DevSceneCapture.EXTRA_SHOTS.put("rei_" + category.getPath().substring(category.getPath().lastIndexOf('/') + 1) + ".png",
				mc -> open(mc, ViewSearchBuilder.builder().addCategory(category))));
		DevSceneCapture.mortarPages("rei", mc -> open(mc, ViewSearchBuilder.builder().addCategory(id(Category.MORTAR))));
		DevSceneCapture.EXTRA_SHOTS.put("rei_blaze_mortar.png",
			mc -> open(mc, ViewSearchBuilder.builder().addUsagesFor(EntryStacks.of(Items.BLAZE_POWDER))
				.setPreferredOpenedCategory(id(Category.MORTAR))));
		DevSceneCapture.EXTRA_SHOTS.put("rei_blaze_tuner.png", mc -> open(mc, ViewSearchBuilder.builder()
			.addUsagesFor(EntryStacks.of(Items.BLAZE_POWDER)).setPreferredOpenedCategory(id(Category.DUST_TUNER))));
		DevSceneCapture.EXTRA_SHOTS.put("rei_list.png", mc -> {
			mc.gui.setScreen(new InventoryScreen(mc.player));
			REIRuntime.getInstance().getSearchTextField().setText("@trimsgalore");
		});
	}

	/** REI opens its view over a container screen. */
	private static void open(Minecraft mc, ViewSearchBuilder view) {
		mc.gui.setScreen(new InventoryScreen(mc.player));
		view.open();
	}
}
