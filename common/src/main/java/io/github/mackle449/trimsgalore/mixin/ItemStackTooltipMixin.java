package io.github.mackle449.trimsgalore.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreTrim;
import java.util.List;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Why: our armor trim lines go where vanilla shows a trim (before the attributes); no API reaches that spot here. */
@Mixin(ItemStack.class)
public class ItemStackTooltipMixin {
	@WrapOperation(method = "getTooltipLines", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/item/armortrim/ArmorTrim;appendUpgradeHoverText(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/core/RegistryAccess;Ljava/util/List;)V"))
	private void trimsgalore$trimLines(ItemStack stack, RegistryAccess registries, List<Component> lines, Operation<Void> original,
			@Nullable Player player, TooltipFlag flag) {
		TrimsGaloreTrim ours = TrimsGaloreComponents.TRIM.get(stack);
		if (ours != null) {
			ours.addToTooltip(registries, lines::add, flag, stack);
		}
		original.call(stack, registries, lines);
	}
}
