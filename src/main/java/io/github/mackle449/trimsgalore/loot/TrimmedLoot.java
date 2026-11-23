package io.github.mackle449.trimsgalore.loot;

import com.mojang.serialization.JsonOps;
import io.github.mackle449.trimsgalore.TrimsGalore;
import java.util.Set;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.level.storage.loot.LootPool;

/**
 * Trimmed low-tier armor in common chests (user, 2026-11-22): a ~20% pool added to the vanilla chest tables in
 * {@link #CHESTS}, referencing our own table {@code trimsgalore:chests/trimmed_armor} (data, so packs edit it;
 * {@code trimsgalore:random_trim} rolls the trim). The pool is decoded from JSON so the nested reference stays a
 * lazy table key; no mixin. Only built-in tables are touched, so a datapack replacing one keeps its own.
 */
public final class TrimmedLoot {
	/** One roll: the table entry (weight 1) against the empty entry (weight 4) = 20%. */
	private static final String POOL = "{\"rolls\": 1, \"entries\": ["
		+ "{\"type\": \"minecraft:loot_table\", \"value\": \"trimsgalore:chests/trimmed_armor\", \"weight\": 1},"
		+ "{\"type\": \"minecraft:empty\", \"weight\": 4}]}";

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

	private TrimmedLoot() {
	}

	private static Identifier vanilla(String path) {
		return Identifier.withDefaultNamespace(path);
	}

	public static void register() {
		RandomTrimFunction.register();
		LootTableEvents.MODIFY.register((key, builder, source, registries) -> {
			if (!source.isBuiltin() || !CHESTS.contains(key.identifier())) {
				return;
			}
			var ops = RegistryOps.create(JsonOps.INSTANCE, registries);
			LootPool.CODEC.parse(ops, GsonHelper.parse(POOL))
				.resultOrPartial(error -> TrimsGalore.LOGGER.error("Trimmed loot pool: {}", error))
				.ifPresent(builder::pool);
		});
	}
}
