package io.github.mackle449.trimsgalore.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.mackle449.trimsgalore.trim.TrimTooltips;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Why: our armor trim lines go where vanilla shows a trim (before the attributes); no API reaches that spot here. */
@Mixin(ItemStack.class)
public class ItemStackTooltipMixin {
	@WrapOperation(method = "getTooltipLines", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/item/ItemStack;addToTooltip(Lnet/minecraft/core/component/DataComponentType;Lnet/minecraft/world/item/Item$TooltipContext;Ljava/util/function/Consumer;Lnet/minecraft/world/item/TooltipFlag;)V"))
	private <T extends TooltipProvider> void trimsgalore$trimLines(ItemStack stack, DataComponentType<T> type, Item.TooltipContext context,
			Consumer<Component> consumer, TooltipFlag flag, Operation<Void> original) {
		if (!TrimTooltips.trim(stack, type, context, consumer, flag)) {
			original.call(stack, type, context, consumer, flag);
		}
	}
}
