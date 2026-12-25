package io.github.mackle449.trimsgalore.client.render.voided;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.client.render.IrisCompat;
import io.github.mackle449.trimsgalore.client.render.PixelImage;
import io.github.mackle449.trimsgalore.client.render.StyleRenderer;
import io.github.mackle449.trimsgalore.client.render.TrimOverlays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Voided in the world under a shader pack, where Iris won't run our shader: the same texel mesh in the entity vertex
 * format, textured with the stars our real shader drew offscreen this frame ({@link VoidedStarTargets}, one target per
 * look) at the place that shader would sample (the screen position, or for the armor anchor the piece's own coordinates
 * in the anchored domain; the star scale is the offscreen pass's business).
 *
 * <p>1.21.1's Iris picks the pack's program by the vanilla shader a render type asks for, so the passes are render types
 * over vanilla's shaders. Iris draws those marked opaque first (the underlays, {@link IrisCompat#asOpaque}) and the color
 * pass, transparent, after them; material before clear follows the order asked for: always ask for material, clear,
 * color, in that order, in one go.
 *
 * <p>The mesh draws three times, so the pack treats its pixels as a flat void with nothing of the armor left in them.
 * First the {@link Underlay} passes, each nearer than the one before and than the armor (so it also keeps the armor's
 * color and surface data out):
 * <ol>
 *   <li>{@link Underlay#MATERIAL}: the pack's textured program, only for the surface data it writes (Complementary: no
 *   reflections, no ambient occlusion, no temporal blur, no light shafts);</li>
 *   <li>{@link Underlay#CLEAR}: the pack's armor glint program in black, which writes unlit color alone: it replaces the
 *   first pass's lit color with black.</li>
 * </ol>
 * Then the color pass, nearest: vanilla's {@code eyes} handed to Iris as emissive entities, which writes color alone,
 * unlit, the same on every face. Iris always adds that program's color to what is there (its own blend for it, whatever
 * the pipeline says), hence the black underneath.
 * Render thread only.
 */
final class VoidedProjected {
	/**
	 * View-offset layering strengths. Each pass is nearer than the one before so it always wins the depth test against it
	 * (two programs need not agree to the last bit), and all are nearer than the armor or item layer below. The
	 * first-person pass has its own, wider pair: there the item's clear pass at 1.5 loses the depth test (S1).
	 */
	private static final float WORN_COLOR_LAYERING = 3f, ITEM_COLOR_LAYERING = 2f, HAND_COLOR_LAYERING = 10f;
	private static final ResourceLocation BLACK_TEXTURE = TrimsGalore.id("voided_black");

	/** What is being drawn; each takes its own layering. */
	enum Draw {
		WORN, ITEM, HAND
	}

	/** A pass under the color pass, in the order to draw them. */
	enum Underlay {
		/** Writes the pack's surface data: the position-texture shader (Iris {@code TEXTURED}). */
		MATERIAL(GameRenderer::getPositionTexShader, 2f, 1f, 1f),
		/** Writes black over the color: the armor glint shader (Iris {@code GLINT}, the pack's armor glint program). */
		CLEAR(GameRenderer::getRendertypeArmorEntityGlintShader, 2.5f, 1.5f, 8f);

		private final Supplier<ShaderInstance> shader;
		private final float worn;
		private final float item;
		private final float hand;

		Underlay(Supplier<ShaderInstance> shader, float worn, float item, float hand) {
			this.shader = shader;
			this.worn = worn;
			this.item = item;
			this.hand = hand;
		}
	}

	/** Color pass render types by star texture and whether it is anchored (an id changes looks; the sampler follows). */
	private record TypeKey(ResourceLocation texture, boolean anchored, Draw draw) {
	}

	private static final Map<TypeKey, RenderType> TYPES = new HashMap<>();
	private static final Map<Draw, Map<Underlay, RenderType>> UNDERLAYS = new EnumMap<>(Draw.class);
	private static boolean blackRegistered;

	private VoidedProjected() {
	}

	/** Whether this route can draw: the offscreen star pass's shader can be built. */
	static boolean available() {
		return VoidedStarTargets.available();
	}

	/**
	 * The color pass's render type for {@code colors} (a full Voided color array). Screen stars: the target's
	 * texels are the screen's pixels, so nearest; anchored stars: linear (the target repeats outside the domain).
	 */
	static RenderType colorType(float[] colors, Draw draw) {
		TypeKey key = new TypeKey(VoidedStarTargets.texture(colors), anchored(colors), draw);
		return TYPES.computeIfAbsent(key, k -> TrimOverlays.layered("trimsgalore_voided_projected",
			DefaultVertexFormat.NEW_ENTITY, RenderType.eyes(k.texture()), false, switch (draw) {
				case WORN -> WORN_COLOR_LAYERING;
				case ITEM -> ITEM_COLOR_LAYERING;
				case HAND -> HAND_COLOR_LAYERING;
			}, () -> {
				Minecraft.getInstance().getTextureManager().getTexture(k.texture()).setFilter(k.anchored(), false);
				RenderSystem.depthMask(true);
			}));
	}

	/** An underlay pass's render type. */
	static RenderType underlayType(Underlay pass, Draw draw) {
		return UNDERLAYS.computeIfAbsent(draw, d -> new EnumMap<>(Underlay.class)).computeIfAbsent(pass,
			p -> IrisCompat.asOpaque(TrimOverlays.layered("trimsgalore_voided_underlay", DefaultVertexFormat.POSITION_TEX,
				RenderType.endPortal(), false, switch (draw) {
					case WORN -> p.worn;
					case ITEM -> p.item;
					case HAND -> p.hand;
				}, () -> {
					RenderSystem.setShader(p.shader);
					RenderSystem.setShaderTexture(0, black());
				})));
	}

	/** A 1x1 opaque black texture: the underlays', and a look's stars before its first pass (additive black = nothing). */
	static ResourceLocation black() {
		if (!blackRegistered) {
			NativeImage black = new NativeImage(1, 1, false);
			black.setPixelRGBA(0, 0, PixelImage.abgrToArgb(0xFF000000));
			Minecraft.getInstance().getTextureManager().register(BLACK_TEXTURE, new DynamicTexture(black));
			blackRegistered = true;
		}
		return BLACK_TEXTURE;
	}

	/** Emits a quad mesh for an underlay pass: positions as {@code mesh * scale}, on the black texture. */
	static void emitUnderlay(PoseStack.Pose pose, VertexConsumer consumer, float[] mesh, float scale) {
		Matrix4f matrix = pose.pose();
		for (int i = 0; i < mesh.length; i += 3) {
			consumer.vertex(matrix, mesh[i] * scale, mesh[i + 1] * scale, mesh[i + 2] * scale).uv(0.5f, 0.5f).endVertex();
		}
	}

	private static boolean anchored(float[] colors) {
		return colors[VoidedColors.LAYERS * 3 + 1] > 0.5f;
	}

	/**
	 * Emits a quad mesh for the color pass, in the entity format: positions {@code mesh * scale}, UVs where the star texture
	 * holds that point's stars (the screen position, or with the armor anchor the mesh's own coordinates times
	 * {@code uvScale} in the anchored domain, {@link VoidedProjection}).
	 */
	static void emit(PoseStack.Pose pose, VertexConsumer consumer, float[] mesh, float scale, float uvScale, float[] colors) {
		boolean armor = anchored(colors);
		// The pass's own: the world's with the frame's real FOV, or the hand's.
		Matrix4f projection = RenderSystem.getProjectionMatrix();
		Matrix4f matrix = pose.pose();
		// Model view and pose give view space together (1.20.1 has the camera's rotation in the pose).
		Matrix4f toView = new Matrix4f(RenderSystem.getModelViewStack().last().pose()).mul(matrix);
		Vector3f view = new Vector3f();
		float[] uv = new float[2];
		for (int i = 0; i < mesh.length; i += 3) {
			float x = mesh[i] * scale, y = mesh[i + 1] * scale, z = mesh[i + 2] * scale;
			if (armor) {
				VoidedProjection.anchorUv(mesh[i] * uvScale, mesh[i + 1] * uvScale, mesh[i + 2] * uvScale, uv);
			} else {
				toView.transformPosition(x, y, z, view);
				VoidedProjection.screenUv(projection, view.x, view.y, view.z, uv);
			}
			consumer.vertex(matrix, x, y, z)
				.color(-1)
				.uv(uv[0], uv[1])
				.overlayCoords(OverlayTexture.NO_OVERLAY)
				.uv2(StyleRenderer.FULL_BRIGHT)
				.normal(pose.normal(), 0f, 1f, 0f)
				.endVertex();
		}
	}

	/** End of a client tick: ages the star targets. */
	static void endTick() {
		VoidedStarTargets.endTick();
	}

	/** Resource reload: forgets the looks (targets stay, since render types name them). */
	static void reload() {
		VoidedStarTargets.reload();
	}

	/** How many offscreen star passes have been drawn (for the client GameTest). */
	static long paints() {
		return VoidedStarTargets.passes();
	}
}
