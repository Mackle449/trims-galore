package io.github.mackle449.trimsgalore.client.compat.viewer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import com.mojang.serialization.Lifecycle;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.grindstone.ShardRules;
import io.github.mackle449.trimsgalore.mortar.MortarRules;
import io.github.mackle449.trimsgalore.mortar.MortarRules.Part;
import io.github.mackle449.trimsgalore.pricing.Pigment;
import io.github.mackle449.trimsgalore.pricing.PigmentTable;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.StyleEffect;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import io.github.mackle449.trimsgalore.trim.TrimStyleComponent;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.armortrim.TrimMaterial;
import net.minecraft.world.item.armortrim.TrimMaterials;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;


class ViewerRecipesTest {
	private static final TrimPalette GEM_LOOK = TrimPalette.of(1, 2, 3, 4, 5, 6, 7, 8);
	private static List<Holder<TrimStyle>> styles;

	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		MappedRegistry<TrimStyle> registry = new MappedRegistry<>(TrimStyle.KEY, Lifecycle.stable());
		styles = List.of(
			Registry.registerForHolder(registry, TrimsGalore.id("magmatic"),
				new TrimStyle(Ingredient.of(Items.MAGMA_CREAM), new StyleEffect.Magmatic(), Component.literal("Magmatic"),
					Optional.of(new TrimStyle.GemDust(GEM_LOOK, Optional.empty())), Map.of())),
			Registry.registerForHolder(registry, TrimsGalore.id("twinkling"),
				new TrimStyle(Ingredient.of(Items.AMETHYST_SHARD), new StyleEffect.Twinkling(), Component.literal("Twinkling"))),
			Registry.registerForHolder(registry, TrimsGalore.id("gateway"),
				new TrimStyle(Ingredient.of(Items.NETHER_STAR), new StyleEffect.Magmatic(), Component.literal("Gateway"))));
		registry.freeze();
	}

	private static PigmentTable pigments() {
		return PigmentTable.of(Stream.of("gold", "iron").map(id -> new Pigment(new ResourceLocation(id),
			Collections.nCopies(8, new Pigment.Lab(0.5f, 0, 0)))).toList());
	}

	private static List<ViewerRecipes.Mortar> mortar(int perBowl) {
		return ViewerRecipes.mortar(pigments(), styles, perBowl, true, RandomSource.create(1));
	}

	@Test
	void everyAlternatingIndexIsARealRecipe() {
		for (int perBowl : new int[] {1, MortarRules.CAPACITY}) {
			for (ViewerRecipes.Mortar recipe : mortar(perBowl)) {
				for (int i = 0; i < recipe.outputs().size(); i++) {
					int index = i;
					assertTrue(recipe.inputs().stream().allMatch(slot -> slot.size() == recipe.outputs().size()));
					var result = (MortarRules.Result.Ok) MortarRules.grind(recipe.inputs().stream().map(slot -> slot.get(index)).toList(), perBowl);
					assertEquals(List.of(recipe.outputs().get(i)), result.products());
					assertEquals(List.of(), result.leftovers());
				}
			}
		}
		assertTrue(mortar(MortarRules.CAPACITY).stream().anyMatch(recipe -> recipe.outputs().get(0).count() == MortarRules.CAPACITY));
	}

	/** {@code styles.get(0)}'s additive is magma cream. */
	@Test
	void anAdditiveIsOnlyInItsOwnStylesRecipes() {
		ItemLike additive = Items.MAGMA_CREAM;
		Holder<TrimStyle> own = styles.get(0);
		int uses = 0;
		for (ViewerRecipes.Mortar recipe : mortar(1)) {
			var additives = recipe.inputs().stream().flatMap(List::stream)
				.<Holder<TrimStyle>>mapMulti((part, sink) -> {
					if (part instanceof Part.Additive found) {
						sink.accept(found.style());
					}
				}).collect(Collectors.toSet());
			assertTrue(!additives.contains(own) || additives.size() == 1);
			for (List<Part> slot : recipe.inputs()) {
				for (int i = 0; i < slot.size(); i++) {
					if (slot.get(i) instanceof Part.Additive part && part.style().value().additive().test(new ItemStack(additive))) {
						assertEquals(Optional.of(own), recipe.outputs().get(i).style());
						uses++;
					}
				}
			}
		}
		assertTrue(uses > 0);
	}

	/** Special dusts and the stylish gem are for the player to find. */
	@Test
	void specialDustsAndTheGemAreNeverShown() {
		for (int perBowl : new int[] {1, MortarRules.CAPACITY}) {
			for (ViewerRecipes.Mortar recipe : mortar(perBowl)) {
				assertTrue(recipe.inputs().stream().flatMap(List::stream).noneMatch(part -> part instanceof Part.Gem
					|| part instanceof Part.Dust dust && dust.composition() == null));
				assertTrue(recipe.outputs().stream().allMatch(product -> product.composition() != null));
			}
		}
		assertTrue(ViewerRecipes.examples(ViewerRecipes.materials(pigments()), styles, true, RandomSource.create(1)).stream()
			.noneMatch(example -> example.style().isPresent() && example.composition() == null || GEM_LOOK.equals(example.tuned())));
	}

	@Test
	void dustKinds() {
		DustComposition gold = DustComposition.of(ViewerRecipes.materials(pigments()).get(0));
		DustComposition mix = DustComposition.blend(ViewerRecipes.materials(pigments()).stream().map(DustComposition::of).toList());
		Optional<Holder<TrimStyle>> style = Optional.of(styles.get(0));
		assertEquals("tuned", DustKind.of(gold, new TrimStyleComponent(style, true), true));
		assertEquals("style:trimsgalore:magmatic", DustKind.of(null, new TrimStyleComponent(style, false), false));
		assertEquals("style:trimsgalore:magmatic", DustKind.of(mix, new TrimStyleComponent(style, true), false));
		assertEquals("glow", DustKind.of(gold, new TrimStyleComponent(Optional.empty(), true), false));
		assertEquals("material:minecraft:gold", DustKind.of(gold, null, false));
		assertEquals("mix", DustKind.of(mix, null, false));
		assertEquals("none", DustKind.of(null, null, false));
	}

	/** Dust Trimming alternates through these examples, lined up with the armor. */
	@Test
	void everyExampleKindSurvivesLiningUp() {
		var examples = ViewerRecipes.examples(ViewerRecipes.materials(pigments()), styles, true, RandomSource.create(1));
		var kinds = examples.stream().map(ViewerRecipes.Example::kind).collect(Collectors.toSet());
		assertEquals(examples.size(), kinds.size());
		assertEquals(2 + 3 + 3, kinds.size()); // materials, styles, glow + mix + tuned
		assertEquals(kinds, ViewerRecipes.cycle(examples, 29).stream().map(ViewerRecipes.Example::kind).collect(Collectors.toSet()));
	}

	@Test
	void designAddsAShard() {
		assertEquals(List.of(1, 2, 1), ViewerRecipes.shards(new ShardRules(1, 1, 1)).stream().map(ViewerRecipes.Shards::count).toList());
	}

	/** The pages' item lists, read from one registry scan, are what a scan per slot gave. */
	@Test
	void oneItemScanGivesTheSameStacks() {
		MappedRegistry<TrimMaterial> materials = new MappedRegistry<>(Registries.TRIM_MATERIAL, Lifecycle.stable());
		VanillaRegistries.createLookup().lookupOrThrow(Registries.TRIM_MATERIAL).listElements()
			.forEach(material -> Registry.register(materials, material.key(), material.value()));
		RegistryAccess registries = new RegistryAccess.ImmutableRegistryAccess(List.of(materials.freeze()));
		AtomicInteger read = new AtomicInteger();
		var scan = new ViewerRecipes.ItemScan(BuiltInRegistries.ITEM.stream().peek(item -> read.incrementAndGet()), registries);
		int compared = 0;
		for (ViewerRecipes.Mortar recipe : mortar(1)) {
			for (Part part : recipe.inputs().stream().flatMap(List::stream).toList()) {
				Predicate<ItemStack> old = null;
				if (part instanceof Part.Material material) {
					old = stack -> TrimMaterials.getFromIngredient(registries, stack).filter(found -> found.is(material.material())).isPresent();
				} else if (part instanceof Part.Additive additive) {
					old = additive.style().value().additive()::test;
				}
				if (old != null) {
					Predicate<ItemStack> scanned = old;
					List<Item> expected = BuiltInRegistries.ITEM.stream().filter(item -> scanned.test(new ItemStack(item))).toList();
					assertTrue(!expected.isEmpty());
					assertEquals(expected, scan.stacks(part).stream().map(ItemStack::getItem).toList());
					compared++;
				}
			}
		}
		assertTrue(compared > 0);
		assertEquals(BuiltInRegistries.ITEM.size(), read.get());
	}

	@Test
	void emptyWithEmptyTables() {
		assertTrue(ViewerRecipes.mortar(PigmentTable.EMPTY, styles, 1, true, RandomSource.create(1)).isEmpty());
		assertTrue(ViewerRecipes.shards(new ShardRules(0, 0, 0)).isEmpty());
	}
}
