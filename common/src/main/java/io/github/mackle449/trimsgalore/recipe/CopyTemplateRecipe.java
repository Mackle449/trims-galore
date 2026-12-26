package io.github.mackle449.trimsgalore.recipe;

import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.core.HolderLookup;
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
 * Copies a written or blank trim template: exactly vanilla's template duplication layout,
 * <pre>
 * D T D
 * D C D     D diamond, C crying obsidian (or obsidian, per the config), T a written template (with a design) or a blank template
 * D D D
 * </pre>
 * gives 2 of T; a written copy keeps {@code trimsgalore:design} (a custom recipe because a data recipe can't copy
 * a component). Everything in the grid is used up, so a copy nets one more template.
 */
public class CopyTemplateRecipe extends CustomRecipe {
	// One instance: StreamCodec.unit refuses any other when recipes are synced (NeoForge with JEI).
	private static final CopyTemplateRecipe INSTANCE = new CopyTemplateRecipe();
	private CopyTemplateRecipe() {
		super(CraftingBookCategory.MISC);
	}

	public static final MapCodec<CopyTemplateRecipe> MAP_CODEC = MapCodec.unit(INSTANCE);
	public static final StreamCodec<RegistryFriendlyByteBuf, CopyTemplateRecipe> STREAM_CODEC =
		StreamCodec.unit(INSTANCE);
	public static final RecipeSerializer<CopyTemplateRecipe> SERIALIZER = new TrimsGaloreRecipes.Serializer<>(MAP_CODEC, STREAM_CODEC);

	public static final int TEMPLATE_SLOT = 1;
	public static final int OBSIDIAN_SLOT = 4;

	private static boolean isCopyable(ItemStack stack) {
		return stack.is(TrimsGaloreItems.BLANK_TRIM_TEMPLATE.get())
			|| stack.is(TrimsGaloreItems.WRITTEN_TRIM_TEMPLATE.get()) && stack.has(TrimsGaloreComponents.DESIGN.get())
				&& io.github.mackle449.trimsgalore.config.TrimsGaloreConfig.allowDrawnTrims();
	}

	@Override
	public boolean matches(CraftingInput input, Level level) {
		if (input.width() != 3 || input.height() != 3) {
			return false;
		}
		for (int i = 0; i < 9; i++) {
			ItemStack stack = input.getItem(i);
			boolean ok = switch (i) {
				case TEMPLATE_SLOT -> isCopyable(stack);
				case OBSIDIAN_SLOT -> stack.is(io.github.mackle449.trimsgalore.config.TrimsGaloreConfig.obsidianItem());
				default -> stack.is(Items.DIAMOND);
			};
			if (!ok) {
				return false;
			}
		}
		return true;
	}

	@Override
	public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
		return input.getItem(TEMPLATE_SLOT).copyWithCount(2);
	}

	@Override
	public boolean canCraftInDimensions(int width, int height) {
		return width >= 3 && height >= 3;
	}

	@Override
	public RecipeSerializer<?> getSerializer() {
		return SERIALIZER;
	}
}
