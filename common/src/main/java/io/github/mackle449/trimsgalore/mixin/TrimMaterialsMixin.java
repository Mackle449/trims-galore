package io.github.mackle449.trimsgalore.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.mackle449.trimsgalore.recipe.DustTrimRecipe;
import io.github.mackle449.trimsgalore.trim.CoalMaterial;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.armortrim.TrimMaterial;
import net.minecraft.world.item.armortrim.TrimMaterials;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Why: a 1.21.1 trim material names one ingredient item, so no data route lets charcoal also give coal. */
@Mixin(TrimMaterials.class)
public class TrimMaterialsMixin {
	@ModifyReturnValue(method = "getFromIngredient", at = @At("RETURN"))
	private static Optional<Holder.Reference<TrimMaterial>> trimsgalore$charcoal(
			Optional<Holder.Reference<TrimMaterial>> original, HolderLookup.Provider registries, ItemStack stack) {
		if (original.isPresent() && original.get().is(DustTrimRecipe.STAND_IN)) {
			return Optional.empty(); // the stand-in's ingredient only satisfies the codec: it never trims
		}
		return original.isEmpty() && stack.is(Items.CHARCOAL)
			? registries.lookupOrThrow(Registries.TRIM_MATERIAL).get(CoalMaterial.KEY)
			: original;
	}
}
