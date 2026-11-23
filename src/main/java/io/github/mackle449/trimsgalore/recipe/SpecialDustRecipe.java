package io.github.mackle449.trimsgalore.recipe;

import com.mojang.serialization.MapCodec;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.trim.TrimStyleComponent;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * A stylish gem washes the color out: the mortar, a gem and exactly 1 colored dust whose style is {@code special}-capable give
 * 1 special dust of that style (only {@code trimsgalore:style}; glow stays). The gem is consumed; the mortar takes 1 damage like in {@link MortarBlendRecipe} (no mortar = no match). Plain dust, special dust and other styles do not match.
 */
public class SpecialDustRecipe extends CustomRecipe implements MortarRecipe {
	public static final MapCodec<SpecialDustRecipe> MAP_CODEC = MapCodec.unit(SpecialDustRecipe::new);
	public static final StreamCodec<RegistryFriendlyByteBuf, SpecialDustRecipe> STREAM_CODEC =
		StreamCodec.unit(new SpecialDustRecipe());
	public static final RecipeSerializer<SpecialDustRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

	/** The dust if the grid is exactly the mortar, a stylish gem and one washable dust, else null. */
	private static @Nullable ItemStack washable(CraftingInput input) {
		if (input.ingredientCount() != 3 || mortarSlot(input) < 0) {
			return null;
		}
		boolean gem = false;
		ItemStack dust = null;
		for (int i = 0; i < input.size(); i++) {
			ItemStack stack = input.getItem(i);
			if (stack.isEmpty()) {
				continue;
			}
			TrimStyleComponent style = stack.get(TrimsGaloreComponents.STYLE);
			if (stack.is(TrimsGaloreItems.MORTAR_AND_PESTLE)) {
				continue; // counted by mortarSlot
			} else if (stack.is(TrimsGaloreItems.STYLISH_GEM) && !gem) {
				gem = true;
			} else if (stack.is(TrimsGaloreItems.TRIMMING_DUST) && dust == null && style != null
				&& stack.get(TrimsGaloreComponents.DUST) != null && style.style().isPresent() && style.style().get().value().special()) {
				dust = stack;
			} else {
				return null;
			}
		}
		return gem ? dust : null;
	}

	private static int mortarSlot(CraftingInput input) {
		int slot = -1;
		for (int i = 0; i < input.size(); i++) {
			if (input.getItem(i).is(TrimsGaloreItems.MORTAR_AND_PESTLE)) {
				if (slot >= 0) {
					return -1; // exactly one
				}
				slot = i;
			}
		}
		return slot;
	}

	@Override
	public boolean matches(CraftingInput input, Level level) {
		return washable(input) != null;
	}

	@Override
	public ItemStack assemble(CraftingInput input) {
		ItemStack dust = washable(input);
		if (dust == null) {
			return ItemStack.EMPTY;
		}
		ItemStack out = new ItemStack(TrimsGaloreItems.TRIMMING_DUST);
		out.set(TrimsGaloreComponents.STYLE, dust.get(TrimsGaloreComponents.STYLE));
		return out;
	}

	@Override
	public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
		return remainders(input, null);
	}

	@Override
	public NonNullList<ItemStack> remainders(CraftingInput input, @Nullable Level level) {
		return washable(input) == null ? CraftingRecipe.defaultCraftingReminder(input)
			: MortarRecipe.withDamagedMortar(input, mortarSlot(input), level);
	}

	@Override
	public int mortarSlot(CraftingInput input, Level level) {
		return washable(input) == null ? -1 : mortarSlot(input);
	}

	@Override
	public RecipeSerializer<SpecialDustRecipe> getSerializer() {
		return SERIALIZER;
	}
}
