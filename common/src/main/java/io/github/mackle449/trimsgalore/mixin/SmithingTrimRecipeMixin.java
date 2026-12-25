package io.github.mackle449.trimsgalore.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.SmithingTrimRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Why: no data or API route removes a component from a vanilla recipe's result, and a lingering
 * {@code trimsgalore:trim} would keep winning in TrimResolver over the vanilla trim just applied.
 * Only touches non-empty results, and drops only our component.
 */
@Mixin(SmithingTrimRecipe.class)
public class SmithingTrimRecipeMixin {
	@ModifyReturnValue(
		method = "assemble(Lnet/minecraft/world/Container;Lnet/minecraft/core/RegistryAccess;)Lnet/minecraft/world/item/ItemStack;",
		at = @At("RETURN"))
	private ItemStack trimsgalore$dropDustTrim(ItemStack result) {
		if (!result.isEmpty()) {
			TrimsGaloreComponents.TRIM.remove(result);
		}
		return result;
	}
}
