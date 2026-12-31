package io.github.mackle449.trimsgalore.mixin;

import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Why: a dust trim's {@code minecraft:trim} names a stand-in material, so its vanilla lines must not show. A
 * tooltip-display component would stay on the item after a vanilla re-trim or grind and hide an ordinary trim's lines.
 */
@Mixin(ArmorTrim.class)
public class ArmorTrimTooltipMixin {
	@Inject(method = "addToTooltip", at = @At("HEAD"), cancellable = true)
	private void trimsgalore$hideUnderDustTrim(Item.TooltipContext context, Consumer<Component> consumer, TooltipFlag flag,
			DataComponentGetter components, CallbackInfo ci) {
		if (components.get(TrimsGaloreComponents.TRIM.get()) != null) {
			ci.cancel();
		}
	}
}
