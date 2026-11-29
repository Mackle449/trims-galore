package io.github.mackle449.trimsgalore.client.render;

import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.client.mixin.RenderTypeAccessor;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.LayeringTransform;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.UvMapping;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;

/**
 * Glow under a shader pack. Packs light entities themselves, so the glow flag's full-bright lightmap barely blooms
 * (Complementary even caps entity block light). While a pack is in use, a glowing worn trim is drawn a second time:
 * the same texture, additively, through the pack's {@code gbuffers_spidereyes} program, so its pixels get brighter and
 * the pack's bloom turns that into a halo.
 *
 * <p>Vanilla's own {@code eyes} type can't do this: it blends translucently, and Complementary writes the eyes program
 * unlit and darkened, so it would replace the trim with a dimmer one. Hence our pipeline: vanilla's eyes pipeline with
 * additive blending (source scaled by alpha, so the vertex alpha {@link #STRENGTH} sets how much is added), handed to
 * Iris ({@link IrisCompat#assignEmissiveEntities}).
 *
 * <p>Without a pack in use nothing here draws: additive blending would change the vanilla look. Render thread only.
 */
public final class ShaderGlow {
	/** How much of the trim's own color the pass adds, 0..1: the one strength knob. */
	public static final float STRENGTH = 0.35f;

	private static volatile Float strengthOverride;
	private static long submitted;

	private ShaderGlow() {
	}

	/** Whether a worn trim layer takes the emissive pass. */
	static boolean draws(IrisCompat.State iris, boolean trimGlows, boolean guiPreview, boolean shadowPass) {
		// GUI entity previews aren't drawn by the pack (no bloom there), and the shadow map needs only the trim itself.
		return trimGlows && iris == IrisCompat.State.PACK && !guiPreview && !shadowPass;
	}

	/**
	 * Submits the pass for a glowing worn trim, after the trim's own submit and with the same model, state, pose and
	 * texture; does nothing unless {@link #draws}.
	 */
	@SuppressWarnings({"unchecked", "rawtypes"})
	public static void submitWorn(OrderedSubmitNodeCollector collector, Model model, Object state, PoseStack poseStack,
		Identifier texture, UvMapping uvMapping) {
		IrisCompat.State iris = IrisCompat.state();
		if (iris != IrisCompat.State.PACK) {
			return;
		}
		boolean gui = RenderSystem.getProjectionType() == ProjectionType.ORTHOGRAPHIC;
		float strength = strength();
		if (!draws(iris, true, gui, IrisCompat.renderingShadowPass()) || strength <= 0f || !Pipeline.ASSIGNED) {
			return;
		}
		submitted++;
		collector.submitModel(model, state, poseStack, Pipeline.type(texture), StyleRenderer.FULL_BRIGHT,
			OverlayTexture.NO_OVERLAY, ARGB.color(Math.round(Math.min(strength, 1f) * 255), 0xFFFFFF), uvMapping, 0);
	}

	private static float strength() {
		Float override = strengthOverride;
		return override != null ? override : STRENGTH;
	}

	/** Test-only: another strength (0 = no pass); null = {@link #STRENGTH}. */
	public static void overrideStrength(Float strength) {
		strengthOverride = strength;
	}

	/** Test-only: how many passes have been submitted. */
	public static long submitted() {
		return submitted;
	}

	/** Built and assigned on first use, so only a game with a shader pack in use ever creates it. */
	private static final class Pipeline {
		private static final RenderPipeline PIPELINE = additive(RenderPipelines.EYES);
		private static final boolean ASSIGNED = IrisCompat.assignEmissiveEntities(PIPELINE);
		/** One type per trim texture: vanilla's atlas and our bounded pool of runtime textures. */
		private static final Map<Identifier, RenderType> TYPES = new HashMap<>();
		/** Strength 2 (armor and trim use 1), so the pass never loses the depth test to the trim it brightens. */
		private static final LayeringTransform LAYERING = new LayeringTransform("trimsgalore_shader_glow_layering",
			matrix -> RenderSystem.getProjectionType().applyLayeringTransform(matrix, 2f));

		static RenderType type(Identifier texture) {
			return TYPES.computeIfAbsent(texture, id -> RenderTypeAccessor.trimsgalore$create("trimsgalore_shader_glow",
				RenderSetup.builder(PIPELINE)
					.withTexture("Sampler0", id)
					.setLayeringTransform(LAYERING)
					.sortOnUpload()
					.createRenderSetup()));
		}

		/** {@code eyes} with its translucent blend swapped for alpha-scaled additive. */
		private static RenderPipeline additive(RenderPipeline eyes) {
			RenderPipeline.Builder builder = RenderPipeline.builder()
				.withLocation(TrimsGalore.id("pipeline/shader_glow"))
				.withVertexShader(eyes.getShaders().get(ShaderType.VERTEX))
				.withFragmentShader(eyes.getShaders().get(ShaderType.FRAGMENT))
				.withVertexBinding(0, eyes.getVertexFormatBinding(0))
				.withPrimitiveTopology(eyes.getPrimitiveTopology())
				.withPolygonMode(eyes.getPolygonMode())
				.withCull(eyes.isCull())
				.withDepthStencilState(eyes.getDepthStencilState())
				.withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING));
			eyes.getBindGroupLayouts().forEach(builder::withBindGroupLayout);
			eyes.getShaderDefines().flags().forEach(builder::withShaderDefine);
			return builder.build();
		}
	}
}
