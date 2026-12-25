package io.github.mackle449.trimsgalore.forge.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.mackle449.trimsgalore.client.render.WornTrims;
import java.util.Optional;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.armortrim.ArmorTrim;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Why: vanilla draws only its NBT {@code Trim}, from an atlas of registry materials; there is no data or API route to
 * draw {@code trimsgalore:trim} on worn armor. One wrap of the trim lookup in {@code renderArmorPiece}, which sits
 * between the armor layers and the glint: for our trim it draws ({@link WornTrims}) and answers "no trim". The model is Forge's
 * local from {@code getArmorModelHook}, so modded armor models wear our trims too.
 */
@Mixin(HumanoidArmorLayer.class)
public class HumanoidArmorLayerMixin {
	@WrapOperation(method = "renderArmorPiece", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/item/armortrim/ArmorTrim;getTrim(Lnet/minecraft/core/RegistryAccess;"
			+ "Lnet/minecraft/world/item/ItemStack;)Ljava/util/Optional;"))
	private Optional<ArmorTrim> trimsgalore$drawTrim(RegistryAccess registries, ItemStack stack,
		Operation<Optional<ArmorTrim>> original, @Local(argsOnly = true) PoseStack poseStack,
		@Local(argsOnly = true) MultiBufferSource buffers, @Local(argsOnly = true) LivingEntity wearer,
		@Local(argsOnly = true) EquipmentSlot slot, @Local(argsOnly = true) int packedLight, @Local Model model) {
		WornTrims.Read worn = WornTrims.read(wearer, slot, stack);
		if (worn.trim() != null) {
			WornTrims.draw(worn.trim(), ((ArmorItem) stack.getItem()).getMaterial(), poseStack, buffers, packedLight, model,
				slot == EquipmentSlot.LEGS, wearer);
		} else if (!worn.hidden()) {
			return original.call(registries, stack);
		}
		return Optional.empty();
	}
}
