package io.github.mackle449.trimsgalore.client.compat.emi;

import dev.emi.emi.api.EmiApi;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiInfoRecipe;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.Comparison;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.client.DevSceneCapture;
import io.github.mackle449.trimsgalore.client.compat.viewer.DustKind;
import io.github.mackle449.trimsgalore.client.compat.viewer.ViewerRecipes;
import io.github.mackle449.trimsgalore.client.compat.viewer.ViewerRecipes.Category;
import io.github.mackle449.trimsgalore.client.compat.viewer.ViewerRecipes.Shown;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * EMI (optional; nothing outside this package refers to it): the same pages as the JEI plugin, in EMI's own widgets.
 * EMI finds it by the annotation (NeoForge) or the {@code emi} entrypoint (Fabric).
 */
@EmiEntrypoint
public final class TrimsGaloreEmiPlugin implements EmiPlugin {
	@Override
	public void register(EmiRegistry registry) {
		Item dust = TrimsGaloreItems.TRIMMING_DUST.get();
		registry.setDefaultComparison(dust, Comparison.compareData(stack -> DustKind.of(stack.getItemStack())));
		// Each goes right after the bare dust, so the last one first.
		List<ItemStack> examples = ViewerRecipes.exampleDusts(RandomSource.create());
		for (int i = examples.size() - 1; i >= 0; i--) {
			registry.addEmiStackAfter(EmiStack.of(examples.get(i)), EmiStack.of(dust));
		}

		Map<Category, EmiRecipeCategory> tabs = new EnumMap<>(Category.class);
		for (Category category : Category.values()) {
			EmiRecipeCategory tab = new EmiRecipeCategory(TrimsGalore.id(category.path()), EmiStack.of(category.icon())) {
				@Override
				public Component getName() {
					return category.title();
				}
			};
			tabs.put(category, tab);
			registry.addCategory(tab);
			registry.addWorkstation(tab, EmiStack.of(category.station()));
		}

		Map<String, EmiRecipe> info = new LinkedHashMap<>();
		for (String name : ViewerRecipes.INFO_ITEMS) {
			Item item = BuiltInRegistries.ITEM.get(TrimsGalore.id(name));
			// '/' marks a recipe that is not in the recipe manager.
			info.put(name, new EmiInfoRecipe(ViewerRecipes.infoStacks(item).stream().<EmiIngredient>map(EmiStack::of).toList(),
				List.of(Component.translatable("jei.trimsgalore.info." + name)), TrimsGalore.id("/info/" + name)));
		}
		info.values().forEach(registry::addRecipe);

		ViewerRecipes.recipes(RandomSource.create()).forEach((category, recipes) -> {
			int index = 0;
			for (Shown recipe : recipes) {
				registry.addRecipe(new EmiPage(tabs.get(category), category, recipe, index++));
			}
		});
		addSceneShots(tabs, info);
	}

	/** Dev only: with the scene capture running, shots of the pages after it. */
	private static void addSceneShots(Map<Category, EmiRecipeCategory> tabs, Map<String, EmiRecipe> info) {
		if (System.getProperty("trimsgalore.sceneShots") == null) {
			return;
		}
		tabs.forEach((category, tab) -> shot("emi_" + category.path(), () -> EmiApi.displayRecipeCategory(tab)));
		info.forEach((name, recipe) -> shot("emi_info_" + name, () -> EmiApi.displayRecipe(recipe)));
		DevSceneCapture.mortarPages("emi", mc -> open(mc, () -> EmiApi.displayRecipeCategory(tabs.get(Category.MORTAR))));
		shot("emi_blaze_mortar", () -> EmiApi.displayUses(EmiStack.of(Items.BLAZE_POWDER)));
		shot("emi_gem", () -> EmiApi.displayUses(EmiStack.of(TrimsGaloreItems.STYLISH_GEM.get())));
		shot("emi_list", () -> EmiApi.setSearchText("@trimsgalore"));
	}

	private static void shot(String name, Runnable show) {
		DevSceneCapture.EXTRA_SHOTS.put(name + ".png", mc -> open(mc, show));
	}

	/** EMI opens its view over a container screen. */
	private static void open(Minecraft mc, Runnable show) {
		mc.setScreen(new InventoryScreen(mc.player));
		show.run();
	}

	static List<EmiStack> stacks(List<ItemStack> items) {
		return items.stream().map(EmiStack::of).toList();
	}
}
