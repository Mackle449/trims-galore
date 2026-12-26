package io.github.mackle449.trimsgalore.client.mixin;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import io.github.mackle449.trimsgalore.client.render.voided.VoidedRenderer;
import net.minecraft.client.renderer.CachedPerspectiveProjectionMatrixBuffer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Why: as {@link PerspectiveProjectionMixin}, for the hand's buffer, which builds its matrix only when the window or FOV
 * changes.
 */
@Mixin(CachedPerspectiveProjectionMatrixBuffer.class)
abstract class HudProjectionMixin {
	@Shadow
	@Final
	private GpuBufferSlice bufferSlice;

	@Inject(method = "createProjectionMatrix", at = @At("RETURN"))
	private void trimsgalore$remember(int width, int height, float fov, CallbackInfoReturnable<Matrix4f> cir) {
		VoidedRenderer.projectionWritten(bufferSlice, cir.getReturnValue());
	}
}
