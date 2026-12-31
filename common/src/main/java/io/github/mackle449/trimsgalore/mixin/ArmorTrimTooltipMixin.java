package io.github.mackle449.trimsgalore.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import io.github.mackle449.trimsgalore.trim.TrimTooltips;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.armortrim.ArmorTrim;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Why: under our trim {@code minecraft:trim} names a stand-in material, so vanilla's three lines must not show while
 * what other mods add after them (TrimsEffects) stays. See {@code ItemStackTooltipMixin}.
 */
@Mixin(ArmorTrim.class)
public class ArmorTrimTooltipMixin {
	@WrapWithCondition(method = "addToTooltip", at = @At(value = "INVOKE", target = "Ljava/util/function/Consumer;accept(Ljava/lang/Object;)V"))
	private boolean trimsgalore$hideUnderDustTrim(Consumer<Component> target, Object line, Item.TooltipContext context,
			Consumer<Component> consumer, TooltipFlag flag) {
		return !(consumer instanceof TrimTooltips.VanillaHidden);
	}
}
