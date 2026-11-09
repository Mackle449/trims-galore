package io.github.mackle449.trimsgalore.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.mackle449.trimsgalore.recipe.MortarBlendRecipe;
import net.minecraft.core.NonNullList;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Why: {@code CraftingRecipe.getRemainingItems} has no level, so the recipe cannot roll Unbreaking
 * (needs a ServerLevel) and Fabric API has no hook for it; this is the one spot where remainders are placed
 * with the level in hand. It changes nothing unless the grid holds our mortar.
 */
@Mixin(ResultSlot.class)
public class ResultSlotMixin {
	@ModifyReturnValue(
		method = "getRemainingItems(Lnet/minecraft/world/item/crafting/CraftingInput;Lnet/minecraft/world/level/Level;)Lnet/minecraft/core/NonNullList;",
		at = @At("RETURN"))
	private NonNullList<ItemStack> trimsgalore$mortarRemainders(NonNullList<ItemStack> original, CraftingInput input, Level level) {
		return MortarBlendRecipe.adjustRemainders(original, input, level);
	}
}
