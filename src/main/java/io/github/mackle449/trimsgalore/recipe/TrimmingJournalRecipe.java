package io.github.mackle449.trimsgalore.recipe;

import com.mojang.serialization.MapCodec;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * Book + any {@code #trimsgalore:trim_templates} template (shapeless) = a trimming journal, and the template is given
 * back (a custom recipe because vanilla remainders belong to the item, and a template has none).
 */
public class TrimmingJournalRecipe extends CustomRecipe {
	public static final TagKey<Item> TEMPLATES = TagKey.create(Registries.ITEM, TrimsGalore.id("trim_templates"));
	public static final MapCodec<TrimmingJournalRecipe> MAP_CODEC = MapCodec.unit(TrimmingJournalRecipe::new);
	public static final StreamCodec<RegistryFriendlyByteBuf, TrimmingJournalRecipe> STREAM_CODEC = StreamCodec.unit(new TrimmingJournalRecipe());
	public static final RecipeSerializer<TrimmingJournalRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

	@Override
	public boolean matches(CraftingInput input, Level level) {
		return input.ingredientCount() == 2 && slotOf(input, true) >= 0 && slotOf(input, false) >= 0;
	}

	/** The grid slot of the book (or of the template), -1 if none. */
	private static int slotOf(CraftingInput input, boolean book) {
		for (int i = 0; i < input.size(); i++) {
			ItemStack stack = input.getItem(i);
			if (book ? stack.is(Items.BOOK) : stack.is(TEMPLATES)) {
				return i;
			}
		}
		return -1;
	}

	@Override
	public ItemStack assemble(CraftingInput input) {
		return new ItemStack(TrimsGaloreItems.TRIMMING_JOURNAL);
	}

	@Override
	public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
		NonNullList<ItemStack> remainders = CraftingRecipe.defaultCraftingReminder(input);
		int template = slotOf(input, false);
		if (template >= 0) {
			remainders.set(template, input.getItem(template).copyWithCount(1));
		}
		return remainders;
	}

	@Override
	public RecipeSerializer<TrimmingJournalRecipe> getSerializer() {
		return SERIALIZER;
	}
}
