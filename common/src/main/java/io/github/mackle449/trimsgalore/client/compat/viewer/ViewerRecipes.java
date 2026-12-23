package io.github.mackle449.trimsgalore.client.compat.viewer;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.client.station.VanillaDesigns;
import io.github.mackle449.trimsgalore.config.TrimsGaloreConfig;
import io.github.mackle449.trimsgalore.grindstone.ShardRules;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.mortar.MortarRules;
import io.github.mackle449.trimsgalore.mortar.MortarRules.Part;
import io.github.mackle449.trimsgalore.pricing.DustBill;
import io.github.mackle449.trimsgalore.pricing.DustDesign;
import io.github.mackle449.trimsgalore.pricing.DustPricing;
import io.github.mackle449.trimsgalore.pricing.DustTuning;
import io.github.mackle449.trimsgalore.pricing.PigmentTable;
import io.github.mackle449.trimsgalore.recipe.CopyTemplateRecipe;
import io.github.mackle449.trimsgalore.recipe.DesignTrimRecipe;
import io.github.mackle449.trimsgalore.recipe.DustTrimRecipe;
import io.github.mackle449.trimsgalore.station.TrimmingStations;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.TrimDesign;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import io.github.mackle449.trimsgalore.trim.TrimStyleComponent;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import io.github.mackle449.trimsgalore.tuner.DustTuner;
import io.github.mackle449.trimsgalore.tuner.DustTuners;
import io.github.mackle449.trimsgalore.tuner.TunerBill;
import io.github.mackle449.trimsgalore.tuner.TunerSettings;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.IntFunction;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.ARGB;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import net.minecraft.world.item.equipment.trim.TrimPattern;
import org.jspecify.annotations.Nullable;

/**
 * The recipes a recipe viewer (JEI, REI) lists; the viewers only draw them. The mortar, tuner, example and shards lists
 * are free of item stacks (testable); {@link #recipes} turns them into stacks. Knowledge gates are ignored.
 */
public final class ViewerRecipes {
	/** Alternating draws of one mortar recipe. */
	private static final int DRAWS = 12;
	/** The viewers' input grid: the bowl holds 8, and longer tuner bills are redrawn. */
	public static final int GRID = 8;

	/** One mortar recipe: {@code inputs.get(slot).get(i)} grind into {@code outputs.get(i)}. */
	public record Mortar(List<List<Part>> inputs, List<MortarRules.Product> outputs) {
	}

	/** One tuner craft of one dust: the design and the server's price for it. */
	public record Tuned(TrimPalette palette, TunerSettings settings, DustBill bill) {
		/** As many as {@link TunerBill#craft} makes rows. */
		public int rows() {
			return (bill.base() > 0 ? 1 : 0) + bill.materials().size() + (settings.style().isPresent() && bill.additive() > 0 ? 1 : 0)
				+ (bill.glowInk() > 0 ? 1 : 0);
		}
	}

	/** One example dust; {@code tuned} is its palette when it is tuned dust. */
	public record Example(@Nullable DustComposition composition, Optional<Holder<TrimStyle>> style, boolean glow,
			@Nullable TrimPalette tuned) {
		public String kind() {
			return DustKind.of(composition, style.isPresent() || glow ? new TrimStyleComponent(style, glow) : null, tuned != null);
		}

		public ItemStack toStack() {
			return tuned != null ? DustTuner.tunedDust(tuned, TunerSettings.NONE, 1)
				: new MortarRules.Product(1, composition, style, glow).toStack();
		}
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

	/**
	 * Every mortar page, in order: grinding, mixing, styles and glow, special. Outputs come from
	 * {@link MortarRules#grind(List, int)}; a draw with several products or leftovers is left out.
	 */
	public static List<Mortar> mortar(PigmentTable pigments, List<Holder<TrimStyle>> styles, int perBowl, boolean glow, RandomSource random) {
		List<Mortar> out = new ArrayList<>();
		List<ResourceKey<TrimMaterial>> materials = materials(pigments);
		if (materials.isEmpty()) {
			return out;
		}
		materials.forEach(material -> add(out, perBowl, List.of(List.of(new Part.Material(material)))));
		for (int size : new int[] {2, 3, 4, 8}) {
			add(out, perBowl, draws(DRAWS, i -> mixing(size, materials, styles, glow, random)));
		}

		// What one additive covers under the easier-recipes rule, next to its own slot (and, restyling, the gem's).
		int styled = perBowl == 1 ? 1 : GRID - 1;
		int restyled = perBowl == 1 ? 1 : GRID - 2;
		Part ink = new Part.GlowInk();
		Part gem = new Part.Gem();
		for (Holder<TrimStyle> style : styles) {
			add(out, perBowl, draws(DRAWS, i -> with(Collections.nCopies(styled, colored(materials, random)), new Part.Additive(style))));
		}
		if (glow) {
			add(out, perBowl, draws(DRAWS, i -> List.of(colored(materials, random), ink)));
			for (Holder<TrimStyle> style : styles) {
				add(out, perBowl, draws(DRAWS, i -> List.of(colored(materials, random), new Part.Additive(style), ink)));
			}
		}

		List<Holder<TrimStyle>> specials = styles.stream().filter(style -> style.value().special()).toList();
		int n = specials.size();
		specials.forEach(style -> add(out, perBowl, List.of(List.of(gem, new Part.Additive(style)))));
		if (glow) {
			specials.forEach(style -> add(out, perBowl, List.of(List.of(gem, new Part.Additive(style), ink))));
		}
		add(out, perBowl, draws(n, i -> with(Collections.nCopies(styled, new Part.Dust(DustComposition.of(pick(materials, random)),
			Optional.of(specials.get(i)), false, false)), gem)));
		// One per new style, so a lookup of its additive lists only its own; the old dust alternates.
		for (int to = 0; to < n; to++) {
			int target = to;
			add(out, perBowl, draws(n - 1, i -> with(Collections.nCopies(restyled, special(specials.get((target + 1 + i) % n))),
				new Part.Additive(specials.get(target)), gem)));
		}
		if (glow) {
			add(out, perBowl, draws(n, i -> List.of(special(specials.get(i)), ink)));
		}
		return out;
	}

	/** One tuner recipe without a style, one per style and one glowing. */
	public static List<Tuned> tuner(PigmentTable pigments, List<Holder<TrimStyle>> styles, DustTuning tuning, boolean glow, RandomSource random) {
		List<Tuned> out = new ArrayList<>();
		if (pigments.isEmpty()) {
			return out;
		}
		tuned(out, pigments, tuning, Optional.empty(), false, random);
		styles.forEach(style -> tuned(out, pigments, tuning, Optional.of(style), false, random));
		if (glow) {
			tuned(out, pigments, tuning, Optional.empty(), true, random);
		}
		return out;
	}

	private static void tuned(List<Tuned> out, PigmentTable pigments, DustTuning tuning, Optional<Holder<TrimStyle>> style, boolean glow,
			RandomSource random) {
		for (int attempt = 0; attempt < 100; attempt++) {
			TrimPalette palette = palette(random);
			Tuned tuned = new Tuned(palette, new TunerSettings(style, glow, Optional.empty()),
				DustPricing.price(new DustDesign(palette, style, glow), 1, pigments, tuning));
			if (tuned.rows() <= GRID) {
				out.add(tuned);
				return;
			}
		}
	}

	/** A light to dark run between two random colors: it prices in far fewer materials than 8 unrelated ones. */
	private static TrimPalette palette(RandomSource random) {
		int light = random.nextInt(0x1000000) | 0x808080;
		int dark = random.nextInt(0x1000000) & 0x5F5F5F;
		int[] shades = new int[TrimPalette.SIZE];
		for (int i = 0; i < shades.length; i++) {
			shades[i] = ARGB.srgbLerp(i / (shades.length - 1f), 0xFF000000 | light, 0xFF000000 | dark);
		}
		return TrimPalette.of(shades);
	}

	/** One example dust per kind: each material, style and special style, glow (if allowed), a mix and a tuned one. */
	public static List<Example> examples(List<ResourceKey<TrimMaterial>> materials, List<Holder<TrimStyle>> styles, boolean glow,
			RandomSource random) {
		List<Example> out = new ArrayList<>();
		if (materials.isEmpty()) {
			return out;
		}
		materials.forEach(material -> out.add(new Example(DustComposition.of(material), Optional.empty(), false, null)));
		for (Holder<TrimStyle> style : styles) {
			out.add(new Example(DustComposition.of(pick(materials, random)), Optional.of(style), false, null));
			if (style.value().special()) {
				out.add(new Example(null, Optional.of(style), false, null));
			}
		}
		if (glow) {
			out.add(new Example(DustComposition.of(pick(materials, random)), Optional.empty(), true, null));
		}
		if (materials.size() > 1) {
			out.add(new Example(DustComposition.blend(List.of(DustComposition.of(materials.get(0)), DustComposition.of(materials.get(1)))),
				Optional.empty(), false, null));
		}
		out.add(new Example(null, Optional.empty(), false, palette(random)));
		return out;
	}

	/** A raw material or colored dust, {@code size} of them: any, all of one style, or all glowing. */
	private static List<Part> mixing(int size, List<ResourceKey<TrimMaterial>> materials, List<Holder<TrimStyle>> styles, boolean glow,
			RandomSource random) {
		int mode = random.nextInt(3);
		Optional<Holder<TrimStyle>> style = mode == 1 && !styles.isEmpty() ? Optional.of(pick(styles, random)) : Optional.empty();
		boolean glowing = mode == 2 && glow;
		List<Part> parts = new ArrayList<>();
		for (int i = 0; i < size; i++) {
			if (style.isEmpty() && !glowing && random.nextBoolean()) {
				parts.add(new Part.Material(pick(materials, random)));
			} else {
				parts.add(new Part.Dust(blend(materials, random), style, glowing, false));
			}
		}
		return parts;
	}

	private static Part.Dust colored(List<ResourceKey<TrimMaterial>> materials, RandomSource random) {
		return new Part.Dust(blend(materials, random), Optional.empty(), false, false);
	}

	private static Part.Dust special(Holder<TrimStyle> style) {
		return new Part.Dust(null, Optional.of(style), false, false);
	}

	private static DustComposition blend(List<ResourceKey<TrimMaterial>> materials, RandomSource random) {
		return DustComposition.blend(Stream.generate(() -> DustComposition.of(pick(materials, random)))
			.limit(1 + random.nextInt(3)).toList());
	}

	private static <T> T pick(List<T> list, RandomSource random) {
		return list.get(random.nextInt(list.size()));
	}

	private static List<List<Part>> draws(int count, IntFunction<List<Part>> draw) {
		return IntStream.range(0, count).mapToObj(draw).toList();
	}

	private static List<Part> with(List<? extends Part> parts, Part... more) {
		return Stream.concat(parts.stream(), Stream.of(more)).toList();
	}

	/** The draws (all the same size) as one recipe, without those the rules refuse or split. */
	private static void add(List<Mortar> out, int perBowl, List<List<Part>> draws) {
		List<List<Part>> kept = new ArrayList<>();
		List<MortarRules.Product> outputs = new ArrayList<>();
		for (List<Part> parts : draws) {
			if (MortarRules.grind(parts, perBowl) instanceof MortarRules.Result.Ok ok && ok.products().size() == 1 && ok.leftovers().isEmpty()) {
				kept.add(parts);
				outputs.add(ok.product());
			}
		}
		if (!kept.isEmpty()) {
			out.add(new Mortar(IntStream.range(0, kept.getFirst().size())
				.mapToObj(slot -> kept.stream().map(parts -> parts.get(slot)).toList()).toList(), outputs));
		}
	}

	/** {@code n} entries, going round {@code list}: how lists of different lengths are lined up. */
	public static <T> List<T> cycle(List<T> list, int n) {
		return IntStream.range(0, n).mapToObj(i -> list.get(i % list.size())).toList();
	}

	public static List<Shards> shards(ShardRules rules) {
		return List.of(new Shards(Ground.TRIMMED_ARMOR, rules.trimAmount(false)), new Shards(Ground.DESIGN_ARMOR, rules.trimAmount(true)),
			new Shards(Ground.TEMPLATE, rules.template())).stream().filter(shards -> shards.count() > 0).toList();
	}

	/** One category each, in the order a viewer lists them; the id's path also names the title's lang key. */
	public enum Category {
		MORTAR(4, 2), TRIMMING_STATION(1, 1), DUST_TUNER(4, 2), GRINDSTONE_SHARDS(3, 1), DUST_TRIMMING(3, 1), DESIGN_TRIMMING(3, 1),
		TEMPLATE_COPY(3, 3);

		private final int columns;
		private final int rows;

		Category(int columns, int rows) {
			this.columns = columns;
			this.rows = rows;
		}

		public String path() {
			return name().toLowerCase(Locale.ROOT);
		}

		/** Input slots across. */
		public int columns() {
			return columns;
		}

		/** Input rows. */
		public int rows() {
			return rows;
		}

		public Component title() {
			return switch (this) {
				case MORTAR, TRIMMING_STATION, DUST_TUNER -> Component.translatable("block.trimsgalore." + station().builtInRegistryHolder()
					.key().identifier().getPath());
				default -> Component.translatable("jei.trimsgalore." + path());
			};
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
				case MORTAR -> TrimsGaloreItems.MORTAR_AND_PESTLE.get();
				case TRIMMING_STATION -> TrimmingStations.ITEM.get();
				case DUST_TUNER -> DustTuners.ITEM.get();
				case GRINDSTONE_SHARDS -> Items.GRINDSTONE;
				case DUST_TRIMMING, DESIGN_TRIMMING -> Items.SMITHING_TABLE;
				case TEMPLATE_COPY -> Items.CRAFTING_TABLE;
			};
		}
	}

	/** Items with an info page; the text is {@code jei.trimsgalore.info.<item>}. The station's text is on its recipe page. */
	public static final List<String> INFO_ITEMS = List.of("dust_tuner", "trimming_dust", "trimming_journal");

	/** The text under the station's recipe. */
	public static Component stationText() {
		return Component.translatable("jei.trimsgalore.info.trimming_station");
	}

	/** One recipe on screen. Each slot's list is empty, one stack, or N stacks that alternate together with every other N. */
	public record Shown(List<List<ItemStack>> inputs, List<ItemStack> outputs) {
	}

	/** The example dusts for a viewer's item list; modded materials' dusts stay out of it. */
	public static List<ItemStack> exampleDusts(RandomSource random) {
		return Minecraft.getInstance().level == null ? List.of()
			: examples(materials(PigmentTable.synced()).stream().filter(key -> PigmentTable.isPricingMaterial(key.identifier())).toList(),
				styles(), TrimsGaloreConfig.syncedAllowGlow(), random).stream().map(Example::toStack).toList();
	}

	/** Our dust's stacks an info page belongs to: the bare one and every example (viewers tell them apart). */
	public static List<ItemStack> infoStacks(Item item) {
		List<ItemStack> out = new ArrayList<>(List.of(new ItemStack(item)));
		if (item == TrimsGaloreItems.TRIMMING_DUST.get()) {
			out.addAll(exampleDusts(RandomSource.create()));
		}
		return out;
	}

	private static List<Holder<TrimStyle>> styles() {
		return Minecraft.getInstance().level.registryAccess().lookupOrThrow(TrimStyle.KEY).listElements()
			.<Holder<TrimStyle>>map(style -> style).toList();
	}

	/** Every category's recipes from the synced tables; empty outside a world. */
	public static Map<Category, List<Shown>> recipes(RandomSource random) {
		Map<Category, List<Shown>> out = new EnumMap<>(Category.class);
		for (Category category : Category.values()) {
			out.put(category, new ArrayList<>());
		}
		if (Minecraft.getInstance().level == null) {
			return out;
		}
		HolderLookup.Provider registries = Minecraft.getInstance().level.registryAccess();
		List<Holder<TrimStyle>> styles = styles();
		PigmentTable pigments = PigmentTable.synced();
		DustTuning tuning = DustTuning.synced();
		boolean glow = TrimsGaloreConfig.syncedAllowGlow();

		for (Mortar recipe : mortar(pigments, styles, tuning.perCraft() ? MortarRules.CAPACITY : 1, glow, random)) {
			List<Row> rows = new ArrayList<>();
			for (int i = 0; i < recipe.outputs().size(); i++) {
				int index = i;
				expand(rows, recipe.inputs().stream().map(slot -> stacks(slot.get(index))).toList(), recipe.outputs().get(i).toStack());
			}
			out.get(Category.MORTAR).add(shown(rows));
		}
		for (Tuned recipe : tuner(pigments, styles, tuning, glow, random)) {
			List<Row> rows = new ArrayList<>();
			expand(rows, TunerBill.craft(recipe.bill(), tuning, recipe.settings().style()).stream()
				.map(row -> items(row.matches()).stream().map(stack -> stack.copyWithCount(row.count())).toList()).toList(),
				DustTuner.tunedDust(recipe.palette(), recipe.settings(), 1));
			out.get(Category.DUST_TUNER).add(shown(rows));
		}

		List<Holder.Reference<TrimPattern>> patterns = registries.lookupOrThrow(Registries.TRIM_PATTERN).listElements()
			.filter(pattern -> pattern.key().identifier().getNamespace().equals("minecraft")).toList();
		List<ItemStack> armors = items(stack -> stack.is(ItemTags.TRIMMABLE_ARMOR)
			&& BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals("minecraft"));
		List<ItemStack> templates = patterns.stream()
			.map(pattern -> new ItemStack(BuiltInRegistries.ITEM.getValue(VanillaDesigns.templateItemId(pattern.key().identifier()))))
			.filter(stack -> !stack.isEmpty()).toList();
		Optional<Holder.Reference<TrimPattern>> sentry = patterns.stream()
			.filter(pattern -> pattern.key().identifier().getPath().equals("sentry")).findFirst();
		Optional<TrimDesign> design = sentry
			.flatMap(pattern -> VanillaDesigns.load(Minecraft.getInstance().getResourceManager(), pattern.value()));

		ItemStack blank = new ItemStack(TrimsGaloreItems.BLANK_TRIM_TEMPLATE.get());
		ItemStack written = new ItemStack(TrimsGaloreItems.WRITTEN_TRIM_TEMPLATE.get());
		design.ifPresent(d -> written.set(TrimsGaloreComponents.DESIGN.get(), d));
		out.get(Category.TRIMMING_STATION).add(shown(written, blank));

		List<ItemStack> designed = List.of();
		if (design.isPresent() && !armors.isEmpty()) {
			List<ItemStack> materials = items(stack -> {
				Holder<TrimMaterial> material = stack.get(DataComponents.PROVIDES_TRIM_MATERIAL);
				return material != null && material.unwrapKey().filter(key -> key.identifier().getNamespace().equals("minecraft")).isPresent();
			});
			DesignTrimRecipe recipe = new DesignTrimRecipe(new Recipe.CommonInfo(false), Ingredient.of(written.getItem()),
				Ingredient.of(Items.IRON_CHESTPLATE), Ingredient.of(Items.GOLD_INGOT));
			int n = Math.max(armors.size(), materials.size());
			List<ItemStack> bases = cycle(armors, n);
			List<ItemStack> additions = cycle(materials, n);
			out.get(Category.DESIGN_TRIMMING).add(shown(IntStream.range(0, n).mapToObj(i -> new Row(List.of(written, bases.get(i), additions.get(i)),
				recipe.assemble(new SmithingRecipeInput(written, bases.get(i), additions.get(i))))).toList()));
			ItemStack gold = new ItemStack(Items.GOLD_INGOT);
			designed = armors.stream().map(armor -> recipe.assemble(new SmithingRecipeInput(written, armor, gold))).toList();
			out.get(Category.TEMPLATE_COPY).addAll(List.of(copy(written), copy(blank)));
		}

		Holder<TrimMaterial> gold = new ItemStack(Items.GOLD_INGOT).get(DataComponents.PROVIDES_TRIM_MATERIAL);
		for (Shards ground : shards(ShardRules.synced())) {
			List<ItemStack> inputs = switch (ground.ground()) {
				case TRIMMED_ARMOR -> gold == null || sentry.isEmpty() ? List.of() : armors.stream().map(armor -> {
					ItemStack trimmed = armor.copy();
					trimmed.set(DataComponents.TRIM, new ArmorTrim(gold, sentry.get()));
					return trimmed;
				}).toList();
				case DESIGN_ARMOR -> designed;
				case TEMPLATE -> templates;
			};
			if (!inputs.isEmpty() && (ground.ground() == Ground.TEMPLATE || TrimsGaloreConfig.syncedGrindstoneStripsTrims())) {
				ItemStack result = new ItemStack(TrimsGaloreItems.TRIM_SHARDS.get(), ground.count());
				out.get(Category.GRINDSTONE_SHARDS).add(shown(inputs.stream().map(input -> new Row(List.of(input), result)).toList()));
			}
		}

		List<ItemStack> dusts = examples(materials(pigments), styles, glow, random).stream().map(Example::toStack).toList();
		if (!dusts.isEmpty() && !armors.isEmpty()) {
			int n = Math.max(armors.size(), dusts.size());
			List<ItemStack> bases = cycle(armors, n);
			List<ItemStack> additions = cycle(dusts, n);
			for (Holder.Reference<TrimPattern> pattern : patterns) {
				Item template = BuiltInRegistries.ITEM.getValue(VanillaDesigns.templateItemId(pattern.key().identifier()));
				if (template == Items.AIR) {
					continue;
				}
				ItemStack held = new ItemStack(template);
				List<Row> rows = IntStream.range(0, n).mapToObj(i -> new Row(List.of(held, bases.get(i), additions.get(i)),
					DustTrimRecipe.applyDust(bases.get(i), additions.get(i), pattern))).filter(row -> !row.output().isEmpty()).toList();
				if (!rows.isEmpty()) {
					out.get(Category.DUST_TRIMMING).add(shown(rows));
				}
			}
		}
		return out;
	}

	/** One real recipe: what one index of a {@link Shown} shows. */
	private record Row(List<ItemStack> inputs, ItemStack output) {
	}

	/** A recipe in a {@link #GRID}: a slot that takes several items gets one row for each, the other slots lined up. */
	private static void expand(List<Row> rows, List<List<ItemStack>> slots, ItemStack output) {
		int n = slots.stream().mapToInt(List::size).max().orElse(1);
		for (int i = 0; i < n; i++) {
			int index = i;
			rows.add(new Row(IntStream.range(0, GRID).mapToObj(slot -> slot >= slots.size() || slots.get(slot).isEmpty()
				? ItemStack.EMPTY : slots.get(slot).get(index % slots.get(slot).size())).toList(), output));
		}
	}

	private static Shown shown(List<Row> rows) {
		return new Shown(IntStream.range(0, rows.getFirst().inputs().size())
			.mapToObj(slot -> slot(rows.stream().map(row -> row.inputs().get(slot)).toList())).toList(),
			slot(rows.stream().map(Row::output).toList()));
	}

	/** One stack if every index has the same one, nothing if it is empty. */
	private static List<ItemStack> slot(List<ItemStack> stacks) {
		if (stacks.stream().allMatch(stack -> ItemStack.matches(stack, stacks.getFirst()))) {
			return stacks.getFirst().isEmpty() ? List.of() : List.of(stacks.getFirst());
		}
		return stacks;
	}

	private static Shown shown(ItemStack output, ItemStack... inputs) {
		return shown(List.of(new Row(List.of(inputs), output)));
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

	private static List<ItemStack> items(Predicate<ItemStack> matches) {
		return BuiltInRegistries.ITEM.stream().map(ItemStack::new).filter(matches).toList();
	}

	/** The items that stand for one bowl part. */
	private static List<ItemStack> stacks(Part part) {
		return switch (part) {
			case Part.Material material -> items(stack -> provides(stack, material.material()));
			case Part.Dust dust -> List.of(new MortarRules.Product(1, dust.composition(), dust.style(), dust.glow()).toStack());
			case Part.Additive additive -> items(additive.style().value().additive()::test);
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
