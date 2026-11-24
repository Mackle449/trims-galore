package io.github.mackle449.trimsgalore.loot;

import com.mojang.serialization.JsonOps;
import io.github.mackle449.trimsgalore.TrimsGalore;
import java.util.Set;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableSource;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Trimmed gear in vanilla chests (no mixin; Fabric {@code LootTableEvents.MODIFY} adds pools that nest our own tables,
 * so packs edit or empty those):
 * <ul>
 * <li>user, 2026-11-22: ~20% trimmed low-tier armor ({@code trimsgalore:chests/trimmed_armor}; {@code trimsgalore:random_trim} rolls the trim) in {@link #CHESTS};</li>
 * <li>user, 2026-11-23: ~15% 1-3 trim shards ({@code trimsgalore:chests/trim_shards}) in the same chests;</li>
 * <li>user, 2026-11-23: ~3% one stylish gem ({@code trimsgalore:chests/stylish_gem}) in the rare chests {@link #RARE_CHESTS}.</li>
 * </ul>
 * Each pool is decoded from JSON so the nested reference stays a lazy table key. A table is skipped only when another
 * mod replaced it ({@code REPLACED}); vanilla's own feature packs count (the experimental {@code trade_rebalance} pack
 * ships its own {@code pillager_outpost} and {@code ancient_city}, which Fabric reports as {@code DATA_PACK}, so
 * a builtin-only check silently skipped them).
 */
public final class TrimmedLoot {
	/** One roll of {@code table} against nothing: {@code weight} of {@code weight + empty}. */
	private static String pool(String table, int weight, int empty) {
		return "{\"rolls\": 1, \"entries\": ["
			+ "{\"type\": \"minecraft:loot_table\", \"value\": \"" + table + "\", \"weight\": " + weight + "},"
			+ "{\"type\": \"minecraft:empty\", \"weight\": " + empty + "}]}";
	}

	/** 20%: weight 1 against 4. */
	private static final String ARMOR_POOL = pool("trimsgalore:chests/trimmed_armor", 1, 4);
	/** 15%: weight 3 against 17. */
	private static final String SHARDS_POOL = pool("trimsgalore:chests/trim_shards", 3, 17);
	/** 3%: weight 3 against 97. */
	private static final String GEM_POOL = pool("trimsgalore:chests/stylish_gem", 3, 97);

	public static final Set<Identifier> CHESTS = Set.of(
		vanilla("chests/village/village_armorer"), vanilla("chests/village/village_butcher"),
		vanilla("chests/village/village_cartographer"), vanilla("chests/village/village_desert_house"),
		vanilla("chests/village/village_fisher"), vanilla("chests/village/village_fletcher"),
		vanilla("chests/village/village_mason"), vanilla("chests/village/village_plains_house"),
		vanilla("chests/village/village_savanna_house"), vanilla("chests/village/village_shepherd"),
		vanilla("chests/village/village_snowy_house"), vanilla("chests/village/village_taiga_house"),
		vanilla("chests/village/village_tannery"), vanilla("chests/village/village_temple"),
		vanilla("chests/village/village_toolsmith"), vanilla("chests/village/village_weaponsmith"),
		vanilla("chests/simple_dungeon"), vanilla("chests/abandoned_mineshaft"), vanilla("chests/ruined_portal"),
		vanilla("chests/shipwreck_supply"), vanilla("chests/shipwreck_treasure"), vanilla("chests/desert_pyramid"),
		vanilla("chests/jungle_temple"), vanilla("chests/pillager_outpost"));

	/** Rare chests (and trial vaults' rare reward tables) that may hold a stylish gem. */
	public static final Set<Identifier> RARE_CHESTS = Set.of(
		vanilla("chests/ancient_city"), vanilla("chests/end_city_treasure"), vanilla("chests/bastion_treasure"),
		vanilla("chests/trial_chambers/reward_rare"), vanilla("chests/trial_chambers/reward_ominous_rare"));

	private TrimmedLoot() {
	}

	private static Identifier vanilla(String path) {
		return Identifier.withDefaultNamespace(path);
	}

	public static void register() {
		RandomTrimFunction.register();
		LootTableEvents.MODIFY.register((key, builder, source, registries) -> {
			if (source == LootTableSource.REPLACED) {
				return;
			}
			var ops = RegistryOps.create(JsonOps.INSTANCE, registries);
			if (CHESTS.contains(key.identifier())) {
				add(builder, ops, ARMOR_POOL);
				add(builder, ops, SHARDS_POOL);
			}
			if (RARE_CHESTS.contains(key.identifier())) {
				add(builder, ops, GEM_POOL);
			}
		});
	}

	private static void add(LootTable.Builder builder, RegistryOps<com.google.gson.JsonElement> ops, String pool) {
		LootPool.CODEC.parse(ops, GsonHelper.parse(pool))
			.resultOrPartial(error -> TrimsGalore.LOGGER.error("Trimmed loot pool: {}", error))
			.ifPresent(builder::pool);
	}
}
