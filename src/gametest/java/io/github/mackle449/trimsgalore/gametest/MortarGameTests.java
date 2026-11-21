package io.github.mackle449.trimsgalore.gametest;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.recipe.MortarBlendRecipe;
import io.github.mackle449.trimsgalore.trim.CoalMaterial;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import net.minecraft.world.item.equipment.trim.TrimMaterials;

public class MortarGameTests {
	private static final Item[] MATERIAL_ITEMS = {
		Items.GOLD_INGOT, Items.DIAMOND, Items.IRON_INGOT, Items.COPPER_INGOT,
		Items.EMERALD, Items.LAPIS_LAZULI, Items.QUARTZ, Items.REDSTONE};

	private final MortarBlendRecipe recipe = new MortarBlendRecipe();

	private static ItemStack mortar() {
		return new ItemStack(TrimsGaloreItems.MORTAR_AND_PESTLE);
	}

	private static ItemStack dust(ResourceKey<TrimMaterial> material) {
		ItemStack stack = new ItemStack(TrimsGaloreItems.TRIMMING_DUST);
		stack.set(TrimsGaloreComponents.DUST, DustComposition.of(material));
		return stack;
	}

	private static CraftingInput grid(ItemStack... stacks) {
		List<ItemStack> items = new ArrayList<>(List.of(stacks));
		while (items.size() < 9) {
			items.add(ItemStack.EMPTY);
		}
		return CraftingInput.of(3, 3, items);
	}

	private static CraftingInput mortarWith(ItemStack... inputs) {
		ItemStack[] all = new ItemStack[inputs.length + 1];
		all[0] = mortar();
		System.arraycopy(inputs, 0, all, 1, inputs.length);
		return grid(all);
	}

	private static Holder<Enchantment> enchantment(ServerLevel level, ResourceKey<Enchantment> key) {
		return level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
	}

	@GameTest
	public void mortarBlendsOneToEightInputs(GameTestHelper helper) {
		for (int n = 1; n <= 8; n++) {
			ItemStack[] inputs = new ItemStack[n];
			List<DustComposition> expected = new ArrayList<>();
			for (int i = 0; i < n; i++) {
				inputs[i] = new ItemStack(MATERIAL_ITEMS[i]);
				expected.add(DustComposition.of(inputs[i].get(DataComponents.PROVIDES_TRIM_MATERIAL).unwrapKey().orElseThrow()));
			}
			CraftingInput input = mortarWith(inputs);
			helper.assertTrue(recipe.matches(input, helper.getLevel()), n + " inputs did not match");
			ItemStack out = recipe.assemble(input);
			helper.assertTrue(out.is(TrimsGaloreItems.TRIMMING_DUST) && out.getCount() == n, n + " inputs gave " + out);
			helper.assertTrue(DustComposition.blend(expected).equals(out.get(TrimsGaloreComponents.DUST)), n + " inputs blended wrongly");
		}
		helper.succeed();
	}

	/** Coal and charcoal provide the coal material (default item component event), so the mortar blends them like any material. */
	@GameTest
	public void coalAndCharcoalAreMaterialsOnTheMortarPath(GameTestHelper helper) {
		ResourceKey<TrimMaterial> coal = CoalMaterial.KEY;
		for (Item item : new Item[] {Items.COAL, Items.CHARCOAL}) {
			ItemStack stack = new ItemStack(item);
			helper.assertTrue(stack.get(DataComponents.PROVIDES_TRIM_MATERIAL) != null
				&& coal.equals(stack.get(DataComponents.PROVIDES_TRIM_MATERIAL).unwrapKey().orElse(null)), item + " does not provide coal");
			ItemStack out = recipe.assemble(mortarWith(stack, new ItemStack(Items.GOLD_INGOT)));
			DustComposition dust = out.get(TrimsGaloreComponents.DUST);
			helper.assertTrue(out.getCount() == 2 && dust != null && dust.weight(coal) == 420 && dust.weight(TrimMaterials.GOLD) == 420, item + " blend " + dust);
		}
		helper.succeed();
	}

	@GameTest
	public void threeGoldOneDiamondIs630To210(GameTestHelper helper) {
		ItemStack out = recipe.assemble(mortarWith(
			new ItemStack(Items.GOLD_INGOT), new ItemStack(Items.GOLD_INGOT), new ItemStack(Items.GOLD_INGOT), new ItemStack(Items.DIAMOND)));
		DustComposition dust = out.get(TrimsGaloreComponents.DUST);
		helper.assertTrue(out.getCount() == 4 && dust != null, "no 4-dust output");
		helper.assertTrue(dust.weight(TrimMaterials.GOLD) == 630 && dust.weight(TrimMaterials.DIAMOND) == 210, "weights " + dust);
		helper.succeed();
	}

	@GameTest
	public void dustReblendsWithItem(GameTestHelper helper) {
		ItemStack out = recipe.assemble(mortarWith(dust(TrimMaterials.GOLD), new ItemStack(Items.DIAMOND)));
		DustComposition dust = out.get(TrimsGaloreComponents.DUST);
		helper.assertTrue(out.getCount() == 2 && dust != null, "no 2-dust output");
		helper.assertTrue(dust.weight(TrimMaterials.GOLD) == 420 && dust.weight(TrimMaterials.DIAMOND) == 420, "weights " + dust);
		helper.succeed();
	}

	@GameTest
	public void invalidGridsAreRejected(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		helper.assertFalse(recipe.matches(mortarWith(new ItemStack(Items.STICK)), level), "non-material input matched");
		helper.assertFalse(recipe.matches(mortarWith(new ItemStack(Items.GOLD_INGOT), new ItemStack(Items.STICK)), level), "mixed non-material input matched");
		helper.assertFalse(recipe.matches(mortarWith(), level), "zero inputs matched");
		helper.assertFalse(recipe.matches(grid(new ItemStack(Items.GOLD_INGOT)), level), "no mortar matched");
		helper.assertFalse(recipe.matches(grid(mortar(), mortar(), new ItemStack(Items.GOLD_INGOT)), level), "two mortars matched");
		helper.assertFalse(recipe.matches(mortarWith(new ItemStack(TrimsGaloreItems.TRIMMING_DUST)), level), "dust without component matched");
		ItemStack direct = new ItemStack(Items.AMETHYST_SHARD);
		direct.set(DataComponents.PROVIDES_TRIM_MATERIAL,
			Holder.direct(new TrimMaterial(TrimsGalore.id("direct"), Component.empty())));
		helper.assertFalse(recipe.matches(mortarWith(direct), level), "direct-holder material matched");
		helper.assertTrue(recipe.assemble(mortarWith(new ItemStack(Items.STICK))).isEmpty(), "assembled an invalid grid");
		// 9 slots: the mortar leaves room for at most 8 inputs, so 9 inputs only exist without a mortar.
		helper.succeed();
	}

	@GameTest
	public void mortarComesBackWithOneDamage(GameTestHelper helper) {
		ItemStack worn = mortar();
		worn.setDamageValue(10);
		NonNullList<ItemStack> rest = recipe.getRemainingItems(grid(worn, new ItemStack(Items.GOLD_INGOT)));
		helper.assertTrue(rest.get(0).is(TrimsGaloreItems.MORTAR_AND_PESTLE) && rest.get(0).getDamageValue() == 11,
			"mortar remainder was " + rest.get(0));
		helper.assertTrue(rest.get(1).isEmpty(), "material left a remainder");
		helper.assertTrue(worn.getDamageValue() == 10, "input mortar was mutated");
		helper.succeed();
	}

	@GameTest
	public void mortarBreaksOnLastUse(GameTestHelper helper) {
		ItemStack last = mortar();
		last.setDamageValue(last.getMaxDamage() - 1);
		NonNullList<ItemStack> rest = recipe.getRemainingItems(grid(last, new ItemStack(Items.GOLD_INGOT)));
		helper.assertTrue(rest.get(0).isEmpty(), "mortar survived its last use: " + rest.get(0));
		helper.succeed();
	}

	/** Takes one craft from the result slot, like a click, and returns what was crafted. */
	private static ItemStack craftOnce(CraftingMenu menu, ServerPlayer player) {
		menu.clicked(CraftingMenu.RESULT_SLOT, 0, ContainerInput.PICKUP, player);
		ItemStack crafted = menu.getCarried();
		menu.setCarried(ItemStack.EMPTY);
		return crafted;
	}

	/** A crafting menu bound to the level (the NULL access never recalculates the result). */
	private static CraftingMenu menu(GameTestHelper helper, ServerPlayer player) {
		return new CraftingMenu(1, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), BlockPos.ZERO));
	}

	private static void setGrid(CraftingMenu menu, int gridIndex, ItemStack stack) {
		Slot slot = menu.getInputGridSlots().get(gridIndex);
		slot.container.setItem(slot.getContainerSlot(), stack);
		menu.slotsChanged(slot.container);
	}

	@GameTest
	public void craftingMenuDamagesMortarOnce(GameTestHelper helper) {
		ServerPlayer player = Knows.player(helper);
		CraftingMenu menu = menu(helper, player);
		setGrid(menu, 0, mortar());
		setGrid(menu, 1, new ItemStack(Items.GOLD_INGOT));
		setGrid(menu, 2, new ItemStack(Items.DIAMOND));
		ItemStack crafted = craftOnce(menu, player);
		helper.assertTrue(crafted.is(TrimsGaloreItems.TRIMMING_DUST) && crafted.getCount() == 2, "crafted " + crafted);
		ItemStack left = menu.getInputGridSlots().get(0).getItem();
		helper.assertTrue(left.is(TrimsGaloreItems.MORTAR_AND_PESTLE) && left.getDamageValue() == 1, "mortar left as " + left);
		helper.assertTrue(menu.getInputGridSlots().get(1).getItem().isEmpty(), "gold not consumed");
		helper.succeed();
	}

	@GameTest
	public void craftingMenuBreaksMortarOnLastUse(GameTestHelper helper) {
		ServerPlayer player = Knows.player(helper);
		CraftingMenu menu = menu(helper, player);
		ItemStack last = mortar();
		last.setDamageValue(last.getMaxDamage() - 1);
		setGrid(menu, 0, last);
		setGrid(menu, 1, new ItemStack(Items.GOLD_INGOT));
		helper.assertTrue(craftOnce(menu, player).getCount() == 1, "last craft did not happen");
		helper.assertTrue(menu.getInputGridSlots().get(0).getItem().isEmpty(), "mortar did not break");
		helper.succeed();
	}

	@GameTest
	public void shiftClickCostsOneDurabilityPerCraft(GameTestHelper helper) {
		ServerPlayer player = Knows.player(helper);
		CraftingMenu menu = menu(helper, player);
		setGrid(menu, 0, mortar());
		setGrid(menu, 1, new ItemStack(Items.GOLD_INGOT, 5));
		menu.clicked(CraftingMenu.RESULT_SLOT, 0, ContainerInput.QUICK_MOVE, player);
		ItemStack left = menu.getInputGridSlots().get(0).getItem();
		helper.assertTrue(left.is(TrimsGaloreItems.MORTAR_AND_PESTLE) && left.getDamageValue() == 5, "mortar after 5 shift-crafts: " + left);
		int dust = 0;
		for (ItemStack s : player.getInventory().getNonEquipmentItems()) {
			if (s.is(TrimsGaloreItems.TRIMMING_DUST)) {
				dust += s.getCount();
			}
		}
		helper.assertTrue(dust == 5, "expected 5 dust in the inventory, got " + dust);
		helper.succeed();
	}

	/**
	 * Unbreaking III on a non-armor item skips damage 3 times in 4, so 200 crafts average 50 damage (sd about 6).
	 * Under 120 is more than 11 sd away, and without the mixin the damage would be exactly 200.
	 */
	@GameTest
	public void unbreakingReducesMortarDamage(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ServerPlayer player = Knows.player(helper);
		CraftingMenu menu = menu(helper, player);
		ItemStack tool = mortar();
		tool.set(DataComponents.MAX_DAMAGE, 100_000);
		tool.enchant(enchantment(level, Enchantments.UNBREAKING), 3);
		setGrid(menu, 0, tool);
		for (int i = 0; i < 200; i++) {
			setGrid(menu, 1, new ItemStack(Items.GOLD_INGOT));
			helper.assertTrue(craftOnce(menu, player).getCount() == 1, "craft " + i + " failed");
		}
		int damage = menu.getInputGridSlots().get(0).getItem().getDamageValue();
		helper.assertTrue(damage > 0 && damage < 120, "Unbreaking III over 200 crafts took " + damage + " damage");
		helper.succeed();
	}

	@GameTest
	public void mortarRecipesAreLoaded(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ResourceKey<Recipe<?>> craftKey = ResourceKey.create(Registries.RECIPE, TrimsGalore.id("mortar_and_pestle"));
		var holder = level.recipeAccess().byKey(craftKey);
		helper.assertTrue(holder.isPresent(), "mortar_and_pestle recipe missing");
		CraftingRecipe craft = (CraftingRecipe) holder.get().value();
		CraftingInput pattern = grid(
			ItemStack.EMPTY, new ItemStack(Items.FLINT), ItemStack.EMPTY,
			new ItemStack(Items.DEEPSLATE), new ItemStack(Items.BOWL), new ItemStack(Items.DEEPSLATE),
			new ItemStack(Items.DEEPSLATE), new ItemStack(Items.DEEPSLATE), new ItemStack(Items.DEEPSLATE));
		helper.assertTrue(craft.matches(pattern, level), "mortar recipe does not match its pattern");
		helper.assertTrue(craft.assemble(pattern).is(TrimsGaloreItems.MORTAR_AND_PESTLE), "mortar recipe made the wrong item");
		var blend = level.recipeAccess().byKey(ResourceKey.create(Registries.RECIPE, TrimsGalore.id("mortar_blend")));
		helper.assertTrue(blend.isPresent() && blend.get().value() instanceof MortarBlendRecipe, "mortar_blend recipe missing");
		helper.succeed();
	}

	@GameTest
	public void mortarSupportsUnbreakingAndMendingButNotAnvilRepair(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ItemStack tool = mortar();
		helper.assertTrue(tool.isEnchantable(), "mortar is not enchantable");
		helper.assertTrue(enchantment(level, Enchantments.UNBREAKING).value().isSupportedItem(tool), "no Unbreaking");
		helper.assertTrue(enchantment(level, Enchantments.MENDING).value().isSupportedItem(tool), "no Mending");
		helper.assertTrue(tool.get(DataComponents.REPAIRABLE) == null, "mortar is anvil-repairable");
		helper.succeed();
	}
}
