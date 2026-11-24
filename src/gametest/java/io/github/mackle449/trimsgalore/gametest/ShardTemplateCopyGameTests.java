package io.github.mackle449.trimsgalore.gametest;

import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;

/** Shapeless template copy: template + its vanilla copy block + 2 trim shards -> 2 templates. */
public class ShardTemplateCopyGameTests {
	private static java.util.Optional<ItemStack> craft(GameTestHelper helper, ItemStack... items) {
		CraftingInput input = CraftingInput.of(3, 3, java.util.Arrays.asList(
			java.util.stream.Stream.concat(java.util.Arrays.stream(items),
				java.util.stream.Stream.generate(() -> ItemStack.EMPTY)).limit(9).toArray(ItemStack[]::new)));
		return helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel())
			.map(h -> h.value().assemble(input));
	}

	@GameTest
	public void shardCopiesVanillaTemplate(GameTestHelper helper) {
		ItemStack shards = new ItemStack(TrimsGaloreItems.TRIM_SHARDS);
		ItemStack out = craft(helper, new ItemStack(Items.SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE),
			new ItemStack(Items.COBBLESTONE), shards.copy(), shards.copy()).orElse(null);
		helper.assertTrue(out != null, "sentry + cobblestone + shard did not match");
		helper.assertTrue(out.is(Items.SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE) && out.getCount() == 2, "crafted " + out);
		helper.assertTrue(craft(helper, new ItemStack(Items.DUNE_ARMOR_TRIM_SMITHING_TEMPLATE),
			new ItemStack(Items.SANDSTONE), shards.copy(), shards.copy()).isPresent(), "dune + sandstone did not match");
		helper.succeed();
	}

	@GameTest
	public void copyNeedsShardAndRightTemplate(GameTestHelper helper) {
		helper.assertTrue(craft(helper, new ItemStack(Items.SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE),
			new ItemStack(Items.COBBLESTONE)).isEmpty(), "matched without a shard");
		helper.assertTrue(craft(helper, new ItemStack(Items.SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE),
			new ItemStack(Items.COBBLESTONE), new ItemStack(TrimsGaloreItems.TRIM_SHARDS)).isEmpty(), "matched with one shard");
		helper.assertTrue(craft(helper, new ItemStack(TrimsGaloreItems.BLANK_TRIM_TEMPLATE),
			new ItemStack(Items.COBBLESTONE), new ItemStack(TrimsGaloreItems.TRIM_SHARDS), new ItemStack(TrimsGaloreItems.TRIM_SHARDS)).isEmpty(), "blank template matched");
		helper.assertTrue(craft(helper, new ItemStack(Items.SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE),
			new ItemStack(Items.SANDSTONE), new ItemStack(TrimsGaloreItems.TRIM_SHARDS), new ItemStack(TrimsGaloreItems.TRIM_SHARDS)).isEmpty(), "wrong block matched");
		helper.succeed();
	}
}
