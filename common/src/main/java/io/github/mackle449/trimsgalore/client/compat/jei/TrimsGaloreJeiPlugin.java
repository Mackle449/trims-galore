package io.github.mackle449.trimsgalore.client.compat.jei;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.client.DevSceneCapture;
import io.github.mackle449.trimsgalore.client.station.VanillaDesigns;
import io.github.mackle449.trimsgalore.config.TrimsGaloreConfig;
import io.github.mackle449.trimsgalore.grindstone.ShardRules;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.mortar.MortarRules;
import io.github.mackle449.trimsgalore.mortar.MortarRules.Part;
import io.github.mackle449.trimsgalore.pricing.PigmentTable;
import io.github.mackle449.trimsgalore.recipe.CopyTemplateRecipe;
import io.github.mackle449.trimsgalore.recipe.DesignTrimRecipe;
import io.github.mackle449.trimsgalore.recipe.DustTrimRecipe;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.TrimDesign;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import net.minecraft.world.item.equipment.trim.TrimPattern;

/**
 * JEI (optional; nothing outside this package refers to it): our recipes JEI can't read from the recipe manager. JEI
 * finds it by the annotation (NeoForge) or the {@code jei_mod_plugin} entrypoint (Fabric). Knowledge gates are ignored.
 */
@JeiPlugin
public final class TrimsGaloreJeiPlugin implements IModPlugin {
	private static final IRecipeType<JeiCategory.Shown> GRINDING = type("mortar_grinding");
	private static final IRecipeType<JeiCategory.Shown> STYLING = type("mortar_styling");
	private static final IRecipeType<JeiCategory.Shown> SPECIAL = type("mortar_special");
	private static final IRecipeType<JeiCategory.Shown> SHARDS = type("grindstone_shards");
	private static final IRecipeType<JeiCategory.Shown> DUST_TRIMMING = type("dust_trimming");
	private static final IRecipeType<JeiCategory.Shown> DESIGN_TRIMMING = type("design_trimming");
	private static final IRecipeType<JeiCategory.Shown> TEMPLATE_COPY = type("template_copy");

	private static IRecipeType<JeiCategory.Shown> type(String path) {
		return IRecipeType.create(TrimsGalore.MOD_ID, path, JeiCategory.Shown.class);
	}

	@Override
	public Identifier getPluginUid() {
		return TrimsGalore.id("jei");
	}

	@Override
	public void registerCategories(IRecipeCategoryRegistration registration) {
		var gui = registration.getJeiHelpers().getGuiHelper();
		Item mortar = TrimsGaloreItems.MORTAR_AND_PESTLE.get();
		registration.addRecipeCategories(
			new JeiCategory(GRINDING, gui, mortar, 1), new JeiCategory(STYLING, gui, mortar, 1), new JeiCategory(SPECIAL, gui, mortar, 1),
			new JeiCategory(SHARDS, gui, Items.GRINDSTONE, 1), new JeiCategory(DUST_TRIMMING, gui, Items.SMITHING_TABLE, 1),
			new JeiCategory(DESIGN_TRIMMING, gui, TrimsGaloreItems.WRITTEN_TRIM_TEMPLATE.get(), 1),
			new JeiCategory(TEMPLATE_COPY, gui, TrimsGaloreItems.BLANK_TRIM_TEMPLATE.get(), 3));
	}

	@Override
	public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
		Item mortar = TrimsGaloreItems.MORTAR_AND_PESTLE.get();
		for (IRecipeType<?> type : List.of(GRINDING, STYLING, SPECIAL)) {
			registration.addCraftingStation(type, mortar);
		}
		registration.addCraftingStation(SHARDS, Items.GRINDSTONE);
		registration.addCraftingStation(DUST_TRIMMING, Items.SMITHING_TABLE);
		registration.addCraftingStation(DESIGN_TRIMMING, Items.SMITHING_TABLE);
		registration.addCraftingStation(TEMPLATE_COPY, Items.CRAFTING_TABLE);
	}

	@Override
	public void registerRecipes(IRecipeRegistration registration) {
		for (String item : List.of("dust_tuner", "trimming_dust")) {
			registration.addIngredientInfo(BuiltInRegistries.ITEM.getValue(TrimsGalore.id(item)),
				Component.translatable("jei.trimsgalore.info." + item));
		}
		if (Minecraft.getInstance().level == null) {
			return;
		}
		HolderLookup.Provider registries = Minecraft.getInstance().level.registryAccess();
		List<Holder<TrimStyle>> styles = registries.lookupOrThrow(TrimStyle.KEY).listElements()
			.<Holder<TrimStyle>>map(style -> style).toList();
		PigmentTable pigments = PigmentTable.synced();
		registration.addRecipes(GRINDING, shown(JeiRecipes.grinding(pigments)));
		registration.addRecipes(STYLING, shown(JeiRecipes.styling(pigments, styles)));
		registration.addRecipes(SPECIAL, shown(JeiRecipes.special(styles)));

		ItemStack chestplate = new ItemStack(Items.IRON_CHESTPLATE);
		ItemStack sentryTemplate = new ItemStack(Items.SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE);
		List<Holder.Reference<TrimPattern>> patterns = registries.lookupOrThrow(Registries.TRIM_PATTERN).listElements()
			.filter(pattern -> pattern.key().identifier().getNamespace().equals("minecraft")).toList();

		ItemStack designed = ItemStack.EMPTY;
		Optional<Holder.Reference<TrimPattern>> sentry = patterns.stream()
			.filter(pattern -> pattern.key().identifier().getPath().equals("sentry")).findFirst();
		Optional<TrimDesign> design = sentry
			.flatMap(pattern -> VanillaDesigns.load(Minecraft.getInstance().getResourceManager(), pattern.value()));
		if (design.isPresent()) {
			ItemStack written = new ItemStack(TrimsGaloreItems.WRITTEN_TRIM_TEMPLATE.get());
			written.set(TrimsGaloreComponents.DESIGN.get(), design.get());
			ItemStack ingot = new ItemStack(Items.GOLD_INGOT);
			designed = new DesignTrimRecipe(new Recipe.CommonInfo(false), Ingredient.of(written.getItem()), Ingredient.of(Items.IRON_CHESTPLATE),
				Ingredient.of(Items.GOLD_INGOT)).assemble(new SmithingRecipeInput(written, chestplate, ingot));
			registration.addRecipes(DESIGN_TRIMMING, List.of(shown(designed, written, chestplate, ingot)));
			registration.addRecipes(TEMPLATE_COPY, List.of(copy(written), copy(new ItemStack(TrimsGaloreItems.BLANK_TRIM_TEMPLATE.get()))));
		}

		List<JeiCategory.Shown> shards = new ArrayList<>();
		for (JeiRecipes.Shards ground : JeiRecipes.shards(ShardRules.synced())) {
			ItemStack input = switch (ground.ground()) {
				case TRIMMED_ARMOR -> vanillaTrimmed(registries, sentry);
				case DESIGN_ARMOR -> designed;
				case TEMPLATE -> sentryTemplate;
			};
			if (!input.isEmpty()) {
				shards.add(shown(new ItemStack(TrimsGaloreItems.TRIM_SHARDS.get(), ground.count()), input));
			}
		}
		registration.addRecipes(SHARDS, shards);

		JeiRecipes.materials(pigments).stream().findFirst().ifPresent(material -> {
			ItemStack dust = new MortarRules.Product(1, DustComposition.of(material), Optional.empty(), false).toStack();
			List<JeiCategory.Shown> trimming = new ArrayList<>();
			for (Holder.Reference<TrimPattern> pattern : patterns) {
				Item template = BuiltInRegistries.ITEM.getValue(VanillaDesigns.templateItemId(pattern.key().identifier()));
				ItemStack result = DustTrimRecipe.applyDust(chestplate, dust, pattern);
				if (template != Items.AIR && !result.isEmpty()) {
					trimming.add(shown(result, new ItemStack(template), chestplate, dust));
				}
			}
			registration.addRecipes(DUST_TRIMMING, trimming);
		});
	}

	private static ItemStack vanillaTrimmed(HolderLookup.Provider registries, Optional<Holder.Reference<TrimPattern>> pattern) {
		ItemStack armor = new ItemStack(Items.IRON_CHESTPLATE);
		Holder<TrimMaterial> gold = new ItemStack(Items.GOLD_INGOT).get(DataComponents.PROVIDES_TRIM_MATERIAL);
		if (gold == null || pattern.isEmpty()) {
			return ItemStack.EMPTY;
		}
		armor.set(DataComponents.TRIM, new ArmorTrim(gold, pattern.get()));
		return armor;
	}

	private static List<JeiCategory.Shown> shown(List<JeiRecipes.Mortar> recipes) {
		return recipes.stream().map(recipe -> new JeiCategory.Shown(
			recipe.inputs().stream().map(TrimsGaloreJeiPlugin::stacks).toList(), recipe.output().toStack())).toList();
	}

	private static JeiCategory.Shown shown(ItemStack output, ItemStack... inputs) {
		return new JeiCategory.Shown(Stream.of(inputs).map(List::of).toList(), output);
	}

	/** The crafting grid {@link CopyTemplateRecipe} matches. */
	private static JeiCategory.Shown copy(ItemStack template) {
		ItemStack[] grid = new ItemStack[9];
		for (int i = 0; i < grid.length; i++) {
			grid[i] = i == CopyTemplateRecipe.TEMPLATE_SLOT ? template
				: new ItemStack(i == CopyTemplateRecipe.OBSIDIAN_SLOT ? TrimsGaloreConfig.displayedItem() : Items.DIAMOND);
		}
		return shown(template.copyWithCount(2), grid);
	}

	/** The items that stand for one bowl part. */
	private static List<ItemStack> stacks(Part part) {
		return switch (part) {
			case Part.Material material -> BuiltInRegistries.ITEM.stream().map(ItemStack::new)
				.filter(stack -> provides(stack, material.material())).toList();
			case Part.Dust dust -> List.of(new MortarRules.Product(1, dust.composition(), dust.style(), dust.glow()).toStack());
			case Part.Additive additive -> BuiltInRegistries.ITEM.stream().map(ItemStack::new)
				.filter(additive.style().value().additive()::test).toList();
			case Part.GlowInk sac -> List.of(new ItemStack(Items.GLOW_INK_SAC));
			case Part.Gem gem -> List.of(new ItemStack(TrimsGaloreItems.STYLISH_GEM.get()));
			case Part.Other other -> List.of();
		};
	}

	private static boolean provides(ItemStack stack, ResourceKey<TrimMaterial> material) {
		Holder<TrimMaterial> provided = stack.get(DataComponents.PROVIDES_TRIM_MATERIAL);
		return provided != null && provided.is(material);
	}

	/** Dev only: with the scene capture running, one shot of each category (and the tuner's info page) after it. */
	@Override
	public void onRuntimeAvailable(IJeiRuntime runtime) {
		if (System.getProperty("trimsgalore.sceneShots") == null) {
			return;
		}
		for (IRecipeType<?> type : List.of(GRINDING, STYLING, SPECIAL, SHARDS, DUST_TRIMMING, DESIGN_TRIMMING, TEMPLATE_COPY,
				RecipeTypes.INFORMATION)) {
			DevSceneCapture.EXTRA_SHOTS.put("jei_" + type.getUid().getPath() + ".png",
				mc -> runtime.getRecipesGui().showTypes(List.of(type)));
		}
	}
}
