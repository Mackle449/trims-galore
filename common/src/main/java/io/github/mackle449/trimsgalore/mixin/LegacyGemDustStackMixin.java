package io.github.mackle449.trimsgalore.mixin;

import io.github.mackle449.trimsgalore.trim.LegacyGemDust;
import net.minecraft.core.component.PatchedDataComponentMap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Why: a v0.1.0 gem dust is separate components on a stack in any container; no codec or event sees the stack as a whole. */
@Mixin(ItemStack.class)
abstract class LegacyGemDustStackMixin {
	@Inject(method = "<init>(Lnet/minecraft/world/level/ItemLike;ILnet/minecraft/core/component/PatchedDataComponentMap;)V", at = @At("TAIL"))
	private void trimsgalore$convertLegacyGemDust(ItemLike item, int count, PatchedDataComponentMap components, CallbackInfo ci) {
		LegacyGemDust.stack(item.asItem().builtInRegistryHolder(), components);
	}
}
