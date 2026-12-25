package io.github.mackle449.trimsgalore.loot;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.platform.Services;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.EmptyLootItem;
import net.minecraft.world.level.storage.loot.entries.LootTableReference;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;

/**
 * Trimmed gear in vanilla chests (no mixin; the loader's loot-table event,
 * via {@code DataHooks.modifyLootTables}, adds pools that nest our own tables, so packs edit or empty those):
 * <ul>
 * <li>user, 2026-11-22: ~20% trimmed low-tier armor ({@code trimsgalore:chests/trimmed_armor}; {@code trimsgalore:random_trim} rolls the trim) in {@link #CHESTS};</li>
 * <li>user, 2026-11-23: ~15% 1-3 trim shards ({@code trimsgalore:chests/trim_shards}) in the same chests;</li>
 * <li>user, 2026-11-23: ~3% one stylish gem ({@code trimsgalore:chests/stylish_gem}) in the rare chests {@link #RARE_CHESTS}.</li>
 * </ul>
 * Each pool names its nested table, so the reference stays a lazy table key. Tables another mod replaced
 * are skipped by the loader hook; vanilla's feature packs are kept (see {@code FabricDataHooks}).
 */
public final class TrimmedLoot {
	/**
	 * One roll of {@code table} against nothing: {@code weight} of {@code weight + empty}. Built, not decoded from
	 * JSON: Forge refuses to read a pool outside a loot table load.
	 */
	private static LootPool pool(String table, int weight, int empty) {
		return LootPool.lootPool().setRolls(ConstantValue.exactly(1))
			.add(LootTableReference.lootTableReference(TrimsGalore.id(table)).setWeight(weight))
			.add(EmptyLootItem.emptyItem().setWeight(empty))
			.build();
	}

	public static final Set<ResourceLocation> CHESTS = Set.of(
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
	public static final Set<ResourceLocation> RARE_CHESTS = Set.of(
		vanilla("chests/ancient_city"), vanilla("chests/end_city_treasure"), vanilla("chests/bastion_treasure"),
		vanilla("chests/trial_chambers/reward_rare"), vanilla("chests/trial_chambers/reward_ominous_rare"));

	private TrimmedLoot() {
	}

	private static ResourceLocation vanilla(String path) {
		return new ResourceLocation(path);
	}

	public static void register() {
		RandomTrimFunction.register();
		Services.DATA.modifyLootTables((table, addPool) -> {
			if (CHESTS.contains(table)) {
				addPool.accept(pool("chests/trimmed_armor", 1, 4)); // 20%
				addPool.accept(pool("chests/trim_shards", 3, 17)); // 15%
			}
			if (RARE_CHESTS.contains(table)) {
				addPool.accept(pool("chests/stylish_gem", 3, 97)); // 3%
			}
		});
	}
}
