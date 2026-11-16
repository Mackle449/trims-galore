package io.github.mackle449.trimsgalore.recipe;

import com.mojang.serialization.MapCodec;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.trim.TrimStyleComponent;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Milk washes the color out: a milk bucket and exactly 1 colored dust whose style is {@code uncolored}-capable give
 * 1 uncolored dust of that style (only {@code trimsgalore:style}; glow stays). The empty bucket stays in the grid (vanilla
 * remainder). No mortar. Plain dust, uncolored dust and other styles do not match.
 */
public class UncoloredDustRecipe extends CustomRecipe {
	public static final MapCodec<UncoloredDustRecipe> MAP_CODEC = MapCodec.unit(UncoloredDustRecipe::new);
	public static final StreamCodec<RegistryFriendlyByteBuf, UncoloredDustRecipe> STREAM_CODEC =
		StreamCodec.unit(new UncoloredDustRecipe());
	public static final RecipeSerializer<UncoloredDustRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

	/** The dust if the grid is exactly a milk bucket and one washable dust, else null. */
	private static @Nullable ItemStack washable(CraftingInput input) {
		if (input.ingredientCount() != 2) {
			return null;
		}
		boolean milk = false;
		ItemStack dust = null;
		for (int i = 0; i < input.size(); i++) {
			ItemStack stack = input.getItem(i);
			if (stack.isEmpty()) {
				continue;
			}
			TrimStyleComponent style = stack.get(TrimsGaloreComponents.STYLE);
			if (stack.is(Items.MILK_BUCKET) && !milk) {
				milk = true;
			} else if (stack.is(TrimsGaloreItems.TRIMMING_DUST) && dust == null && style != null
				&& stack.get(TrimsGaloreComponents.DUST) != null && style.style().isPresent() && style.style().get().value().uncolored()) {
				dust = stack;
			} else {
				return null;
			}
		}
		return milk ? dust : null;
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
	public RecipeSerializer<UncoloredDustRecipe> getSerializer() {
		return SERIALIZER;
	}
}
