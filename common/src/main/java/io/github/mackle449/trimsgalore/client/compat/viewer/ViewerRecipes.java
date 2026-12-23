package io.github.mackle449.trimsgalore.client.compat.viewer;

import io.github.mackle449.trimsgalore.TrimsGalore;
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
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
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
 * The recipes a recipe viewer (JEI, REI) lists. The lists from the rule classes are free of item stacks (testable);
 * {@link #recipes()} turns them into stacks. One additive or gem per dust: the default world. Knowledge gates are ignored.
 */
public final class ViewerRecipes {
	public record Mortar(List<Part> inputs, MortarRules.Product output) {
	}

	public enum Ground {
		TRIMMED_ARMOR, DESIGN_ARMOR, TEMPLATE
	}

	public record Shards(Ground ground, int count) {
	}

	private ViewerRecipes() {
	}

	/** The materials with a pigment, in id order. */
	public static List<ResourceKey<TrimMaterial>> materials(PigmentTable pigments) {
		return pigments.pigments().keySet().stream().map(id -> ResourceKey.create(Registries.TRIM_MATERIAL, id)).toList();
	}

	public static List<Mortar> grinding(PigmentTable pigments) {
		List<Mortar> out = new ArrayList<>();
		materials(pigments).forEach(material -> add(out, new Part.Material(material)));
		return out;
	}

	/** One example dust with each style's additive, then with a glow ink sac. Empty without pigments. */
	public static List<Mortar> styling(PigmentTable pigments, List<Holder<TrimStyle>> styles) {
		List<Mortar> out = new ArrayList<>();
		List<ResourceKey<TrimMaterial>> materials = materials(pigments);
		if (materials.isEmpty()) {
			return out;
		}
		Part dust = new Part.Dust(DustComposition.of(materials.getFirst()), Optional.empty(), false, false);
		styles.forEach(style -> add(out, dust, new Part.Additive(style)));
		if (TrimsGaloreConfig.syncedAllowGlow()) {
			add(out, dust, new Part.GlowInk());
		}
		return out;
	}

	/** Gem + additive; the rules refuse styles without a special look. */
	public static List<Mortar> special(List<Holder<TrimStyle>> styles) {
		List<Mortar> out = new ArrayList<>();
		styles.forEach(style -> add(out, new Part.Gem(), new Part.Additive(style)));
		return out;
	}

	public static List<Shards> shards(ShardRules rules) {
		return List.of(new Shards(Ground.TRIMMED_ARMOR, rules.trimAmount(false)), new Shards(Ground.DESIGN_ARMOR, rules.trimAmount(true)),
			new Shards(Ground.TEMPLATE, rules.template())).stream().filter(shards -> shards.count() > 0).toList();
	}

	private static void add(List<Mortar> out, Part... parts) {
		if (MortarRules.grind(List.of(parts)) instanceof MortarRules.Result.Ok ok) {
			out.add(new Mortar(List.of(parts), ok.product()));
		}
	}

	/** One category each, in the order a viewer lists them; the id's path also names the title's lang key. */
	public enum Category {
		MORTAR_GRINDING(1), MORTAR_STYLING(1), MORTAR_SPECIAL(1), GRINDSTONE_SHARDS(1), DUST_TRIMMING(1), DESIGN_TRIMMING(1), TEMPLATE_COPY(3);

		private final int rows;

		Category(int rows) {
			this.rows = rows;
		}

		public String path() {
			return name().toLowerCase(Locale.ROOT);
		}

		/** Input rows, three slots each. */
		public int rows() {
			return rows;
		}

		public Item icon() {
			return switch (this) {
				case DESIGN_TRIMMING -> TrimsGaloreItems.WRITTEN_TRIM_TEMPLATE.get();
				case TEMPLATE_COPY -> TrimsGaloreItems.BLANK_TRIM_TEMPLATE.get();
				default -> station();
			};
		}

		public Item station() {
			return switch (this) {
				case MORTAR_GRINDING, MORTAR_STYLING, MORTAR_SPECIAL -> TrimsGaloreItems.MORTAR_AND_PESTLE.get();
				case GRINDSTONE_SHARDS -> Items.GRINDSTONE;
				case DUST_TRIMMING, DESIGN_TRIMMING -> Items.SMITHING_TABLE;
				case TEMPLATE_COPY -> Items.CRAFTING_TABLE;
			};
		}
	}

	/** Items with an info page; the text is {@code jei.trimsgalore.info.<item>}. */
	public static final List<String> INFO_ITEMS = List.of("dust_tuner", "trimming_dust");

	/** One recipe on screen; each input slot cycles through its stacks. */
	public record Shown(List<List<ItemStack>> inputs, ItemStack output) {
	}

	/** Every category's recipes from the synced tables; empty outside a world. */
	public static Map<Category, List<Shown>> recipes() {
		Map<Category, List<Shown>> out = new EnumMap<>(Category.class);
		for (Category category : Category.values()) {
			out.put(category, new ArrayList<>());
		}
		if (Minecraft.getInstance().level == null) {
			return out;
		}
		HolderLookup.Provider registries = Minecraft.getInstance().level.registryAccess();
		List<Holder<TrimStyle>> styles = registries.lookupOrThrow(TrimStyle.KEY).listElements()
			.<Holder<TrimStyle>>map(style -> style).toList();
		PigmentTable pigments = PigmentTable.synced();
		out.get(Category.MORTAR_GRINDING).addAll(shown(grinding(pigments)));
		out.get(Category.MORTAR_STYLING).addAll(shown(styling(pigments, styles)));
		out.get(Category.MORTAR_SPECIAL).addAll(shown(special(styles)));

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
			out.get(Category.DESIGN_TRIMMING).add(shown(designed, written, chestplate, ingot));
			out.get(Category.TEMPLATE_COPY).addAll(List.of(copy(written), copy(new ItemStack(TrimsGaloreItems.BLANK_TRIM_TEMPLATE.get()))));
		}

		for (Shards ground : shards(ShardRules.synced())) {
			ItemStack input = switch (ground.ground()) {
				case TRIMMED_ARMOR -> vanillaTrimmed(registries, sentry);
				case DESIGN_ARMOR -> designed;
				case TEMPLATE -> sentryTemplate;
			};
			if (!input.isEmpty()) {
				out.get(Category.GRINDSTONE_SHARDS).add(shown(new ItemStack(TrimsGaloreItems.TRIM_SHARDS.get(), ground.count()), input));
			}
		}
		materials(pigments).stream().findFirst().ifPresent(material -> {
			ItemStack dust = new MortarRules.Product(1, DustComposition.of(material), Optional.empty(), false).toStack();
			for (Holder.Reference<TrimPattern> pattern : patterns) {
				Item template = BuiltInRegistries.ITEM.getValue(VanillaDesigns.templateItemId(pattern.key().identifier()));
				ItemStack result = DustTrimRecipe.applyDust(chestplate, dust, pattern);
				if (template != Items.AIR && !result.isEmpty()) {
					out.get(Category.DUST_TRIMMING).add(shown(result, new ItemStack(template), chestplate, dust));
				}
			}
		});
		return out;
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

	private static List<Shown> shown(List<Mortar> recipes) {
		return recipes.stream().map(recipe -> new Shown(
			recipe.inputs().stream().map(ViewerRecipes::stacks).toList(), recipe.output().toStack())).toList();
	}

	private static Shown shown(ItemStack output, ItemStack... inputs) {
		return new Shown(Stream.of(inputs).map(List::of).toList(), output);
	}

	/** The crafting grid {@link CopyTemplateRecipe} matches. */
	private static Shown copy(ItemStack template) {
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
}
