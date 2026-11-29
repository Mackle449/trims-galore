package io.github.mackle449.trimsgalore.client.render.voided;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import com.mojang.renderpearl.api.textures.FilterMode;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.client.mixin.RenderTypeAccessor;
import io.github.mackle449.trimsgalore.client.render.IrisCompat;
import io.github.mackle449.trimsgalore.client.render.StyleRenderer;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.blockentity.AbstractEndPortalRenderer;
import net.minecraft.client.renderer.rendertype.LayeringTransform;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Voided in the world under a shader pack, where Iris won't run our shader: the same texel mesh in the entity vertex
 * format, textured with the end portal's layers painted on the CPU ({@link VoidedStarField}) and given the shader's star
 * coordinate per vertex (the screen position, or the piece's own coordinates for the armor anchor, over the star scale).
 * The pipeline is vanilla's {@code eyes} drawn opaque and handed to Iris as emissive entities, so the pack draws it
 * unlit and its bloom picks up the stars. Textures are repainted in place, one per look. Render thread only.
 */
final class VoidedProjected {
	/** Textures kept before an idle one is reused, the most there ever are, and the idle ticks before reuse. */
	private static final int SOFT_TEXTURES = 8, MAX_TEXTURES = 64, IDLE_TICKS = 20;
	/** Ticks between repaints at star speed 1 or slower (the fastest layer moves about half a texel in them). */
	private static final int SLOW_INTERVAL = 4;
	private static final int MAX_LOOKS = 1024;

	private static final LeasePool<Look> IDS = new LeasePool<>(SOFT_TEXTURES, MAX_TEXTURES, IDLE_TICKS);
	/** Each color array's look, by identity ({@link VoidedColorMemo} hands out one array per look). */
	private static final Map<float[], Look> LOOKS = new IdentityHashMap<>();
	private static final Map<Identifier, Painted> TEXTURES = new HashMap<>();
	private static final Map<Identifier, RenderType> WORN_TYPES = new HashMap<>();
	private static final Map<Identifier, RenderType> ITEM_TYPES = new HashMap<>();
	/** Null until read (again after a reload). */
	private static Optional<VoidedStarField> field;
	private static int[] pixels;
	private static long paints;

	private VoidedProjected() {
	}

	/** What a painted texture depends on: the color array without the anchor and star scale (those shape the UVs). */
	private static final class Look {
		private final float[] colors;
		private final int hash;

		private Look(float[] colors) {
			this.colors = colors.clone();
			this.colors[VoidedColors.LAYERS * 3 + 1] = 0f;
			this.colors[VoidedColors.LAYERS * 3 + 2] = 1f;
			this.hash = Arrays.hashCode(this.colors);
		}

		@Override
		public boolean equals(Object o) {
			return o == this || o instanceof Look k && hash == k.hash && Arrays.equals(colors, k.colors);
		}

		@Override
		public int hashCode() {
			return hash;
		}
	}

	/** A texture and what it holds now ({@code look} null = nothing yet). */
	private static final class Painted {
		private final DynamicTexture texture;
		private Look look;
		private long step;

		private Painted(DynamicTexture texture) {
			this.texture = texture;
		}
	}

	/** Whether this route can draw: Iris took the pipeline and the vanilla textures could be read. */
	static boolean available() {
		return Pipeline.ASSIGNED && field().isPresent();
	}

	/** The worn or item render type for {@code colors} (a full Voided color array), its texture painted for now. */
	static RenderType type(float[] colors, LayeringTransform layering, boolean worn) {
		Identifier texture = texture(colors);
		return (worn ? WORN_TYPES : ITEM_TYPES).computeIfAbsent(texture, id -> RenderTypeAccessor.trimsgalore$create(
			worn ? "trimsgalore_voided_projected_worn" : "trimsgalore_voided_projected_item",
			RenderSetup.builder(Pipeline.PIPELINE)
				.withTexture("Sampler0", id, () -> RenderSystem.getSamplerCache().getRepeat(FilterMode.NEAREST))
				.setLayeringTransform(layering)
				.setOutline(RenderSetup.OutlineProperty.AFFECTS_OUTLINE)
				.createRenderSetup()));
	}

	/**
	 * Emits a quad mesh in the entity format: positions {@code mesh * scale}, UVs the star coordinate (the screen
	 * position, or with the armor anchor the mesh's own coordinates times {@code uvScale}) over the star scale.
	 */
	static void emit(PoseStack.Pose pose, VertexConsumer consumer, float[] mesh, float scale, float uvScale, float[] colors) {
		boolean armor = colors[VoidedColors.LAYERS * 3 + 1] > 0.5f;
		float starScale = colors[VoidedColors.LAYERS * 3 + 2];
		Minecraft mc = Minecraft.getInstance();
		float aspect = (float) mc.getWindow().getWidth() / Math.max(1, mc.getWindow().getHeight());
		float tanHalfFov = (float) Math.tan(Math.toRadians(mc.options.fov().get()) / 2);
		Matrix4f matrix = pose.pose();
		// While vertices are built the model view stack holds the camera's rotation, in the world and for the hand.
		Matrix4f toView = new Matrix4f(RenderSystem.getModelViewStack()).mul(matrix);
		Vector3f view = new Vector3f();
		float[] uv = new float[2];
		for (int i = 0; i < mesh.length; i += 3) {
			float x = mesh[i] * scale, y = mesh[i + 1] * scale, z = mesh[i + 2] * scale;
			if (armor) {
				float ax = mesh[i] * uvScale, ay = mesh[i + 1] * uvScale, az = mesh[i + 2] * uvScale;
				uv[0] = ax + az;
				uv[1] = ay + 0.5f * (ax - az);
			} else {
				toView.transformPosition(x, y, z, view);
				VoidedProjection.screenUv(view.x, view.y, view.z, tanHalfFov, aspect, uv);
			}
			consumer.addVertex(matrix, x, y, z)
				.setColor(-1)
				.setUv(uv[0] / starScale, uv[1] / starScale)
				.setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(StyleRenderer.FULL_BRIGHT)
				.setNormal(pose, 0f, 1f, 0f);
		}
	}

	/** End of a client tick: ages the textures ({@link LeasePool}). */
	static void endTick() {
		IDS.tick();
	}

	/** Resource reload: reads the vanilla textures again and repaints (textures stay, since render types name them). */
	static void reload() {
		field = null;
		LOOKS.clear();
		TEXTURES.values().forEach(painted -> painted.look = null);
	}

	/** How many textures have been painted (for the client GameTest). */
	static long paints() {
		return paints;
	}

	private static Identifier texture(float[] colors) {
		Look look = LOOKS.get(colors);
		if (look == null) {
			if (LOOKS.size() >= MAX_LOOKS) {
				LOOKS.clear();
			}
			look = new Look(colors);
			LOOKS.put(colors, look);
		}
		int id = IDS.lease(look).id();
		Identifier name = TrimsGalore.id("voided_stars/" + id);
		Painted painted = TEXTURES.get(name);
		if (painted == null) {
			DynamicTexture texture = new DynamicTexture(name::toString, new NativeImage(VoidedStarField.SIZE, VoidedStarField.SIZE, false));
			Minecraft.getInstance().getTextureManager().register(name, texture);
			painted = new Painted(texture);
			TEXTURES.put(name, painted);
		}
		float speed = look.colors[VoidedColors.LAYERS * 3];
		int interval = Math.clamp((int) (SLOW_INTERVAL / Math.max(speed, 1f)), 1, SLOW_INTERVAL);
		// Textures step on different ticks, so several looks don't all repaint in one frame.
		long step = (long) Math.floor((StyleRenderer.clientTime() + id % interval) / interval);
		if (!look.equals(painted.look) || step != painted.step) {
			paint(painted.texture, look, (step * interval) % VoidedColors.DAY_TICKS / VoidedColors.DAY_TICKS);
			painted.look = look;
			painted.step = step;
		}
		return name;
	}

	private static void paint(DynamicTexture texture, Look look, double gameTime) {
		if (pixels == null) {
			pixels = new int[VoidedStarField.SIZE * VoidedStarField.SIZE];
		}
		field().orElseThrow().paint(look.colors, gameTime, pixels);
		NativeImage image = texture.getPixels();
		for (int y = 0; y < VoidedStarField.SIZE; y++) {
			for (int x = 0; x < VoidedStarField.SIZE; x++) {
				image.setPixel(x, y, pixels[y * VoidedStarField.SIZE + x]);
			}
		}
		texture.upload();
		paints++;
	}

	/** The painter over vanilla's end portal textures, read at runtime; empty (logged once per reload) if unreadable. */
	private static Optional<VoidedStarField> field() {
		if (field == null) {
			try (NativeImage stars = read(AbstractEndPortalRenderer.END_PORTAL_LOCATION);
				NativeImage sky = read(AbstractEndPortalRenderer.END_SKY_LOCATION)) {
				field = Optional.of(new VoidedStarField(stars.getPixels(), stars.getWidth(), stars.getHeight(),
					sky.getPixels(), sky.getWidth(), sky.getHeight()));
			} catch (IOException | RuntimeException e) {
				TrimsGalore.LOGGER.error("Voided: cannot read the end portal textures; Voided trims draw unstyled under shader packs", e);
				field = Optional.empty();
			}
		}
		return field;
	}

	private static NativeImage read(Identifier texture) throws IOException {
		try (InputStream in = Minecraft.getInstance().getResourceManager().getResourceOrThrow(texture).open()) {
			return NativeImage.read(in);
		}
	}

	/** Built and assigned on first use, so only a game with a shader pack in use ever creates it. */
	private static final class Pipeline {
		private static final RenderPipeline PIPELINE = opaque(RenderPipelines.EYES);
		private static final boolean ASSIGNED = IrisCompat.assignEmissiveEntities(PIPELINE);

		/** {@code eyes}, but opaque and writing depth: the mesh replaces the trim. */
		private static RenderPipeline opaque(RenderPipeline eyes) {
			RenderPipeline.Builder builder = RenderPipeline.builder()
				.withLocation(TrimsGalore.id("pipeline/voided_projected"))
				.withVertexShader(eyes.getShaders().get(ShaderType.VERTEX))
				.withFragmentShader(eyes.getShaders().get(ShaderType.FRAGMENT))
				.withVertexBinding(0, eyes.getVertexFormatBinding(0))
				.withPrimitiveTopology(eyes.getPrimitiveTopology())
				.withPolygonMode(eyes.getPolygonMode())
				.withCull(eyes.isCull())
				.withDepthStencilState(DepthStencilState.DEFAULT)
				.withColorTargetState(ColorTargetState.DEFAULT);
			eyes.getBindGroupLayouts().forEach(builder::withBindGroupLayout);
			eyes.getShaderDefines().flags().forEach(builder::withShaderDefine);
			return builder.build();
		}
	}
}
