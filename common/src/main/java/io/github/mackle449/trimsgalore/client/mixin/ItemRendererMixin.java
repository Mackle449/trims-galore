package io.github.mackle449.trimsgalore.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.mackle449.trimsgalore.client.render.ItemTrimLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Why a mixin: 1.20.1 draws an item model's quads in its own render types, so our trim layer and dust icon, which have
 * their own textures, need their own draw with the item's pose (GUI, hand, ground and frames). Forge loops passes and
 * types around {@code renderModelLists}: the {@code popPose} hook comes after them, so the layer is drawn once.
 */
@Mixin(ItemRenderer.class)
abstract class ItemRendererMixin {
	@WrapOperation(method = "render", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/entity/ItemRenderer;renderModelLists(Lnet/minecraft/client/resources/model/BakedModel;Lnet/minecraft/world/item/ItemStack;IILcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;)V"))
	private void trimsgalore$skipReplacedBase(ItemRenderer renderer, BakedModel model, ItemStack stack, int light, int overlay,
			PoseStack pose, VertexConsumer consumer, Operation<Void> original) {
		if (!ItemTrimLayers.replacesBase(stack)) {
			original.call(renderer, model, stack, light, overlay, pose, consumer);
		}
	}

	@Inject(method = "render", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;popPose()V"))
	private void trimsgalore$drawLayer(ItemStack stack, ItemDisplayContext context, boolean leftHand, PoseStack pose,
			MultiBufferSource buffers, int light, int overlay, BakedModel model, CallbackInfo ci) {
		ItemTrimLayers.draw(stack, context, pose, buffers, light, overlay, model);
	}
}
