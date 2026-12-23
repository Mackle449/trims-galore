package io.github.mackle449.trimsgalore.client.mortar;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.mortar.MortarBlockEntity;
import io.github.mackle449.trimsgalore.platform.ClientServices;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Draws the mortar's pestle (an extra block model, so it can turn) and the bowl's items: upright (vanilla extruded
 * thickness, FIXED), quarter size, standing on the floor as spokes. Grind progress sinks them into the floor in whole
 * pixels; their baked quads are cropped at the floor ({@link FloorCrop}) so nothing is drawn below the base. A
 * model with no quads (special-rendered) is drawn unsunk instead. Pestle and
 * items share one spin about the bowl's center ({@link MortarSpin}, kept per block entity, client only).
 */
public class MortarRenderer implements BlockEntityRenderer<MortarBlockEntity> {
	private static boolean warnedNoPestle;
	private static final ResourceLocation PESTLE_ID = TrimsGalore.id("block/mortar_pestle");
	private static final Supplier<BakedModel> PESTLE = ClientServices.RENDER.registerExtraBlockModel(PESTLE_ID);
	private static final float PX = 1.0F / 16.0F;
	private static final float FLOOR = PX;
	private static final float OUT = 2 * PX;
	private static final float SIZE = 0.25F;

	private static final Map<MortarBlockEntity, MortarSpin> SPINS = new WeakHashMap<>();

	private final ItemRenderer itemRenderer;
	private final BlockRenderDispatcher blockRenderer;

	public MortarRenderer(BlockEntityRendererProvider.Context context) {
		this.itemRenderer = context.getItemRenderer();
		this.blockRenderer = context.getBlockRenderDispatcher();
	}

	/** Loads this class so the pestle model registers during client init; nothing may load it earlier. */
	public static void init() {
	}

	@Override
	public void render(MortarBlockEntity mortar, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
		int seed = (int) mortar.getBlockPos().asLong();
		int steps = mortar.steps();
		int sink = FloorCrop.sink(mortar.progress(), steps);
		List<ItemStack> contents = mortar.contents();

		BakedModel pestle = PESTLE.get();
		if (pestle == null && !warnedNoPestle) {
			warnedNoPestle = true;
			TrimsGalore.LOGGER.warn("Mortar pestle model {} did not resolve; drawing no pestle", PESTLE_ID);
		}

		MortarSpin spin = SPINS.computeIfAbsent(mortar, m -> new MortarSpin());
		spin.observe(mortar.progress(), steps, contents.size());
		double ticks = (mortar.getLevel() == null ? 0 : mortar.getLevel().getGameTime()) + partialTick;

		pose.pushPose();
		pose.translate(0.5F, 0.0F, 0.5F);
		pose.mulPose(Axis.YP.rotationDegrees((float) Math.toDegrees(spin.angleAt(ticks / 20.0))));
		if (pestle != null) {
			pose.pushPose();
			pose.translate(-0.5F, 0.0F, -0.5F);
			// The chunk cutout shader, as 26.3's moving-block type: no directional shading.
			blockRenderer.getModelRenderer().renderModel(pose.last(), buffers.getBuffer(RenderType.cutout()), null, pestle,
				1.0F, 1.0F, 1.0F, light, OverlayTexture.NO_OVERLAY);
			pose.popPose();
		}
		int n = contents.size();
		for (int i = 0; i < n; i++) {
			ItemStack stack = contents.get(i);
			BakedModel model = itemRenderer.getModel(stack, mortar.getLevel(), null, seed + i);
			// Whole pixels this item has sunk into the floor (0..3; 0 for a model that can't be cropped).
			int sunk = 0;
			if (sink > 0) {
				FloorCrop.Cropped cropped = FloorCrop.crop(model, sink).orElse(null);
				if (cropped != null) {
					model = cropped;
					sunk = sink;
				}
			}
			pose.pushPose();
			pose.translate(0.0F, FLOOR + SIZE / 2.0F - sunk * PX, 0.0F);
			pose.mulPose(Axis.YP.rotationDegrees(i * 360.0F / n + 20.0F));
			if (n > 1) {
				pose.translate(OUT, 0.0F, 0.0F);
			}
			pose.scale(SIZE, SIZE, SIZE);
			itemRenderer.render(stack, ItemDisplayContext.FIXED, false, pose, buffers, light, OverlayTexture.NO_OVERLAY, model);
			pose.popPose();
		}
		pose.popPose();
	}
}
