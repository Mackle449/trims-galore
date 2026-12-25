package io.github.mackle449.trimsgalore.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import java.util.Optional;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Does nothing, in place of the looks not ported to 1.20.1 yet, so those draw as the plain trim. The slice a method
 * names deletes it and restores the real call, as on 1.21.1.
 */
final class LaterLooks {
	private LaterLooks() {
	}

	/** C6a: {@code VoidedRenderer.isVoided}. */
	static boolean isVoided(Optional<Holder<TrimStyle>> style) {
		return false;
	}

	/** C6a: {@code VoidedRenderer.submitWorn} with {@code VoidedRenderer.settings}; true = the mesh was drawn. */
	static boolean submitVoided(MultiBufferSource buffers, Model model, PoseStack poseStack, TrimPalette palette,
		ResourceLocation base) {
		return false;
	}

	/** C6a: {@code ItemTrimLayers}' Voided branch ({@code VoidedRenderer.appendItemLayer}); true = the mesh was drawn. */
	static boolean appendVoidedItem(ItemStack stack, ItemDisplayContext context, PoseStack poseStack, MultiBufferSource buffers) {
		return false;
	}

	/** C6a: {@code VoidedPipeline.endTick}. */
	static void releaseRetired() {
	}

	/** C6a: {@code VoidedRenderer.clearCaches}. */
	static void reload() {
	}
}
