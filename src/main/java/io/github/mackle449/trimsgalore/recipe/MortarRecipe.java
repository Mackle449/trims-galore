package io.github.mackle449.trimsgalore.recipe;

import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** A recipe that uses the mortar: it stays in the grid with 1 damage per craft (Unbreaking applies on the server). */
public interface MortarRecipe {
	/** All mortar recipes, for the client's prediction (it has no recipe lookup for custom recipes). */
	List<MortarRecipe> ALL = List.of(new MortarBlendRecipe(), new StyleDustRecipe(), new GlowDustRecipe(), new SpecialDustRecipe());

	/** The mortar's grid slot if this recipe matches {@code input}, else -1. */
	int mortarSlot(CraftingInput input, Level level);

	/**
	 * The remainders with the mortar damaged by 1; Unbreaking rolls only on a {@link ServerLevel}. Any level (the
	 * client's too) supplies the registries the style recipe needs; null (the registry-less API) uses the last known.
	 */
	NonNullList<ItemStack> remainders(CraftingInput input, @Nullable Level level);

	/** A one-item copy with {@code amount} more damage; empty (broken) once it reaches max damage. */
	static ItemStack damaged(ItemStack mortar, int amount) {
		ItemStack copy = mortar.copyWithCount(1);
		int damage = copy.getDamageValue() + amount;
		if (damage >= copy.getMaxDamage()) {
			return ItemStack.EMPTY;
		}
		copy.setDamageValue(damage);
		return copy;
	}

	/** Default remainders with the mortar in {@code mortarSlot} damaged. */
	static NonNullList<ItemStack> withDamagedMortar(CraftingInput input, int mortarSlot, @Nullable Level level) {
		NonNullList<ItemStack> result = CraftingRecipe.defaultCraftingReminder(input);
		ItemStack mortar = input.getItem(mortarSlot);
		int amount = level instanceof ServerLevel server ? EnchantmentHelper.processDurabilityChange(server, mortar, 1) : 1;
		result.set(mortarSlot, damaged(mortar, amount));
		return result;
	}

	/**
	 * Called from the ResultSlot mixin, the only place that knows the level when remainders are placed: on the
	 * server this swaps in the Unbreaking-aware remainder when a mortar recipe is the one crafting; on the client it
	 * predicts the plain +1 damage so the mortar does not vanish until the server's slot update (which wins).
	 */
	static NonNullList<ItemStack> adjustRemainders(NonNullList<ItemStack> original, CraftingInput input, Level level) {
		if (level instanceof ServerLevel server) {
			var holder = server.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, server);
			if (holder.map(RecipeHolder::value).orElse(null) instanceof MortarRecipe recipe) {
				return recipe.remainders(input, server);
			}
			return original;
		}
		for (MortarRecipe recipe : ALL) {
			if (recipe.mortarSlot(input, level) >= 0) {
				return recipe.remainders(input, level);
			}
		}
		return original;
	}
}
