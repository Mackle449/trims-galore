package io.github.mackle449.trimsgalore.mixin;

import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import java.util.List;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.armortrim.ArmorTrim;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Why: a dust trim's vanilla {@code Trim} tag names a stand-in material, so its vanilla lines must not show. */
@Mixin(ArmorTrim.class)
public class ArmorTrimTooltipMixin {
	@Inject(method = "appendUpgradeHoverText", at = @At("HEAD"), cancellable = true)
	private static void trimsgalore$hideUnderDustTrim(ItemStack stack, RegistryAccess registries, List<Component> lines, CallbackInfo ci) {
		if (TrimsGaloreComponents.TRIM.has(stack)) {
			ci.cancel();
		}
	}
}
