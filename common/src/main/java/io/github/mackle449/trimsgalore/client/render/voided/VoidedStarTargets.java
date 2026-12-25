package io.github.mackle449.trimsgalore.client.render.voided;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.client.render.IrisCompat;
import io.github.mackle449.trimsgalore.client.render.PixelImage;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.blockentity.TheEndPortalRenderer;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * Voided's stars for the shader pack route, drawn on the GPU by our real shader: once per frame per look in use, a
 * quad over an offscreen color target with {@link VoidedPipeline#stars} (the patched end portal fragment: the same
 * color strip, star scale, layer range, speed and pause clock, then the shader pack's inverse,
 * {@link VoidedPackColor#lutAtlas}). {@link VoidedProjected}'s color pass samples the target.
 *
 * <p>Vanilla's star coordinate is the screen position, so a screen look's target is window sized and its texels are the
 * screen's pixels; an armor-anchored look's target covers the anchored coordinate's domain
 * ({@link VoidedProjection#ANCHOR_MIN}, {@link #ANCHOR_SIZE} texels a side).
 *
 * <p>When: at the start of the frame ({@link #drawPending}), before the world is drawn, where Iris would not run our
 * shader; looks are the ones drawn in the previous frame, and the clock is the previous frame's {@code GameTime} (one
 * frame behind, the same every frame). Until its first pass a look samples black (the pack adds the color pass, so black
 * shows nothing). All GL work on targets happens here, outside the world, so no framebuffer is swapped under Iris. With
 * no shader pack in use the targets and the table's texture are released (they come back on the next pack frame); the
 * texture manager closes whatever is left at shutdown. Render thread only.
 */
final class VoidedStarTargets {
	/** The anchored domain's target side, texels ({@link VoidedProjection#ANCHOR_SPAN} units: 512 a unit). */
	static final int ANCHOR_SIZE = 2048;
	/** Targets kept before an idle one is reused, the most there ever are, and the idle ticks before reuse. */
	private static final int SOFT_TARGETS = 4, MAX_TARGETS = 12, IDLE_TICKS = 20;
	private static final int MAX_LOOKS = 1024;
	private static final ResourceLocation LUT = TrimsGalore.id("voided_pack_lut");

	private static final LeasePool<Look> IDS = new LeasePool<>(SOFT_TARGETS, MAX_TARGETS, IDLE_TICKS);
	/** Each color array's look, by identity ({@link VoidedColorMemo} hands out one array per look). */
	private static final Map<float[], Look> LOOKS = new IdentityHashMap<>();
	private static final Map<Integer, Target> TARGETS = new HashMap<>();
	/** Looks drawn since the last pass, by target id (an id taken over within a frame keeps the last look). */
	private static final Map<Integer, Look> PENDING = new LinkedHashMap<>();
	private static CompletableFuture<int[]> lutPixels;
	private static DynamicTexture lut;
	private static boolean lutFailed;
	private static long passes;

	private VoidedStarTargets() {
	}

	/** A full Voided color array (anchor and star scale included: both shape the target), hashed once. */
	private static final class Look {
		private final float[] colors;
		private final int hash;

		private Look(float[] colors) {
			this.colors = colors;
			this.hash = Arrays.hashCode(colors);
		}

		boolean anchored() {
			return colors[VoidedColors.LAYERS * 3 + 1] > 0.5f;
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

	/**
	 * An offscreen color target registered as a texture, so render types can name it. {@code drawn}: it holds the stars of
	 * the look now using its id.
	 */
	private static final class Target extends AbstractTexture {
		private TextureTarget target;
		private boolean drawn;

		/** Creates or resizes the target; the repeat wrap is for the anchored domain. */
		private void fit(int width, int height, boolean anchored) {
			if (target == null) {
				target = new TextureTarget(width, height, false, Minecraft.ON_OSX);
			} else if (target.width != width || target.height != height) {
				target.resize(width, height, Minecraft.ON_OSX);
			}
			GlStateManager._bindTexture(target.getColorTextureId());
			int wrap = anchored ? 10497 : 33071; // GL_REPEAT : GL_CLAMP_TO_EDGE, on WRAP_S and WRAP_T
			GlStateManager._texParameter(3553, 10242, wrap);
			GlStateManager._texParameter(3553, 10243, wrap);
		}

		@Override
		public void load(ResourceManager resources) {
		}

		@Override
		public int getId() {
			return target == null ? -1 : target.getColorTextureId();
		}

		/** The target owns the texture: {@link #close} frees it. */
		@Override
		public void releaseId() {
		}

		@Override
		public void close() {
			if (target != null) {
				target.destroyBuffers();
				target = null;
			}
		}
	}

	/**
	 * Whether the route can draw: the offscreen shader compiled. Starts building the inverse table in the background the
	 * first time it is asked (stars stay black for the moment it takes).
	 */
	static boolean available() {
		if (lutPixels == null) {
			lutPixels = CompletableFuture.supplyAsync(VoidedPackColor::lutAtlas, Util.backgroundExecutor());
		}
		return !lutFailed && VoidedPipeline.stars().isPresent();
	}

	/** The texture holding {@code colors}'s stars (a full Voided color array); black until they are first drawn. */
	static ResourceLocation texture(float[] colors) {
		Look look = LOOKS.get(colors);
		if (look == null) {
			if (LOOKS.size() >= MAX_LOOKS) {
				LOOKS.clear();
			}
			look = new Look(colors);
			LOOKS.put(colors, look);
		}
		LeasePool.Lease lease = IDS.lease(look);
		Target target = TARGETS.computeIfAbsent(lease.id(), id -> new Target());
		if (lease.write()) {
			// Another look's stars until the next pass.
			target.drawn = false;
		}
		PENDING.put(lease.id(), look);
		return target.drawn ? name(lease.id()) : VoidedProjected.black();
	}

	private static ResourceLocation name(int id) {
		return TrimsGalore.id("voided_stars/" + id);
	}

	/** Draws the stars of every look drawn since the last call (start of a frame, outside the world). */
	static void drawPending() {
		// Shaders off (or just switched off): no stars needed, so their GPU memory goes too.
		if (!IrisCompat.shaderPackInUse()) {
			PENDING.clear();
			release();
			return;
		}
		if (PENDING.isEmpty()) {
			return;
		}
		Optional<ShaderInstance> shader = VoidedPipeline.stars();
		DynamicTexture table = lut();
		if (shader.isEmpty() || table == null) {
			PENDING.clear();
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		TextureManager textures = mc.getTextureManager();
		// Unfiltered, as the end portal's render types bind them.
		textures.getTexture(TheEndPortalRenderer.END_SKY_LOCATION).setFilter(false, false);
		textures.getTexture(TheEndPortalRenderer.END_PORTAL_LOCATION).setFilter(false, false);
		RenderSystem.disableBlend();
		RenderSystem.disableDepthTest();
		RenderSystem.disableCull();
		for (Map.Entry<Integer, Look> entry : PENDING.entrySet()) {
			Target target = TARGETS.get(entry.getKey());
			Look look = entry.getValue();
			boolean anchored = look.anchored();
			boolean first = target.target == null;
			target.fit(anchored ? ANCHOR_SIZE : Math.max(1, mc.getWindow().getWidth()),
				anchored ? ANCHOR_SIZE : Math.max(1, mc.getWindow().getHeight()), anchored);
			if (first) {
				textures.register(name(entry.getKey()), target);
			}
			ResourceLocation strip = VoidedPipeline.strip(look.colors);
			target.target.bindWrite(true);
			RenderSystem.setShader(shader::get);
			RenderSystem.setShaderTexture(0, TheEndPortalRenderer.END_SKY_LOCATION);
			RenderSystem.setShaderTexture(1, TheEndPortalRenderer.END_PORTAL_LOCATION);
			RenderSystem.setShaderTexture(2, strip);
			RenderSystem.setShaderTexture(3, LUT);
			BufferBuilder quad = Tesselator.getInstance().getBuilder();
			quad.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
			quad.vertex(0, 0, 0).endVertex();
			quad.vertex(1, 0, 0).endVertex();
			quad.vertex(1, 1, 0).endVertex();
			quad.vertex(0, 1, 0).endVertex();
			BufferUploader.drawWithShader(quad.end());
			target.drawn = true;
			passes++;
		}
		RenderSystem.enableCull();
		RenderSystem.enableDepthTest();
		mc.getMainRenderTarget().bindWrite(true);
		PENDING.clear();
	}

	/** The inverse table's texture once built (null before; logged once if building failed). */
	private static DynamicTexture lut() {
		if (lut != null || lutFailed || lutPixels == null || !lutPixels.isDone()) {
			return lut;
		}
		int[] pixels;
		try {
			pixels = lutPixels.join();
		} catch (RuntimeException e) {
			TrimsGalore.LOGGER.error("Voided: cannot build the shader pack color table; Voided trims draw black under shader packs", e);
			lutFailed = true;
			return null;
		}
		NativeImage image = new NativeImage(VoidedPackColor.ATLAS_WIDTH, VoidedPackColor.ATLAS_HEIGHT, false);
		for (int y = 0; y < VoidedPackColor.ATLAS_HEIGHT; y++) {
			for (int x = 0; x < VoidedPackColor.ATLAS_WIDTH; x++) {
				image.setPixelRGBA(x, y, PixelImage.abgrToArgb(pixels[y * VoidedPackColor.ATLAS_WIDTH + x]));
			}
		}
		lut = new DynamicTexture(image);
		Minecraft.getInstance().getTextureManager().register(LUT, lut);
		return lut;
	}

	/**
	 * Closes and unregisters every target and the table's texture (the table's pixels stay, to upload again). The lease
	 * ids stay: {@link #texture} recreates a missing target under its old name, which render types still name.
	 */
	private static void release() {
		if (TARGETS.isEmpty() && lut == null) {
			return;
		}
		TextureManager textures = Minecraft.getInstance().getTextureManager();
		TARGETS.forEach((id, target) -> {
			if (target.target != null) {
				textures.release(name(id));
			}
		});
		TARGETS.clear();
		if (lut != null) {
			textures.release(LUT);
			lut = null;
		}
	}

	/** End of a client tick: ages the targets ({@link LeasePool}). */
	static void endTick() {
		IDS.tick();
	}

	/** Resource reload: forgets looks (targets stay, since render types name them). */
	static void reload() {
		LOOKS.clear();
		PENDING.clear();
	}

	/** Star passes drawn so far. */
	static long passes() {
		return passes;
	}
}
