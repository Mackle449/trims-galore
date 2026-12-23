package io.github.mackle449.trimsgalore.client.compat.jei;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.client.DevSceneCapture;
import io.github.mackle449.trimsgalore.client.compat.viewer.ViewerRecipes;
import io.github.mackle449.trimsgalore.client.compat.viewer.ViewerRecipes.Category;
import io.github.mackle449.trimsgalore.client.compat.viewer.ViewerRecipes.Shown;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * JEI (optional; nothing outside this package refers to it): our recipes JEI can't read from the recipe manager. JEI
 * finds it by the annotation (NeoForge) or the {@code jei_mod_plugin} entrypoint (Fabric).
 */
@JeiPlugin
public final class TrimsGaloreJeiPlugin implements IModPlugin {
	private static final Map<Category, IRecipeType<Shown>> TYPES = new EnumMap<>(Category.class);

	static {
		for (Category category : Category.values()) {
			TYPES.put(category, IRecipeType.create(TrimsGalore.MOD_ID, category.path(), Shown.class));
		}
	}

	@Override
	public Identifier getPluginUid() {
		return TrimsGalore.id("jei");
	}

	@Override
	public void registerCategories(IRecipeCategoryRegistration registration) {
		var gui = registration.getJeiHelpers().getGuiHelper();
		for (Category category : Category.values()) {
			registration.addRecipeCategories(new JeiCategory(TYPES.get(category), gui, category.icon(), category.rows()));
		}
	}

	@Override
	public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
		TYPES.forEach((category, type) -> registration.addCraftingStation(type, category.station()));
	}

	@Override
	public void registerRecipes(IRecipeRegistration registration) {
		for (String item : ViewerRecipes.INFO_ITEMS) {
			registration.addIngredientInfo(BuiltInRegistries.ITEM.getValue(TrimsGalore.id(item)),
				Component.translatable("jei.trimsgalore.info." + item));
		}
		ViewerRecipes.recipes().forEach((category, recipes) -> registration.addRecipes(TYPES.get(category), recipes));
	}

	/** Dev only: with the scene capture running, one shot of each category (and the tuner's info page) after it. */
	@Override
	public void onRuntimeAvailable(IJeiRuntime runtime) {
		if (System.getProperty("trimsgalore.sceneShots") == null) {
			return;
		}
		for (IRecipeType<?> type : Stream.concat(TYPES.values().stream(), Stream.of(RecipeTypes.INFORMATION)).toList()) {
			DevSceneCapture.EXTRA_SHOTS.put("jei_" + type.getUid().getPath() + ".png",
				mc -> runtime.getRecipesGui().showTypes(List.of(type)));
		}
	}
}
