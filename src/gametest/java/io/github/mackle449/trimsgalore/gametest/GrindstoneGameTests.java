package io.github.mackle449.trimsgalore.gametest;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.trim.Cells;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.PatternSource;
import io.github.mackle449.trimsgalore.trim.TrimDesign;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreTrim;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import net.minecraft.world.item.equipment.trim.TrimPattern;
import net.minecraft.world.item.equipment.trim.TrimPatterns;

/** Grindstone trim removal and trimming essence: vanilla and custom trims, enchantments, untrimmed items, merging. */
public class GrindstoneGameTests {
	private static ItemStack vanillaTrimmed(GameTestHelper helper, ItemStack stack) {
		var access = helper.getLevel().registryAccess();
		Holder<TrimMaterial> gold = access.lookupOrThrow(Registries.TRIM_MATERIAL).getOrThrow(TrimMaterials.GOLD);
		Holder<TrimPattern> sentry = access.lookupOrThrow(Registries.TRIM_PATTERN).getOrThrow(TrimPatterns.SENTRY);
		stack.set(DataComponents.TRIM, new ArmorTrim(gold, sentry));
		return stack;
	}

	private static ItemStack customTrimmed(GameTestHelper helper, ItemStack stack, boolean design, boolean styled, boolean glow) {
		var access = helper.getLevel().registryAccess();
		PatternSource pattern = design
			? new PatternSource.Design(TrimDesign.of(Cells.empty().with(22, 24, Cells.DRAWN), Cells.empty()))
			: new PatternSource.Vanilla(access.lookupOrThrow(Registries.TRIM_PATTERN).getOrThrow(TrimPatterns.BOLT));
		Optional<Holder<TrimStyle>> style = styled
			? Optional.of(access.lookupOrThrow(TrimStyle.KEY).getOrThrow(ResourceKey.create(TrimStyle.KEY, TrimsGalore.id("slime"))))
			: Optional.empty();
		PaletteSource palette = new PaletteSource.Blend(DustComposition.of(TrimMaterials.GOLD));
		stack.set(TrimsGaloreComponents.TRIM, new TrimsGaloreTrim(pattern, palette, style, glow));
		return stack;
	}

	private static GrindstoneMenu menu(GameTestHelper helper, ServerPlayer player, ItemStack first, ItemStack second) {
		GrindstoneMenu menu = new GrindstoneMenu(1, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), BlockPos.ZERO));
		menu.getSlot(GrindstoneMenu.INPUT_SLOT).set(first);
		menu.getSlot(GrindstoneMenu.ADDITIONAL_SLOT).set(second);
		return menu;
	}

	private static ItemStack enchanted(GameTestHelper helper, ItemStack stack) {
		var enchantments = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
		Holder<Enchantment> protection = enchantments.getOrThrow(Enchantments.PROTECTION);
		Holder<Enchantment> binding = enchantments.getOrThrow(Enchantments.BINDING_CURSE);
		stack.enchant(protection, 2);
		stack.enchant(binding, 1);
		return stack;
	}

	private static int essence(ServerPlayer player) {
		return player.getInventory().countItem(TrimsGaloreItems.TRIMMING_ESSENCE);
	}

	private static boolean trimless(ItemStack stack) {
		return !stack.has(DataComponents.TRIM) && !stack.has(TrimsGaloreComponents.TRIM);
	}

	@GameTest
	public void vanillaTrimmedPieceComesOutPlainWithOneEssence(GameTestHelper helper) {
		ServerPlayer player = Knows.player(helper, 0);
		GrindstoneMenu menu = menu(helper, player, vanillaTrimmed(helper, new ItemStack(Items.IRON_CHESTPLATE)), ItemStack.EMPTY);
		ItemStack result = menu.getSlot(GrindstoneMenu.RESULT_SLOT).getItem();
		helper.assertTrue(result.is(Items.IRON_CHESTPLATE) && trimless(result), "result was " + result);
		helper.assertTrue(essence(player) == 0, "essence before taking");
		menu.clicked(GrindstoneMenu.RESULT_SLOT, 0, ContainerInput.PICKUP, player);
		helper.assertTrue(menu.getCarried().is(Items.IRON_CHESTPLATE) && trimless(menu.getCarried()), "took " + menu.getCarried());
		helper.assertTrue(essence(player) == 1, "essence " + essence(player));
		helper.assertTrue(menu.getSlot(GrindstoneMenu.INPUT_SLOT).getItem().isEmpty(), "input was kept");
		helper.succeed();
	}

	@GameTest
	public void styledGlowingDesignPieceGivesFourEssence(GameTestHelper helper) {
		ServerPlayer player = Knows.player(helper, 0);
		ItemStack piece = customTrimmed(helper, new ItemStack(Items.DIAMOND_CHESTPLATE), true, true, true);
		GrindstoneMenu menu = menu(helper, player, ItemStack.EMPTY, piece); // either input slot works
		helper.assertTrue(trimless(menu.getSlot(GrindstoneMenu.RESULT_SLOT).getItem()), "trim kept: " + menu.getSlot(GrindstoneMenu.RESULT_SLOT).getItem());
		menu.clicked(GrindstoneMenu.RESULT_SLOT, 0, ContainerInput.QUICK_MOVE, player);
		helper.assertTrue(essence(player) == 4, "essence " + essence(player));
		helper.assertTrue(player.getInventory().countItem(Items.DIAMOND_CHESTPLATE) == 1, "piece not moved to the inventory");
		helper.succeed();
	}

	@GameTest
	public void essenceCountsOnlyTheExtrasThePieceHas(GameTestHelper helper) {
		boolean[][] flags = {{false, false, false}, {false, true, false}, {false, false, true}, {true, false, false}, {true, true, false}};
		int[] expected = {1, 2, 2, 2, 3};
		for (int i = 0; i < flags.length; i++) {
			ServerPlayer player = Knows.player(helper, 0);
			ItemStack piece = customTrimmed(helper, new ItemStack(Items.GOLDEN_HELMET), flags[i][0], flags[i][1], flags[i][2]);
			menu(helper, player, piece, ItemStack.EMPTY).clicked(GrindstoneMenu.RESULT_SLOT, 0, ContainerInput.PICKUP, player);
			helper.assertTrue(essence(player) == expected[i], "case " + i + " gave " + essence(player));
		}
		helper.succeed();
	}

	@GameTest
	public void enchantedTrimmedPieceKeepsVanillaDisenchantAndLosesTrim(GameTestHelper helper) {
		for (boolean custom : new boolean[] {false, true}) {
			ServerPlayer player = Knows.player(helper, 0);
			ItemStack untrimmed = enchanted(helper, new ItemStack(Items.DIAMOND_CHESTPLATE));
			ItemStack vanilla = menu(helper, player, untrimmed.copy(), ItemStack.EMPTY).getSlot(GrindstoneMenu.RESULT_SLOT).getItem().copy();
			ItemStack trimmed = custom ? customTrimmed(helper, untrimmed.copy(), false, false, false) : vanillaTrimmed(helper, untrimmed.copy());
			GrindstoneMenu menu = menu(helper, player, trimmed, ItemStack.EMPTY);
			ItemStack result = menu.getSlot(GrindstoneMenu.RESULT_SLOT).getItem();
			helper.assertTrue(!result.isEmpty() && trimless(result), "custom=" + custom + " result " + result);
			ItemEnchantments kept = result.get(DataComponents.ENCHANTMENTS);
			helper.assertTrue(kept != null && kept.equals(vanilla.get(DataComponents.ENCHANTMENTS)) && kept.size() == 1,
				"custom=" + custom + " enchantments " + kept + " vs vanilla " + vanilla.get(DataComponents.ENCHANTMENTS));
			helper.assertTrue(ItemStack.isSameItemSameComponents(result, vanilla) || result.getDamageValue() == vanilla.getDamageValue(),
				"result differs from vanilla beyond the trim");
			menu.clicked(GrindstoneMenu.RESULT_SLOT, 0, ContainerInput.PICKUP, player);
			helper.assertTrue(essence(player) == 1, "custom=" + custom + " essence " + essence(player));
		}
		helper.succeed();
	}

	@GameTest
	public void untrimmedItemsBehaveAsVanilla(GameTestHelper helper) {
		ServerPlayer player = Knows.player(helper, 0);
		GrindstoneMenu plain = menu(helper, player, new ItemStack(Items.IRON_CHESTPLATE), ItemStack.EMPTY);
		helper.assertTrue(plain.getSlot(GrindstoneMenu.RESULT_SLOT).getItem().isEmpty(), "plain armor has a result");

		GrindstoneMenu disenchant = menu(helper, player, enchanted(helper, new ItemStack(Items.IRON_CHESTPLATE)), ItemStack.EMPTY);
		ItemStack result = disenchant.getSlot(GrindstoneMenu.RESULT_SLOT).getItem();
		helper.assertTrue(result.is(Items.IRON_CHESTPLATE) && result.get(DataComponents.ENCHANTMENTS).size() == 1, "disenchant gave " + result);
		disenchant.clicked(GrindstoneMenu.RESULT_SLOT, 0, ContainerInput.PICKUP, player);
		helper.assertTrue(essence(player) == 0, "essence for an untrimmed item: " + essence(player));
		helper.succeed();
	}

	@GameTest
	public void mergingTwoPiecesIsVanillaAndGivesNoEssence(GameTestHelper helper) {
		ServerPlayer player = Knows.player(helper, 0);
		ItemStack a = vanillaTrimmed(helper, new ItemStack(Items.IRON_CHESTPLATE));
		a.setDamageValue(100);
		ItemStack b = new ItemStack(Items.IRON_CHESTPLATE);
		b.setDamageValue(100);
		GrindstoneMenu menu = menu(helper, player, a, b);
		ItemStack result = menu.getSlot(GrindstoneMenu.RESULT_SLOT).getItem();
		helper.assertTrue(result.is(Items.IRON_CHESTPLATE) && result.has(DataComponents.TRIM), "merge changed: " + result);
		menu.clicked(GrindstoneMenu.RESULT_SLOT, 0, ContainerInput.PICKUP, player);
		helper.assertTrue(essence(player) == 0, "essence for a merge: " + essence(player));
		helper.succeed();
	}
}
