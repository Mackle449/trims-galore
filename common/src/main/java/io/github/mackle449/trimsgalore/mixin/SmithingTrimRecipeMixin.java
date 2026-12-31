package io.github.mackle449.trimsgalore.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.item.crafting.SmithingTrimRecipe;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Why: no data or API route removes a component from a vanilla recipe's result, and a lingering
 * {@code trimsgalore:trim} would keep winning in TrimResolver over the vanilla trim just applied.
 * Only touches non-empty results, and drops only our component.
 * <p>Also: vanilla's recipe never takes trimming dust. Another mod (AllTheTrims) may make every item a trim material,
 * and vanilla's recipe then sorts before ours; no data or API route excludes one item from it.
 */
@Mixin(SmithingTrimRecipe.class)
public class SmithingTrimRecipeMixin {
	@ModifyReturnValue(
		method = "assemble(Lnet/minecraft/world/item/crafting/SmithingRecipeInput;Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/ItemStack;",
		at = @At("RETURN"))
	private ItemStack trimsgalore$dropDustTrim(ItemStack result) {
		if (!result.isEmpty()) {
			result.remove(TrimsGaloreComponents.TRIM.get());
		}
		return result;
	}

	@ModifyReturnValue(
		method = "matches(Lnet/minecraft/world/item/crafting/SmithingRecipeInput;Lnet/minecraft/world/level/Level;)Z",
		at = @At("RETURN"))
	private boolean trimsgalore$leaveDustToUs(boolean matches, SmithingRecipeInput input, Level level) {
		return matches && !input.addition().is(TrimsGaloreItems.TRIMMING_DUST.get());
	}
}
