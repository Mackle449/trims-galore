package io.github.mackle449.trimsgalore.client.compat.jei;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.client.DevSceneCapture;
import io.github.mackle449.trimsgalore.client.compat.viewer.DustKind;
import io.github.mackle449.trimsgalore.client.compat.viewer.ViewerRecipes;
import io.github.mackle449.trimsgalore.client.compat.viewer.ViewerRecipes.Category;
import io.github.mackle449.trimsgalore.client.compat.viewer.ViewerRecipes.Shown;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.platform.Services;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.registration.IExtraIngredientRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * JEI (optional; nothing outside this package refers to it): our recipes JEI can't read from the recipe manager. JEI
 * finds it by the annotation (NeoForge) or the {@code jei_mod_plugin} entrypoint (Fabric).
 */
@JeiPlugin
public final class TrimsGaloreJeiPlugin implements IModPlugin {
	private static final Map<Category, RecipeType<Shown>> TYPES = new EnumMap<>(Category.class);

	static {
		for (Category category : Category.values()) {
			TYPES.put(category, RecipeType.create(TrimsGalore.MOD_ID, category.path(), Shown.class));
		}
	}

	/** For the dev scene shots. */
	private List<Shown> mortarRecipes = List.of();

	@Override
	public ResourceLocation getPluginUid() {
		return TrimsGalore.id("jei");
	}

	@Override
	public void registerItemSubtypes(ISubtypeRegistration registration) {
		registration.registerSubtypeInterpreter(TrimsGaloreItems.TRIMMING_DUST.get(), new ISubtypeInterpreter<ItemStack>() {
			@Override
			public Object getSubtypeData(ItemStack stack, UidContext context) {
				return DustKind.of(stack);
			}

			@Override
			public String getLegacyStringSubtypeInfo(ItemStack stack, UidContext context) {
				return DustKind.of(stack);
			}
		});
	}

	@Override
	public void registerExtraIngredients(IExtraIngredientRegistration registration) {
		registration.addExtraItemStacks(ViewerRecipes.exampleDusts(RandomSource.create()));
	}

	@Override
	public void registerCategories(IRecipeCategoryRegistration registration) {
		var gui = registration.getJeiHelpers().getGuiHelper();
		for (Category category : Category.values()) {
			registration.addRecipeCategories(new JeiCategory(TYPES.get(category), gui, category));
		}
	}

	@Override
	public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
		TYPES.forEach((category, type) -> registration.addRecipeCatalysts(type, category.station()));
	}

	@Override
	public void registerRecipes(IRecipeRegistration registration) {
		// EMI copies JEI's info pages, which would double the ones our EMI plugin adds.
		for (String item : Services.PLATFORM.isModLoaded("emi") ? List.<String>of() : ViewerRecipes.INFO_ITEMS) {
			registration.addItemStackInfo(ViewerRecipes.infoStacks(BuiltInRegistries.ITEM.get(TrimsGalore.id(item))),
				Component.translatable("jei.trimsgalore.info." + item));
		}
		var recipes = ViewerRecipes.recipes(RandomSource.create());
		mortarRecipes = recipes.get(Category.MORTAR);
		recipes.forEach((category, list) -> registration.addRecipes(TYPES.get(category), list));
	}

	/** Dev only: with the scene capture running, shots of the pages after it. */
	@Override
	public void onRuntimeAvailable(IJeiRuntime runtime) {
		if (System.getProperty("trimsgalore.sceneShots") == null) {
			return;
		}
		for (RecipeType<?> type : Stream.concat(TYPES.values().stream(), Stream.of(RecipeTypes.INFORMATION)).toList()) {
			DevSceneCapture.EXTRA_SHOTS.put("jei_" + type.getUid().getPath() + ".png",
				mc -> runtime.getRecipesGui().showTypes(List.of(type)));
		}
		RecipeType<Shown> mortar = TYPES.get(Category.MORTAR);
		// JEI's pages don't turn on a screen scroll, so each shot shows its own page's worth.
		for (int from = 0; from < mortarRecipes.size(); from += 5) {
			List<Shown> page = mortarRecipes.subList(from, Math.min(from + 5, mortarRecipes.size()));
			String name = "jei_mortar_p" + (from / 5 + 1);
			DevSceneCapture.EXTRA_SHOTS.put(name + ".png", mc -> runtime.getRecipesGui()
				.showRecipes(runtime.getRecipeManager().getRecipeCategory(mortar), page, List.of()));
			DevSceneCapture.EXTRA_SHOTS.put(name + "_later.png", mc -> { });
		}
		var blaze = runtime.getJeiHelpers().getFocusFactory()
			.createFocus(RecipeIngredientRole.INPUT, VanillaTypes.ITEM_STACK, new ItemStack(Items.BLAZE_POWDER));
		DevSceneCapture.EXTRA_SHOTS.put("jei_blaze_mortar.png", mc -> {
			runtime.getRecipesGui().showRecipes(runtime.getRecipeManager().getRecipeCategory(mortar), mortarRecipes, List.of(blaze));
		});
		var gem = runtime.getJeiHelpers().getFocusFactory()
			.createFocus(RecipeIngredientRole.INPUT, VanillaTypes.ITEM_STACK, new ItemStack(TrimsGaloreItems.STYLISH_GEM.get()));
		DevSceneCapture.EXTRA_SHOTS.put("jei_gem.png", mc -> {
			mc.setScreen(new InventoryScreen(mc.player));
			runtime.getRecipesGui().show(List.of(gem));
		});
		ViewerRecipes.exampleDusts(RandomSource.create()).stream().filter(stack -> TrimsGaloreComponents.TUNED.has(stack))
			.findFirst().ifPresent(tuned -> DevSceneCapture.EXTRA_SHOTS.put("jei_tuned_dust.png", mc -> runtime.getRecipesGui()
				.show(List.of(runtime.getJeiHelpers().getFocusFactory()
					.createFocus(RecipeIngredientRole.OUTPUT, VanillaTypes.ITEM_STACK, tuned)))));
		DevSceneCapture.EXTRA_SHOTS.put("jei_list.png", mc -> {
			mc.setScreen(new InventoryScreen(mc.player));
			runtime.getIngredientFilter().setFilterText("@trimsgalore");
		});
	}
}
