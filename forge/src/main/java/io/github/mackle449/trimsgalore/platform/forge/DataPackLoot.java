package io.github.mackle449.trimsgalore.platform.forge;

import com.google.common.collect.MapMaker;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.platform.LootModifier;
import io.github.mackle449.trimsgalore.platform.Services;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Why: Forge posts {@code LootTableLoadEvent} for built-in packs' tables only, and its tables are frozen after it, so a
 * data pack's copy of one gets our pools here, as it is rolled (a global loot modifier: Forge's API, no mixin). Unlike
 * a pool in the table, this does not reach a table that only references it.
 */
final class DataPackLoot extends net.minecraftforge.common.loot.LootModifier {
	private static final Codec<DataPackLoot> CODEC = RecordCodecBuilder.create(i -> codecStart(i).apply(i, DataPackLoot::new));
	/** Tables that went through the load event, and so hold their pools; by identity, dropped with a reload. */
	private static final Set<LootTable> POOLED = Collections.newSetFromMap(new MapMaker().weakKeys().makeMap());
	private static final List<LootModifier> MODIFIERS = new ArrayList<>();

	private DataPackLoot(LootItemCondition[] conditions) {
		super(conditions);
	}

	/** Call in the {@code @Mod} constructor; {@code data/forge/loot_modifiers} switches the codec's instance on. */
	static void add(LootModifier modifier) {
		if (MODIFIERS.isEmpty()) {
			Services.REGISTRATION.register(ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, TrimsGalore.id("datapack_tables"),
				() -> CODEC);
		}
		MODIFIERS.add(modifier);
	}

	static void hasPools(LootTable table) {
		POOLED.add(table);
	}

	@Override
	protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
		ResourceLocation id = context.getQueriedLootTableId();
		if (!POOLED.contains(context.getResolver().getLootTable(id))) {
			MODIFIERS.forEach(modifier -> modifier.modify(id, pool -> pool.addRandomItems(loot::add, context)));
		}
		return loot;
	}

	@Override
	public Codec<? extends IGlobalLootModifier> codec() {
		return CODEC;
	}
}
