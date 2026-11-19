package io.github.mackle449.trimsgalore.client.journal;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.knowledge.KnowledgeLevels;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.PatternSource;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import io.github.mackle449.trimsgalore.trim.TrimStyleComponent;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreTrim;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import net.minecraft.world.item.equipment.trim.TrimPattern;
import net.minecraft.world.item.equipment.trim.TrimPatterns;

/**
 * The journal's guide: chapters (each unlocked at a knowledge level read from the synced {@link KnowledgeLevels}, never
 * hardcoded) and their recipe pages. The recipe grids mirror the recipe JSONs under {@code data/trimsgalore/recipe}.
 */
final class JournalChapters {
	enum Kind {
		CRAFT("screen.trimsgalore.journal.crafting"),
		SMITH("screen.trimsgalore.journal.smithing");

		final String key;

		Kind(String key) {
			this.key = key;
		}
	}

	/** One slot: alternatives cycled over time (a tag, or "any template"); empty = an empty slot. */
	record Slot(List<ItemStack> options) {
		static final Slot EMPTY = new Slot(List.of());

		static Slot of(ItemStack stack) {
			return new Slot(List.of(stack));
		}

		ItemStack at(long seconds) {
			return options.isEmpty() ? ItemStack.EMPTY : options.get((int) (seconds % options.size()));
		}
	}

	/** A recipe page: a 3x3 grid for crafting (nine slots), or three slots for smithing. */
	record Recipe(Component title, Kind kind, List<Slot> inputs, ItemStack output, int level, Optional<Component> note) {
	}

	/** A chapter; {@code sample} is the picture on its page and {@code icon} the small item under it. */
	record Chapter(String key, int level, ItemStack icon, ItemStack sample, List<Recipe> recipes) {
		Component title() {
			return Component.translatable("screen.trimsgalore.journal.chapter." + key);
		}

		Component text() {
			return Component.translatable("screen.trimsgalore.journal.chapter." + key + ".text");
		}
	}

	private static final String PREFIX = "screen.trimsgalore.journal.recipe.";

	private JournalChapters() {
	}

	static Identifier style(String path) {
		return TrimsGalore.id(path);
	}

	static List<Chapter> build(HolderLookup.Provider registries, KnowledgeLevels levels) {
		Maker m = new Maker(registries, levels);
		return m.chapters();
	}

	private record Maker(HolderLookup.Provider registries, KnowledgeLevels levels) {
		List<Chapter> chapters() {
			ItemStack goldDust = dust(TrimMaterials.GOLD, null, false);
			List<Chapter> out = new ArrayList<>();
			out.add(new Chapter("dust", 0, new ItemStack(TrimsGaloreItems.MORTAR_AND_PESTLE), goldDust,
				List.of(mortar(), blend(), journal(), dustTrim())));
			out.add(new Chapter("glow", levels.glowLevel(), new ItemStack(Items.GLOW_INK_SAC), dust(TrimMaterials.EMERALD, null, true),
				List.of(glow())));
			out.add(new Chapter("styles", levels.style(style("slime")), new ItemStack(Items.SLIME_BALL),
				dust(TrimMaterials.EMERALD, "slime", false), List.of(styled("slime", TrimMaterials.EMERALD))));
			out.add(new Chapter("nether", levels.style(style("pulsing")), new ItemStack(Items.BLAZE_POWDER),
				dust(TrimMaterials.GOLD, "pulsing", false), List.of(styled("pulsing", TrimMaterials.GOLD),
					styled("twinkling", TrimMaterials.LAPIS), styled("magmatic", TrimMaterials.REDSTONE))));
			out.add(new Chapter("station", levels.feature(TrimsGalore.id("trimming_station")), new ItemStack(Items.SMITHING_TABLE),
				new ItemStack(TrimsGaloreItems.WRITTEN_TRIM_TEMPLATE), List.of(station(), blank(), copy(), designTrim())));
			out.add(new Chapter("echoing", levels.style(style("echoing")), new ItemStack(Items.ECHO_SHARD),
				dust(TrimMaterials.AMETHYST, "echoing", false), List.of(styled("echoing", TrimMaterials.AMETHYST))));
			out.add(new Chapter("tuner", levels.feature(TrimsGalore.id("dust_tuner")), new ItemStack(Items.AMETHYST_SHARD),
				dust(TrimMaterials.GOLD, "pulsing", false), List.of()));
			out.add(new Chapter("portal", levels.style(style("gateway")), new ItemStack(Items.NETHER_STAR),
				dust(TrimMaterials.AMETHYST, "gateway", false), List.of(styled("gateway", TrimMaterials.AMETHYST),
					styled("voided", TrimMaterials.DIAMOND))));
			return out;
		}

		// ---- stacks ---------------------------------------------------------------------------------------

		ItemStack dust(ResourceKey<TrimMaterial> material, String style, boolean glow) {
			return dust(DustComposition.of(material), style, glow);
		}

		ItemStack dust(DustComposition composition, String style, boolean glow) {
			ItemStack stack = new ItemStack(TrimsGaloreItems.TRIMMING_DUST);
			stack.set(TrimsGaloreComponents.DUST, composition);
			Optional<Holder<TrimStyle>> holder = style == null ? Optional.empty() : styleHolder(registries, style(style));
			if (holder.isPresent() || glow) {
				stack.set(TrimsGaloreComponents.STYLE, new TrimStyleComponent(holder, glow));
			}
			return stack;
		}

		ItemStack armor(ItemStack dust) {
			ItemStack armor = new ItemStack(Items.IRON_CHESTPLATE);
			Optional<Holder.Reference<TrimPattern>> pattern = registries.lookupOrThrow(Registries.TRIM_PATTERN).get(TrimPatterns.COAST);
			DustComposition composition = dust.get(TrimsGaloreComponents.DUST);
			if (pattern.isPresent() && composition != null) {
				TrimStyleComponent style = dust.get(TrimsGaloreComponents.STYLE);
				armor.set(TrimsGaloreComponents.TRIM, new TrimsGaloreTrim(new PatternSource.Vanilla(pattern.get()), new PaletteSource.Blend(composition),
					style == null ? Optional.empty() : style.style(), style != null && style.glow()));
			}
			return armor;
		}

		Slot tag(String namespacePath, Item... fallback) {
			List<ItemStack> options = new ArrayList<>();
			Identifier id = Identifier.parse(namespacePath);
			BuiltInRegistries.ITEM.getTagOrEmpty(TagKey.create(Registries.ITEM, id)).forEach(h -> options.add(new ItemStack(h)));
			if (options.isEmpty()) {
				for (Item item : fallback) {
					options.add(new ItemStack(item));
				}
			}
			return new Slot(options);
		}

		Slot template() {
			Slot slot = tag(TrimsGalore.MOD_ID + ":trim_templates", Items.COAST_ARMOR_TRIM_SMITHING_TEMPLATE);
			return slot;
		}

		/** Any {@code #trimsgalore:any_trim_templates} template. */
		Slot anyTemplate() {
			return tag(TrimsGalore.MOD_ID + ":any_trim_templates", Items.COAST_ARMOR_TRIM_SMITHING_TEMPLATE);
		}

		Slot item(Item item) {
			return Slot.of(new ItemStack(item));
		}

		Slot item(ItemStack stack) {
			return Slot.of(stack);
		}

		Component title(String key) {
			return Component.translatable(PREFIX + key);
		}

		Optional<Component> note(String key) {
			return Optional.of(Component.translatable(PREFIX + key));
		}

		// ---- recipes --------------------------------------------------------------------------------------

		private List<Slot> grid(Slot... slots) {
			List<Slot> out = new ArrayList<>(List.of(slots));
			while (out.size() < 9) {
				out.add(Slot.EMPTY);
			}
			return out;
		}

		Recipe mortar() {
			Slot k = tag(TrimsGalore.MOD_ID + ":mortar_stone", Items.DEEPSLATE, Items.COBBLED_DEEPSLATE);
			return new Recipe(title("mortar"), Kind.CRAFT, grid(Slot.EMPTY, item(Items.FLINT), Slot.EMPTY, k, item(Items.BOWL), k, k, k, k),
				new ItemStack(TrimsGaloreItems.MORTAR_AND_PESTLE), 0, Optional.empty());
		}

		Recipe blend() {
			Map<ResourceKey<TrimMaterial>, Integer> weights = new LinkedHashMap<>();
			weights.put(TrimMaterials.GOLD, DustComposition.TOTAL / 3);
			weights.put(TrimMaterials.REDSTONE, DustComposition.TOTAL - DustComposition.TOTAL / 3);
			ItemStack out = dust(DustComposition.create(weights).getOrThrow(), null, false).copyWithCount(3);
			return new Recipe(title("dust"), Kind.CRAFT, grid(item(TrimsGaloreItems.MORTAR_AND_PESTLE), item(Items.GOLD_INGOT),
				item(Items.REDSTONE), item(Items.REDSTONE)), out, 0, note("dust.note"));
		}

		Recipe journal() {
			return new Recipe(title("journal"), Kind.CRAFT, grid(item(Items.BOOK), template()),
				new ItemStack(TrimsGaloreItems.TRIMMING_JOURNAL), levels.recipe(TrimsGalore.id("trimming_journal")), note("journal.note"));
		}

		Recipe dustTrim() {
			ItemStack dust = dust(TrimMaterials.GOLD, null, false);
			return new Recipe(title("dust_trim"), Kind.SMITH, List.of(template(), item(Items.IRON_CHESTPLATE), item(dust)), armor(dust), 0, Optional.empty());
		}

		Recipe glow() {
			return new Recipe(title("glow"), Kind.CRAFT, grid(item(dust(TrimMaterials.EMERALD, null, false)), item(Items.GLOW_INK_SAC)),
				dust(TrimMaterials.EMERALD, null, true), levels.glowLevel(), Optional.empty());
		}

		Recipe styled(String style, ResourceKey<TrimMaterial> material) {
			Slot additive = styleHolder(registries, style(style))
				.map(h -> new Slot(h.value().additive().items().map(ItemStack::new).toList())).orElse(Slot.EMPTY);
			Component name = styleHolder(registries, style(style)).map(h -> h.value().description()).orElse(Component.literal(style));
			return new Recipe(Component.translatable(PREFIX + "style", name), Kind.CRAFT,
				grid(item(TrimsGaloreItems.MORTAR_AND_PESTLE), item(dust(material, null, false)), additive),
				dust(material, style, false), levels.style(style(style)), Optional.empty());
		}

		Recipe station() {
			Slot s = item(TrimsGaloreItems.TRIM_SHARDS);
			Slot t = anyTemplate();
			return new Recipe(title("station"), Kind.CRAFT, grid(s, t, s, t, item(Items.SMITHING_TABLE), t, s, t, s),
				new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(TrimsGalore.id("trimming_station"))),
				levels.feature(TrimsGalore.id("trimming_station")), Optional.empty());
		}

		Recipe blank() {
			Slot c = item(Items.CRYING_OBSIDIAN);
			return new Recipe(title("blank"), Kind.CRAFT, grid(Slot.EMPTY, c, Slot.EMPTY, c, template(), c, Slot.EMPTY, c, Slot.EMPTY),
				new ItemStack(TrimsGaloreItems.BLANK_TRIM_TEMPLATE), levels.recipe(TrimsGalore.id("blank_trim_template")), Optional.empty());
		}

		Recipe copy() {
			Slot d = item(Items.DIAMOND);
			Slot t = new Slot(List.of(new ItemStack(TrimsGaloreItems.WRITTEN_TRIM_TEMPLATE), new ItemStack(TrimsGaloreItems.BLANK_TRIM_TEMPLATE)));
			return new Recipe(title("copy"), Kind.CRAFT, grid(d, t, d, d, item(Items.CRYING_OBSIDIAN),
				d, d, d, d), new ItemStack(TrimsGaloreItems.WRITTEN_TRIM_TEMPLATE, 2), levels.recipe(TrimsGalore.id("copy_trim_template")), Optional.empty());
		}

		Recipe designTrim() {
			ItemStack dust = dust(TrimMaterials.GOLD, null, false);
			return new Recipe(title("design_trim"), Kind.SMITH, List.of(item(TrimsGaloreItems.WRITTEN_TRIM_TEMPLATE), item(Items.IRON_CHESTPLATE), item(dust)),
				armor(dust), levels.recipe(TrimsGalore.id("design_trim")), note("design_trim.note"));
		}
	}

	/** The style with registry id {@code id} from the given registries (the client's, so packs' styles work too). */
	static Optional<Holder<TrimStyle>> styleHolder(HolderLookup.Provider registries, Identifier id) {
		return registries.lookupOrThrow(TrimStyle.KEY).get(ResourceKey.create(TrimStyle.KEY, id)).map(h -> (Holder<TrimStyle>) h);
	}
}
