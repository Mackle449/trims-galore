package io.github.mackle449.trimsgalore.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Why: a dust trim's {@code minecraft:trim} names a stand-in material, so its vanilla lines must not show. A
 * tooltip-display component would stay on the item after a vanilla re-trim or grind and hide an ordinary trim's lines.
 * Only vanilla's own three lines are skipped (not a cancel), so what other mods add after them (TrimsEffects) stays.
 */
@Mixin(ArmorTrim.class)
public class ArmorTrimTooltipMixin {
	@WrapWithCondition(method = "addToTooltip", at = @At(value = "INVOKE", target = "Ljava/util/function/Consumer;accept(Ljava/lang/Object;)V"))
	private boolean trimsgalore$hideUnderDustTrim(Consumer<Component> target, Object line, Item.TooltipContext context,
			Consumer<Component> consumer, TooltipFlag flag, DataComponentGetter components) {
		return components.get(TrimsGaloreComponents.TRIM.get()) == null;
	}
}
