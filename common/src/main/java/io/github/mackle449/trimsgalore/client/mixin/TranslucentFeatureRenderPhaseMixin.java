package io.github.mackle449.trimsgalore.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import it.unimi.dsi.fastutil.ints.IntComparator;
import net.minecraft.client.renderer.feature.phase.TranslucentFeatureRenderPhase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 26.2 draws equally distant translucent submits in any order, so a trim's glow pass could land under its own overlay;
 * this adds 26.3's tie-break, submit order. A later {@code order()} can't do it: the trim layer's number is a local.
 */
@Mixin(TranslucentFeatureRenderPhase.class)
public class TranslucentFeatureRenderPhaseMixin {
	@WrapOperation(method = "sortIndices", at = @At(value = "INVOKE",
		target = "Lit/unimi/dsi/fastutil/ints/IntArrays;unstableSort([ILit/unimi/dsi/fastutil/ints/IntComparator;)V"))
	private void trimsgalore$keepSubmitOrder(int[] indices, IntComparator byDistance, Operation<Void> original) {
		original.call(indices, (IntComparator) (first, second) -> {
			int distance = byDistance.compare(first, second);
			return distance != 0 ? distance : Integer.compare(first, second);
		});
	}
}
