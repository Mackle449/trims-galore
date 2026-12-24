package io.github.mackle449.trimsgalore.fabric.mixin.client;

import io.github.mackle449.trimsgalore.platform.fabric.FabricClientEventHooks;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Why: Fabric API for 1.21.1 has no event before the world is drawn, and Voided's offscreen stars must be drawn there
 * (inside the world pass Iris won't run our shader). NeoForge uses {@code RenderFrameEvent.Pre}.
 */
@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
	@Inject(method = "render", at = @At("HEAD"))
	private void trimsgalore$frameStart(DeltaTracker delta, boolean renderLevel, CallbackInfo ci) {
		FabricClientEventHooks.frameStart();
	}
}
