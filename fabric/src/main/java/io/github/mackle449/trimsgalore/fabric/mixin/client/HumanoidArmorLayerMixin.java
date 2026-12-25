package io.github.mackle449.trimsgalore.fabric.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.mackle449.trimsgalore.client.render.WornTrims;
import io.github.mackle449.trimsgalore.trim.ResolvedTrim;
import io.github.mackle449.trimsgalore.trim.TrimResolver;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.armortrim.ArmorTrim;
import net.minecraft.client.model.HumanoidModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Why: vanilla draws only {@code minecraft:trim}, from an atlas of registry materials; there is no data or API route to
 * draw {@code trimsgalore:trim} on worn armor. Two wraps in {@code renderArmorPiece}: the stack's trim lookup answers
 * with a stand-in so the trim call happens, and that call draws ours ({@link WornTrims}). Stacks without our component
 * never touch the shared ref, so they take the untouched vanilla path.
 */
@Mixin(HumanoidArmorLayer.class)
public class HumanoidArmorLayerMixin {
	private static final String PIECE = "renderArmorPiece(Lcom/mojang/blaze3d/vertex/PoseStack;"
		+ "Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/entity/LivingEntity;"
		+ "Lnet/minecraft/world/entity/EquipmentSlot;ILnet/minecraft/client/model/HumanoidModel;)V";

	@WrapOperation(method = PIECE, at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/item/ItemStack;get(Lnet/minecraft/core/component/DataComponentType;)Ljava/lang/Object;"))
	private Object trimsgalore$resolveTrim(ItemStack stack, DataComponentType<?> type, Operation<Object> original,
		@Share("trimsgalore$resolved") LocalRef<ResolvedTrim> resolved) {
		ResolvedTrim trim = type == DataComponents.TRIM ? WornTrims.of(stack) : null;
		if (trim == null) {
			if (type == DataComponents.TRIM && TrimResolver.hidden(stack)) {
				return null;
			}
			return original.call(stack, type);
		}
		resolved.set(trim);
		return WornTrims.SENTINEL;
	}

	@WrapOperation(method = PIECE, at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/entity/layers/HumanoidArmorLayer;renderTrim(Lnet/minecraft/core/Holder;"
			+ "Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I"
			+ "Lnet/minecraft/world/item/armortrim/ArmorTrim;Lnet/minecraft/client/model/HumanoidModel;Z)V"))
	private void trimsgalore$drawTrim(HumanoidArmorLayer<?, ?, ?> layer, Holder<ArmorMaterial> armor, PoseStack poseStack,
		MultiBufferSource buffers, int packedLight, ArmorTrim vanilla, HumanoidModel<?> model, boolean leggings,
		Operation<Void> original, @Share("trimsgalore$resolved") LocalRef<ResolvedTrim> resolved,
		@Local(argsOnly = true) LivingEntity wearer) {
		ResolvedTrim trim = resolved.get();
		if (trim == null) {
			original.call(layer, armor, poseStack, buffers, packedLight, vanilla, model, leggings);
			return;
		}
		WornTrims.draw(trim, armor, poseStack, buffers, packedLight, model, leggings, wearer);
	}
}
