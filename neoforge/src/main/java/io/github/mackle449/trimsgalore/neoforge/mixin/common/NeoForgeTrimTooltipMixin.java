package io.github.mackle449.trimsgalore.neoforge.mixin.common;

import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Why: NeoForge 21.11 has no tooltip appender API, so our trim lines go in where vanilla shows a trim. */
@Mixin(ItemStack.class)
public class NeoForgeTrimTooltipMixin {
	@Inject(method = "addDetailsToTooltip", at = @At(value = "FIELD",
		target = "Lnet/minecraft/core/component/DataComponents;TRIM:Lnet/minecraft/core/component/DataComponentType;"))
	private void trimsgalore$trimLines(Item.TooltipContext context, TooltipDisplay display, Player player, TooltipFlag flag,
			Consumer<Component> consumer, CallbackInfo ci) {
		((ItemStack) (Object) this).addToTooltip(TrimsGaloreComponents.TRIM.get(), context, display, consumer, flag);
	}
}
