package io.github.mackle449.trimsgalore.gametest;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.core.BlockPos;

/** The trimmed low-tier armor chest pool and the {@code trimsgalore:random_trim} loot function. */
public class TrimmedLootGameTests {
	private static final Set<String> TIERS = Set.of("leather", "chainmail", "copper", "golden", "iron");
	private static final Set<String> SLOTS = Set.of("helmet", "chestplate", "leggings", "boots");

	private static List<ItemStack> roll(GameTestHelper helper, ResourceKey<LootTable> key, int times) {
		var level = helper.getLevel();
		LootTable table = level.getServer().reloadableRegistries().getLootTable(key);
		LootParams params = new LootParams.Builder(level).create(LootContextParamSets.EMPTY);
		java.util.ArrayList<ItemStack> all = new java.util.ArrayList<>();
		for (int i = 0; i < times; i++) {
			all.addAll(table.getRandomItems(params, 1000L + i));
		}
		return all;
	}

	private static boolean isLowTierArmor(ItemStack stack) {
		String path = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
		int split = path.indexOf('_');
		return split > 0 && TIERS.contains(path.substring(0, split)) && SLOTS.contains(path.substring(split + 1));
	}

	@GameTest
	public void trimmedArmorTableRollsPlainVanillaTrimmedLowTierArmor(GameTestHelper helper) {
		ResourceKey<LootTable> key = ResourceKey.create(Registries.LOOT_TABLE, TrimsGalore.id("chests/trimmed_armor"));
		List<ItemStack> rolled = roll(helper, key, 400);
		helper.assertTrue(rolled.size() == 400, "one piece per roll, got " + rolled.size());
		Set<String> tiers = new java.util.HashSet<>();
		Set<Identifier> patterns = new java.util.HashSet<>();
		Set<Identifier> materials = new java.util.HashSet<>();
		for (ItemStack stack : rolled) {
			helper.assertTrue(isLowTierArmor(stack), "not low-tier armor: " + stack);
			var trim = stack.get(DataComponents.TRIM);
			helper.assertTrue(trim != null, "no vanilla trim: " + stack);
			helper.assertTrue(!stack.has(TrimsGaloreComponents.TRIM), "has our trim component: " + stack);
			Identifier pattern = trim.pattern().unwrapKey().orElseThrow().identifier();
			Identifier material = trim.material().unwrapKey().orElseThrow().identifier();
			helper.assertTrue(pattern.getNamespace().equals("minecraft") && material.getNamespace().equals("minecraft"), "non-vanilla trim " + pattern + " " + material);
			patterns.add(pattern);
			materials.add(material);
			double left = 1.0 - (double) stack.getDamageValue() / stack.getMaxDamage();
			helper.assertTrue(left >= 0.05 && left <= 0.76, "durability left " + left + " on " + stack);
			String path = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
			tiers.add(path.substring(0, path.indexOf('_')));
		}
		helper.assertTrue(tiers.equals(TIERS), "tiers seen " + tiers);
		helper.assertTrue(patterns.size() > 10 && materials.size() > 5, "variety " + patterns.size() + " patterns, " + materials.size() + " materials");
		helper.succeed();
	}

	@GameTest
	public void modifiedChestTablesGainTheTrimmedPool(GameTestHelper helper) {
		for (String chest : new String[] {"chests/simple_dungeon", "chests/village/village_weaponsmith", "chests/pillager_outpost"}) {
			ResourceKey<LootTable> key = ResourceKey.create(Registries.LOOT_TABLE, Identifier.withDefaultNamespace(chest));
			long trimmed = roll(helper, key, 600).stream().filter(s -> s.has(DataComponents.TRIM)).count();
			// 20% per roll of 600 -> about 120
			helper.assertTrue(trimmed > 60 && trimmed < 200, chest + " gave " + trimmed + " trimmed pieces in 600 rolls");
		}
		helper.succeed();
	}

	@GameTest
	public void grindingARolledPieceGivesOneShard(GameTestHelper helper) {
		ResourceKey<LootTable> key = ResourceKey.create(Registries.LOOT_TABLE, TrimsGalore.id("chests/trimmed_armor"));
		ServerPlayer player = Knows.player(helper, 0);
		ItemStack piece = roll(helper, key, 1).getFirst();
		GrindstoneMenu menu = new GrindstoneMenu(1, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), BlockPos.ZERO));
		menu.getSlot(GrindstoneMenu.INPUT_SLOT).set(piece);
		menu.clicked(GrindstoneMenu.RESULT_SLOT, 0, ContainerInput.PICKUP, player);
		helper.assertTrue(player.getInventory().countItem(TrimsGaloreItems.TRIM_SHARDS) == 1, "shards " + player.getInventory().countItem(TrimsGaloreItems.TRIM_SHARDS));
		helper.succeed();
	}
}
