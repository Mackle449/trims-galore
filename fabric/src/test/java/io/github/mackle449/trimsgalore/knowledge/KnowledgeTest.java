package io.github.mackle449.trimsgalore.knowledge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.recipe.DustTrimRecipe;
import java.util.List;
import java.util.Map;
import com.mojang.serialization.Lifecycle;
import net.minecraft.network.chat.Component;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.MappedRegistry;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.SmithingTrimRecipe;
import net.minecraft.world.item.armortrim.TrimPattern;
import net.minecraft.world.item.armortrim.TrimPatterns;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Knowledge data: the attachment codecs, the level table and the template -> pattern mapping. */
class KnowledgeTest {
	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void attachmentCodecRoundTrips() {
		ResourceLocation coast = new ResourceLocation("coast");
		KnowledgeData data = KnowledgeData.EMPTY.with(coast).with(TrimsGalore.id("custom")).with(coast);
		assertEquals(2, data.level());
		var json = KnowledgeData.CODEC.encodeStart(JsonOps.INSTANCE, data).getOrThrow(false, error -> {
		});
		assertEquals(data, KnowledgeData.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow(false, error -> {
		}));
		assertEquals(0, KnowledgeData.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("[]")).getOrThrow(false, error -> {
		}).level());
	}

	@Test
	void missingLevelEntriesAreZeroAndPacksOverlay() {
		KnowledgeLevels base = KnowledgeLevels.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(
			"{\"styles\":6,\"glow\":2,\"features\":{\"trimsgalore:trimming_station\":11}}")).getOrThrow(false, error -> {
		});
		assertEquals(6, base.styleLevel());
		assertEquals(0, KnowledgeLevels.EMPTY.styleLevel());
		assertEquals(2, base.glowLevel());
		assertEquals(11, base.feature(TrimsGalore.id("trimming_station")));
		assertEquals(0, KnowledgeLevels.EMPTY.feature(TrimsGalore.id("trimming_station")));
		KnowledgeLevels pack = KnowledgeLevels.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"styles\":1}")).getOrThrow(false, error -> {
		});
		KnowledgeLevels merged = base.overlay(pack);
		assertEquals(1, merged.styleLevel());
		assertEquals(2, merged.glowLevel());
		assertEquals(11, merged.feature(TrimsGalore.id("trimming_station")));
	}

	@Test
	void anOldFileWithRecipeLevelsStillLoads() {
		KnowledgeLevels old = KnowledgeLevels.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(
			"{\"recipes\":{\"trimsgalore:blank_trim_template\":9},\"styles\":6}")).getOrThrow(false, error -> {
		});
		assertEquals(6, old.styleLevel());
		assertFalse(KnowledgeLevels.CODEC.encodeStart(JsonOps.INSTANCE, old).getOrThrow(false, error -> {
		}).getAsJsonObject().has("recipes"));
	}

	/** Patterns name their template item, so the scan reads them from a registry. */
	private static Holder<TrimPattern> pattern(MappedRegistry<TrimPattern> registry, ResourceKey<TrimPattern> key, Item template) {
		return registry.register(key, new TrimPattern(key.location(), BuiltInRegistries.ITEM.wrapAsHolder(template), Component.empty()),
			Lifecycle.stable());
	}

	@Test
	void templateMapsToItsPatternFromVanillaAndDustRecipes() {
		MappedRegistry<TrimPattern> patterns = new MappedRegistry<>(Registries.TRIM_PATTERN, Lifecycle.stable());
		pattern(patterns, TrimPatterns.COAST, Items.COAST_ARMOR_TRIM_SMITHING_TEMPLATE);
		pattern(patterns, TrimPatterns.DUNE, Items.DUNE_ARMOR_TRIM_SMITHING_TEMPLATE);
		patterns.freeze();
		Ingredient base = Ingredient.of(Items.IRON_CHESTPLATE);
		Ingredient addition = Ingredient.of(Items.GOLD_INGOT);
		List<Recipe<?>> recipes = List.of(
			new SmithingTrimRecipe(TrimsGalore.id("vanilla_coast"), Ingredient.of(Items.COAST_ARMOR_TRIM_SMITHING_TEMPLATE), base, addition),
			new DustTrimRecipe(TrimsGalore.id("dust_dune"), Ingredient.of(Items.DUNE_ARMOR_TRIM_SMITHING_TEMPLATE), base, addition, TrimPatterns.DUNE),
			new DustTrimRecipe(TrimsGalore.id("dust_coast"), Ingredient.of(Items.COAST_ARMOR_TRIM_SMITHING_TEMPLATE), base, addition, TrimPatterns.COAST));
		Map<Item, ResourceLocation> map = TemplatePatterns.build(recipes, new RegistryAccess.ImmutableRegistryAccess(List.of(patterns)));
		assertEquals(new ResourceLocation("coast"), map.get(Items.COAST_ARMOR_TRIM_SMITHING_TEMPLATE));
		assertEquals(new ResourceLocation("dune"), map.get(Items.DUNE_ARMOR_TRIM_SMITHING_TEMPLATE));
		assertEquals(2, map.size());
		assertEquals(2, TemplatePatterns.total(map));
		assertFalse(map.containsKey(Items.IRON_CHESTPLATE));
	}
}
