package io.github.mackle449.trimsgalore.gametest;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.knowledge.Knowledge;
import io.github.mackle449.trimsgalore.station.TrimmingStationMenu;
import io.github.mackle449.trimsgalore.station.TrimmingStations;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import io.github.mackle449.trimsgalore.trim.TrimStyleComponent;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreTrim;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.trim.TrimMaterials;

/** The knowledge slice: recording templates, the crafting/smithing/block gates and the new recipes. */
public class KnowledgeGameTests {
	private static final List<Item> TEMPLATES = List.of(
		Items.SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE, Items.DUNE_ARMOR_TRIM_SMITHING_TEMPLATE, Items.COAST_ARMOR_TRIM_SMITHING_TEMPLATE,
		Items.WILD_ARMOR_TRIM_SMITHING_TEMPLATE, Items.WARD_ARMOR_TRIM_SMITHING_TEMPLATE, Items.EYE_ARMOR_TRIM_SMITHING_TEMPLATE,
		Items.VEX_ARMOR_TRIM_SMITHING_TEMPLATE, Items.TIDE_ARMOR_TRIM_SMITHING_TEMPLATE, Items.SNOUT_ARMOR_TRIM_SMITHING_TEMPLATE,
		Items.RIB_ARMOR_TRIM_SMITHING_TEMPLATE, Items.SPIRE_ARMOR_TRIM_SMITHING_TEMPLATE, Items.SILENCE_ARMOR_TRIM_SMITHING_TEMPLATE,
		Items.RAISER_ARMOR_TRIM_SMITHING_TEMPLATE, Items.HOST_ARMOR_TRIM_SMITHING_TEMPLATE, Items.SHAPER_ARMOR_TRIM_SMITHING_TEMPLATE,
		Items.WAYFINDER_ARMOR_TRIM_SMITHING_TEMPLATE, Items.FLOW_ARMOR_TRIM_SMITHING_TEMPLATE, Items.BOLT_ARMOR_TRIM_SMITHING_TEMPLATE);

	private static CraftingMenu menu(GameTestHelper helper, ServerPlayer player) {
		return new CraftingMenu(1, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), BlockPos.ZERO));
	}

	private static ItemStack resultOf(CraftingMenu menu, ItemStack... grid) {
		for (int i = 0; i < grid.length; i++) {
			var slot = menu.getInputGridSlots().get(i);
			slot.container.setItem(slot.getContainerSlot(), grid[i]);
		}
		menu.slotsChanged(menu.getInputGridSlots().get(0).container);
		return menu.getSlot(CraftingMenu.RESULT_SLOT).getItem();
	}

	/** Crafts from a 3x3 grid of items (row-major; null = empty) and returns the result slot's item. */
	private static ItemStack craft(GameTestHelper helper, ServerPlayer player, Item... grid) {
		ItemStack[] stacks = new ItemStack[grid.length];
		for (int i = 0; i < grid.length; i++) {
			stacks[i] = grid[i] == null ? ItemStack.EMPTY : new ItemStack(grid[i]);
		}
		return resultOf(menu(helper, player), stacks);
	}

	private static ItemStack goldDust() {
		ItemStack dust = new ItemStack(TrimsGaloreItems.TRIMMING_DUST);
		dust.set(TrimsGaloreComponents.DUST, DustComposition.of(TrimMaterials.GOLD));
		return dust;
	}

	private static Holder<TrimStyle> slime(GameTestHelper helper) {
		return helper.getLevel().registryAccess().lookupOrThrow(TrimStyle.KEY).getOrThrow(ResourceKey.create(TrimStyle.KEY, TrimsGalore.id("slime")));
	}

	@GameTest
	public void pickingUpATemplateRecordsItOnce(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		helper.assertTrue(Knowledge.level(player) == 0, "starts at 0");
		player.getInventory().add(new ItemStack(Items.COAST_ARMOR_TRIM_SMITHING_TEMPLATE));
		helper.assertTrue(Knowledge.scan(player) == 1 && Knowledge.level(player) == 1, "first scan: " + Knowledge.level(player));
		helper.assertTrue(Knowledge.scan(player) == 0 && Knowledge.level(player) == 1, "second scan double counted");
		player.getInventory().add(new ItemStack(Items.COAST_ARMOR_TRIM_SMITHING_TEMPLATE));
		player.getInventory().add(new ItemStack(Items.DUNE_ARMOR_TRIM_SMITHING_TEMPLATE));
		Knowledge.scan(player);
		helper.assertTrue(Knowledge.level(player) == 2, "second pattern: " + Knowledge.level(player));
		helper.assertTrue(player.getInventory().countItem(Items.COAST_ARMOR_TRIM_SMITHING_TEMPLATE) == 2, "template was consumed");
		helper.succeed();
	}

	@GameTest
	public void creativePlayersHaveFullKnowledge(GameTestHelper helper) {
		ServerPlayer player = Knows.player(helper, 0);
		helper.assertTrue(!Knowledge.has(player, 1), "survival at 0 is gated");
		player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
		helper.assertTrue(Knowledge.level(player) == 0 && Knowledge.has(player, 18), "creative passes every gate, stored level unchanged");
		BlockPos pos = new BlockPos(1, 2, 1);
		helper.setBlock(pos, TrimmingStations.BLOCK);
		helper.useBlock(pos, player);
		helper.assertTrue(player.containerMenu instanceof TrimmingStationMenu, "creative opens the station at knowledge 0");
		helper.succeed();
	}

	@GameTest
	public void stationRefusesBelowLevelNine(GameTestHelper helper) {
		BlockPos pos = new BlockPos(1, 2, 1);
		helper.setBlock(pos, TrimmingStations.BLOCK);
		ServerPlayer low = Knows.player(helper, 8);
		helper.useBlock(pos, low);
		helper.assertTrue(!(low.containerMenu instanceof TrimmingStationMenu), "opened at 8");
		ServerPlayer enough = Knows.player(helper, 9);
		helper.useBlock(pos, enough);
		helper.assertTrue(enough.containerMenu instanceof TrimmingStationMenu, "did not open at 9");
		helper.succeed();
	}

	@GameTest
	public void blankTemplateCraftsFromAnyTemplateAtLevelNine(GameTestHelper helper) {
		Item o = Items.CRYING_OBSIDIAN;
		for (Item template : TEMPLATES) {
			ItemStack out = craft(helper, Knows.player(helper, 9), null, o, null, o, template, o, null, o, null);
			helper.assertTrue(out.is(TrimsGaloreItems.BLANK_TRIM_TEMPLATE) && out.getCount() == 1, template + " gave " + out);
		}
		helper.assertTrue(craft(helper, Knows.player(helper, 8), null, o, null, o, TEMPLATES.getFirst(), o, null, o, null).isEmpty(), "crafted at 8");
		helper.assertTrue(craft(helper, Knows.player(helper, 100), o, o, o, o, TEMPLATES.getFirst(), o, o, o, o).isEmpty(), "filled corners still matched");
		helper.succeed();
	}

	@GameTest
	public void mortarCraftsFromDeepslateCobblestoneAndBlackstone(GameTestHelper helper) {
		for (Item stone : List.of(Items.DEEPSLATE, Items.COBBLED_DEEPSLATE, Items.COBBLESTONE, Items.BLACKSTONE)) {
			ItemStack out = craft(helper, Knows.player(helper, 0), null, Items.FLINT, null, stone, Items.BOWL, stone, stone, stone, stone);
			helper.assertTrue(out.is(TrimsGaloreItems.MORTAR_AND_PESTLE), stone + " gave " + out);
		}
		ItemStack mixed = craft(helper, Knows.player(helper, 0), null, Items.FLINT, null, Items.STONE, Items.BOWL, Items.STONE,
			Items.STONE, Items.STONE, Items.STONE);
		helper.assertTrue(mixed.isEmpty(), "plain stone crafts a mortar");
		helper.succeed();
	}

	private static ItemStack smith(GameTestHelper helper, ServerPlayer player, ItemStack dust) {
		SmithingMenu menu = new SmithingMenu(1, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), BlockPos.ZERO));
		menu.getSlot(SmithingMenu.TEMPLATE_SLOT).set(new ItemStack(Items.COAST_ARMOR_TRIM_SMITHING_TEMPLATE));
		menu.getSlot(SmithingMenu.BASE_SLOT).set(new ItemStack(Items.IRON_CHESTPLATE));
		menu.getSlot(SmithingMenu.ADDITIONAL_SLOT).set(dust);
		menu.slotsChanged(menu.getSlot(SmithingMenu.BASE_SLOT).container);
		return menu.getSlot(SmithingMenu.RESULT_SLOT).getItem();
	}

	@GameTest
	public void smithingGatesStyledDust(GameTestHelper helper) {
		ItemStack slimeDust = goldDust();
		slimeDust.set(TrimsGaloreComponents.STYLE, new TrimStyleComponent(slime(helper)));
		helper.assertTrue(smith(helper, Knows.player(helper, 5), slimeDust).isEmpty(), "slime trim at 5");
		TrimsGaloreTrim trim = smith(helper, Knows.player(helper, 6), slimeDust).get(TrimsGaloreComponents.TRIM);
		helper.assertTrue(trim != null && trim.style().isPresent(), "no slime trim at 6");
		helper.assertTrue(!smith(helper, Knows.player(helper, 0), goldDust()).isEmpty(), "plain dust trim blocked at 0");
		helper.succeed();
	}

	@GameTest
	public void crafterCraftsOnlyUngatedRecipes(GameTestHelper helper) {
		ItemStack d = new ItemStack(Items.DEEPSLATE);
		var plain = net.minecraft.world.level.block.CrafterBlock.getPotentialResults(helper.getLevel(), net.minecraft.world.item.crafting.CraftingInput.of(3, 3,
			List.of(ItemStack.EMPTY, new ItemStack(Items.FLINT), ItemStack.EMPTY, d, new ItemStack(Items.BOWL), d, d, d, d)));
		helper.assertTrue(plain.isPresent(), "the level-0 mortar recipe did not autocraft");
		ItemStack o = new ItemStack(Items.CRYING_OBSIDIAN);
		var gated = net.minecraft.world.level.block.CrafterBlock.getPotentialResults(helper.getLevel(), net.minecraft.world.item.crafting.CraftingInput.of(3, 3,
			List.of(ItemStack.EMPTY, o, ItemStack.EMPTY, o, new ItemStack(TEMPLATES.getFirst()), o, ItemStack.EMPTY, o, ItemStack.EMPTY)));
		helper.assertTrue(gated.isEmpty(), "the level-9 blank template autocrafted");
		helper.succeed();
	}

	@GameTest
	public void designSmithingChecksTheDustStyle(GameTestHelper helper) {
		ItemStack written = new ItemStack(TrimsGaloreItems.WRITTEN_TRIM_TEMPLATE);
		written.set(TrimsGaloreComponents.DESIGN, new io.github.mackle449.trimsgalore.trim.TrimDesign(java.util.Optional.of("Test"),
			io.github.mackle449.trimsgalore.trim.Cells.empty().with(22, 24, io.github.mackle449.trimsgalore.trim.Cells.DRAWN), io.github.mackle449.trimsgalore.trim.Cells.empty()));
		ItemStack voided = goldDust();
		voided.set(TrimsGaloreComponents.STYLE, new TrimStyleComponent(helper.getLevel().registryAccess().lookupOrThrow(TrimStyle.KEY)
			.getOrThrow(ResourceKey.create(TrimStyle.KEY, TrimsGalore.id("voided")))));
		for (int[] c : new int[][] {{8, 0}, {9, 1}}) {
			ServerPlayer player = Knows.player(helper, c[0]);
			SmithingMenu menu = new SmithingMenu(1, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), BlockPos.ZERO));
			menu.getSlot(SmithingMenu.TEMPLATE_SLOT).set(written.copy());
			menu.getSlot(SmithingMenu.BASE_SLOT).set(new ItemStack(Items.IRON_CHESTPLATE));
			menu.getSlot(SmithingMenu.ADDITIONAL_SLOT).set(voided.copy());
			menu.slotsChanged(menu.getSlot(SmithingMenu.BASE_SLOT).container);
			boolean has = !menu.getSlot(SmithingMenu.RESULT_SLOT).getItem().isEmpty();
			helper.assertTrue(has == (c[1] == 1), "design + voided dust at level " + c[0] + ": result " + has);
		}
		helper.succeed();
	}
}
