package io.github.mackle449.trimsgalore.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.client.render.ArmorTrimTextures;
import io.github.mackle449.trimsgalore.client.render.BlendPaletteResolver;
import io.github.mackle449.trimsgalore.client.render.CustomTrimTextures;
import io.github.mackle449.trimsgalore.trim.ResolvedTrim;
import io.github.mackle449.trimsgalore.trim.TrimResolver;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.client.resources.palette.PalettedTextureManager;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Why: vanilla reads only {@code minecraft:trim} and builds trim textures from a registry material; there is no
 * data or API route to render {@code trimsgalore:trim} (custom palettes) on worn armor, so two minimal
 * MixinExtras wraps in {@code renderLayers} substitute our resolved trim. Stacks without our component never
 * touch the shared ref, so they take the untouched vanilla path.
 */
@Mixin(EquipmentLayerRenderer.class)
public class EquipmentLayerRendererMixin {
	private static final String RENDER_LAYERS = "renderLayers(Lnet/minecraft/client/resources/model/EquipmentClientInfo$LayerType;"
		+ "Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;"
		+ "Lnet/minecraft/world/item/ItemStack;Lcom/mojang/blaze3d/vertex/PoseStack;"
		+ "Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/resources/Identifier;II)V";

	/** Palette id on the synthetic material; never looked up because the texture wrap below bypasses vanilla. */
	private static final TrimMaterial SENTINEL_MATERIAL =
		new TrimMaterial(TrimsGalore.id("custom"), Component.empty());

	private static boolean loggedFallback;

	@WrapOperation(
		method = RENDER_LAYERS,
		at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/item/ItemStack;get(Lnet/minecraft/core/component/DataComponentType;)Ljava/lang/Object;"))
	private Object trimsgalore$resolveTrim(
		ItemStack stack, DataComponentType<?> type, Operation<Object> original,
		@Share("trimsgalore$resolved") LocalRef<ResolvedTrim> resolved
	) {
		if (type == DataComponents.TRIM && stack.has(TrimsGaloreComponents.TRIM)) {
			ResolvedTrim trim = TrimResolver.resolve(stack).orElse(null);
			if (trim != null) {
				resolved.set(trim);
				return new ArmorTrim(Holder.direct(SENTINEL_MATERIAL), trim.pattern());
			}
		}
		return original.call(stack, type);
	}

	@WrapOperation(
		method = RENDER_LAYERS,
		at = @At(value = "INVOKE", ordinal = 1,
			target = "Ljava/util/function/Function;apply(Ljava/lang/Object;)Ljava/lang/Object;"))
	private Object trimsgalore$customTrimTexture(
		Function<Object, Object> lookup, Object key, Operation<Object> original,
		@Share("trimsgalore$resolved") LocalRef<ResolvedTrim> resolved,
		@Local(argsOnly = true) EquipmentClientInfo.LayerType layerType,
		@Local(argsOnly = true) ResourceKey<EquipmentAsset> assetKey
	) {
		ResolvedTrim trim = resolved.get();
		if (trim == null) {
			return original.call(lookup, key);
		}
		Minecraft minecraft = Minecraft.getInstance();
		PalettedTextureManager palettes = minecraft.getPalettedTextureManager();
		var base = ArmorTrimTextures.baseTexture(trim.pattern().value().assetId(), layerType.trimAssetPrefix());
		return ArmorTrimTextures.select(
			trim.palette(),
			paletteId -> palettes.getOrPrepare(base, paletteId),
			colors -> CustomTrimTextures.cache().getOrBuild(minecraft.getResourceManager(), base, colors),
			composition -> BlendPaletteResolver.resolve(composition, Optional.of(assetKey.identifier())),
			() -> {
				if (!loggedFallback) {
					loggedFallback = true;
					TrimsGalore.LOGGER.debug("Custom trim texture for {} unavailable; using vanilla trim_base palette", base);
				}
				return palettes.getOrPrepare(base, ArmorTrimTextures.BASE_PALETTE);
			});
	}
}
