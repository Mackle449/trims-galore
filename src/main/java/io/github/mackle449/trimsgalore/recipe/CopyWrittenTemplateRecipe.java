package io.github.mackle449.trimsgalore.recipe;

import com.mojang.serialization.MapCodec;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * Copies a written trim template: exactly vanilla's template duplication layout,
 * <pre>
 * D T D
 * D B D     D diamond, T written template, B blank template (in the material block's place)
 * D D D
 * </pre>
 * gives 2 written templates with the same {@code trimsgalore:design} (a custom recipe because a data recipe can't
 * copy a component). The written template, blank and diamonds are all used up, so a copy nets one more template.
 */
public class CopyWrittenTemplateRecipe extends CustomRecipe {
	public static final MapCodec<CopyWrittenTemplateRecipe> MAP_CODEC = MapCodec.unit(CopyWrittenTemplateRecipe::new);
	public static final StreamCodec<RegistryFriendlyByteBuf, CopyWrittenTemplateRecipe> STREAM_CODEC =
		StreamCodec.unit(new CopyWrittenTemplateRecipe());
	public static final RecipeSerializer<CopyWrittenTemplateRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

	private static final int WRITTEN_SLOT = 1;
	private static final int BLANK_SLOT = 4;

	@Override
	public boolean matches(CraftingInput input, Level level) {
		if (input.width() != 3 || input.height() != 3) {
			return false;
		}
		for (int i = 0; i < 9; i++) {
			ItemStack stack = input.getItem(i);
			boolean ok = switch (i) {
				case WRITTEN_SLOT -> stack.is(TrimsGaloreItems.WRITTEN_TRIM_TEMPLATE) && stack.has(TrimsGaloreComponents.DESIGN);
				case BLANK_SLOT -> stack.is(TrimsGaloreItems.BLANK_TRIM_TEMPLATE);
				default -> stack.is(Items.DIAMOND);
			};
			if (!ok) {
				return false;
			}
		}
		return true;
	}

	@Override
	public ItemStack assemble(CraftingInput input) {
		return input.getItem(WRITTEN_SLOT).copyWithCount(2);
	}

	@Override
	public RecipeSerializer<CopyWrittenTemplateRecipe> getSerializer() {
		return SERIALIZER;
	}
}
