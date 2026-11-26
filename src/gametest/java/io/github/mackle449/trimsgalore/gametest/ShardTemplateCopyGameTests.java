package io.github.mackle449.trimsgalore.gametest;

import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import java.util.Arrays;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;

/** Shaped template copy, an upside-down T: template over (shard, its vanilla copy block, shard) -> 2 templates. */
public class ShardTemplateCopyGameTests {
	/** Crafts a 3x3 grid filled in slot order; null and missing slots are empty. */
	private static Optional<ItemStack> craft(GameTestHelper helper, Item... slots) {
		ItemStack[] grid = new ItemStack[9];
		Arrays.setAll(grid, i -> i < slots.length && slots[i] != null ? new ItemStack(slots[i]) : ItemStack.EMPTY);
		CraftingInput input = CraftingInput.of(3, 3, Arrays.asList(grid));
		return helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel())
			.map(h -> h.value().assemble(input));
	}

	/** The T in the top two rows of the grid ({@code row} 0) or the bottom two ({@code row} 1). */
	private static Optional<ItemStack> craftT(GameTestHelper helper, int row, Item left, Item template, Item block, Item right) {
		Item[] slots = new Item[9];
		slots[row * 3 + 1] = template;
		slots[row * 3 + 3] = left;
		slots[row * 3 + 4] = block;
		slots[row * 3 + 5] = right;
		return craft(helper, slots);
	}

	@GameTest
	public void shardCopiesVanillaTemplate(GameTestHelper helper) {
		Item shard = TrimsGaloreItems.TRIM_SHARDS;
		Item[][] pairs = {{Items.SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE, Items.COBBLESTONE},
			{Items.DUNE_ARMOR_TRIM_SMITHING_TEMPLATE, Items.SANDSTONE}};
		for (Item[] pair : pairs) {
			for (int row = 0; row < 2; row++) {
				ItemStack out = craftT(helper, row, shard, pair[0], pair[1], shard).orElse(null);
				helper.assertTrue(out != null, pair[0] + " + " + pair[1] + " did not match at row " + row);
				helper.assertTrue(out.is(pair[0]) && out.getCount() == 2, "crafted " + out);
			}
		}
		helper.succeed();
	}

	@GameTest
	public void copyNeedsShardAndRightTemplate(GameTestHelper helper) {
		Item shard = TrimsGaloreItems.TRIM_SHARDS;
		Item sentry = Items.SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE;
		helper.assertTrue(craftT(helper, 0, null, sentry, Items.COBBLESTONE, null).isEmpty(), "matched without a shard");
		helper.assertTrue(craftT(helper, 0, shard, sentry, Items.COBBLESTONE, null).isEmpty(), "matched with one shard");
		helper.assertTrue(craftT(helper, 0, shard, TrimsGaloreItems.BLANK_TRIM_TEMPLATE, Items.COBBLESTONE, shard).isEmpty(),
			"blank template matched");
		helper.assertTrue(craftT(helper, 0, shard, sentry, Items.SANDSTONE, shard).isEmpty(), "wrong block matched");
		helper.succeed();
	}

	@GameTest
	public void looseLayoutDoesNotCopy(GameTestHelper helper) {
		Item s = TrimsGaloreItems.TRIM_SHARDS;
		Item t = Items.SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE;
		Item b = Items.COBBLESTONE;
		helper.assertTrue(craft(helper, t, b, s, s).isEmpty(), "filled in order matched");
		helper.assertTrue(craft(helper, t, b, null, s, s).isEmpty(), "2x2 square matched");
		helper.assertTrue(craft(helper, s, b, s, null, t).isEmpty(), "upright T matched");
		helper.assertTrue(craft(helper, null, b, null, s, t, s).isEmpty(), "template and block swapped matched");
		helper.succeed();
	}
}
