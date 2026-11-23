package io.github.mackle449.trimsgalore.client.mortar;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.mackle449.trimsgalore.mortar.MortarBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Draws the bowl's items lying flat in a ring on the bowl floor (placeholder look). Grinding shows as the items
 * shrinking toward half size as the progress nears the last step.
 */
public class MortarRenderer implements BlockEntityRenderer<MortarBlockEntity, MortarRenderer.State> {
	private static final float FLOOR = 1.0F / 16.0F;
	private static final float RING = 2.2F / 16.0F;
	private static final float SCALE = 0.3F;

	private final ItemModelResolver itemModelResolver;

	public MortarRenderer(BlockEntityRendererProvider.Context context) {
		this.itemModelResolver = context.itemModelResolver();
	}

	public static class State extends BlockEntityRenderState {
		public List<ItemStackRenderState> items = List.of();
		/** 0 = not started, approaching 1 = the last step. */
		public float progress;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(MortarBlockEntity mortar, State state, float partialTick, Vec3 camera,
			ModelFeatureRenderer.CrumblingOverlay breakProgress) {
		BlockEntityRenderer.super.extractRenderState(mortar, state, partialTick, camera, breakProgress);
		int seed = (int) mortar.getBlockPos().asLong();
		List<ItemStackRenderState> items = new ArrayList<>();
		List<ItemStack> contents = mortar.contents();
		for (int i = 0; i < contents.size(); i++) {
			ItemStackRenderState item = new ItemStackRenderState();
			itemModelResolver.updateForTopItem(item, contents.get(i), ItemDisplayContext.FIXED, mortar.getLevel(), null, seed + i);
			items.add(item);
		}
		state.items = items;
		state.progress = mortar.steps() == 0 ? 0 : (float) mortar.progress() / mortar.steps();
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		int n = state.items.size();
		float scale = SCALE * (1.0F - 0.5F * state.progress);
		for (int i = 0; i < n; i++) {
			ItemStackRenderState item = state.items.get(i);
			if (item.isEmpty()) {
				continue;
			}
			pose.pushPose();
			pose.translate(0.5F, FLOOR + 0.01F + i * 0.004F, 0.5F); // a hair apart so stacked items don't z-fight
			pose.rotateDegrees(Axis.YP, i * 360.0F / Math.max(n, 1) + 20.0F);
			if (n > 1) {
				pose.translate(RING, 0.0F, 0.0F);
			}
			pose.rotateDegrees(Axis.XP, 90.0F);
			pose.scale(scale, scale, scale);
			item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();
		}
	}
}
