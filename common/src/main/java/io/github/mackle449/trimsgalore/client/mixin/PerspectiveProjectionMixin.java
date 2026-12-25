package io.github.mackle449.trimsgalore.client.mixin;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import io.github.mackle449.trimsgalore.client.render.voided.VoidedRenderer;
import net.minecraft.client.renderer.PerspectiveProjectionMatrixBuffer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Why: the pass's projection exists on the CPU only while it is uploaded ({@code RenderSystem} keeps the GPU slice), and
 * Voided under a shader pack needs it for the screen position. This is the world's; {@link HudProjectionMixin} the hand's.
 */
@Mixin(PerspectiveProjectionMatrixBuffer.class)
abstract class PerspectiveProjectionMixin {
	@Shadow
	@Final
	private GpuBufferSlice bufferSlice;

	@Inject(method = "getBuffer", at = @At("HEAD"))
	private void trimsgalore$remember(Matrix4f matrix, CallbackInfoReturnable<GpuBufferSlice> cir) {
		VoidedRenderer.projectionWritten(bufferSlice, matrix);
	}
}
