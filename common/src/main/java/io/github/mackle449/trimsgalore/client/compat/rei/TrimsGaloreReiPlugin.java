package io.github.mackle449.trimsgalore.client.compat.rei;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.client.DevSceneCapture;
import io.github.mackle449.trimsgalore.client.compat.viewer.ViewerRecipes;
import io.github.mackle449.trimsgalore.client.compat.viewer.ViewerRecipes.Category;
import java.util.stream.Stream;
import me.shedaniel.rei.api.client.plugins.REIClientPlugin;
import me.shedaniel.rei.api.client.registry.category.CategoryRegistry;
import me.shedaniel.rei.api.client.registry.display.DisplayRegistry;
import me.shedaniel.rei.api.client.view.ViewSearchBuilder;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.util.EntryStacks;
import me.shedaniel.rei.plugin.common.BuiltinPlugin;
import me.shedaniel.rei.plugin.common.displays.DefaultInformationDisplay;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;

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
	public void registerDisplays(DisplayRegistry registry) {
		for (String name : ViewerRecipes.INFO_ITEMS) {
			Item item = BuiltInRegistries.ITEM.getValue(TrimsGalore.id(name));
			registry.add(DefaultInformationDisplay.createFromEntry(EntryStacks.of(item), item.getName(item.getDefaultInstance()))
				.line(Component.translatable("jei.trimsgalore.info." + name)));
		}
		ViewerRecipes.recipes().forEach((category, recipes) ->
			recipes.forEach(recipe -> registry.add(new ReiDisplay(id(category), recipe))));
		addSceneShots();
	}

	/** Dev only: with the scene capture running, one shot of each category (and the info pages) after it. */
	private static void addSceneShots() {
		if (System.getProperty("trimsgalore.sceneShots") == null) {
			return;
		}
		Stream.concat(Stream.of(Category.values()).map(TrimsGaloreReiPlugin::id), Stream.of(BuiltinPlugin.INFO)).forEach(category ->
			DevSceneCapture.EXTRA_SHOTS.put("rei_" + category.getPath().substring(category.getPath().lastIndexOf('/') + 1) + ".png", mc -> {
				// REI opens its view over a container screen.
				mc.gui.setScreen(new InventoryScreen(mc.player));
				ViewSearchBuilder.builder().addCategory(category).open();
			}));
	}
}
