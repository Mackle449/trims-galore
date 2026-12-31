package io.github.mackle449.trimsgalore.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import java.util.List;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.armortrim.ArmorTrim;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Why: a dust trim's vanilla {@code Trim} tag names a stand-in material, so its vanilla lines must not show. Only
 * vanilla's own additions are skipped (not a cancel), so what other mods add after them (TrimsEffects) stays.
 */
@Mixin(ArmorTrim.class)
public class ArmorTrimTooltipMixin {
	@WrapOperation(method = "appendUpgradeHoverText", at = @At(value = "INVOKE", target = "Ljava/util/List;add(Ljava/lang/Object;)Z"))
	private static boolean trimsgalore$hideUnderDustTrim(List<Component> target, Object line, Operation<Boolean> original, ItemStack stack,
			RegistryAccess registries, List<Component> lines) {
		return !TrimsGaloreComponents.TRIM.has(stack) && original.call(target, line);
	}
}
