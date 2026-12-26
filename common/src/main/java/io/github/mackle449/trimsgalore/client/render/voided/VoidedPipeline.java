package io.github.mackle449.trimsgalore.client.render.voided;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.preprocessor.GlslPreprocessor;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.pipeline.BindGroupLayout;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.CompiledRenderPipeline;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.shaders.ShaderSource;
import com.mojang.blaze3d.shaders.ShaderType;
import com.mojang.blaze3d.shaders.UniformType;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.client.mixin.RenderTypeAccessor;
import io.github.mackle449.trimsgalore.client.render.StyleRenderer;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.blockentity.AbstractEndPortalRenderer;
import net.minecraft.client.renderer.rendertype.LayeringTransform;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * Voided's shader without committing Mojang's: vanilla's {@code rendertype_end_portal} fragment source is read from
 * the client's resources, patched ({@link VoidedShaderPatch}) and precompiled by the GPU device from our own shader
 * source. No mixin: the pipeline is not one of vanilla's static pipelines, so nothing else compiles it; a shader reload
 * clears the device's pipeline cache, and {@link #ensureCompiled} (asked before every draw) precompiles it again.
 * The vertex shader is vanilla's own, by id. Under a shader pack this draws GUI icons and previews only; in the world
 * {@link VoidedProjected} does ({@link VoidedRoute}), sampling stars that {@link #STARS} drew offscreen with the same
 * patched fragment ({@link VoidedStarTargets}). Render thread only.
 */
public final class VoidedPipeline {
	/** Vanilla's shader (vertex and fragment), read at runtime. */
	public static final Identifier VANILLA_SHADER = Identifier.withDefaultNamespace("core/rendertype_end_portal");
	/** Our shader id (vertex and fragment): only {@link #source} knows it, as the patched vanilla sources. */
	public static final Identifier FRAGMENT = TrimsGalore.id("core/voided");
	/** The end portal's 15 star layers (vanilla's {@code pipeline/end_portal}; the gateway uses 16). */
	public static final int PORTAL_LAYERS = 15;

	public static final RenderPipeline PIPELINE = RenderPipeline.builder()
		.withLocation(TrimsGalore.id("pipeline/voided"))
		.withBindGroupLayout(BindGroupLayouts.GLOBALS)
		.withBindGroupLayout(BindGroupLayouts.PROJECTION)
		.withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
		.withBindGroupLayout(BindGroupLayouts.FOG)
		.withVertexShader(FRAGMENT)
		.withFragmentShader(FRAGMENT)
		.withBindGroupLayout(BindGroupLayouts.SAMPLER0_SAMPLER1_SAMPLER2)
		.withShaderDefine("PORTAL_LAYERS", PORTAL_LAYERS)
		.withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
		.withPrimitiveTopology(PrimitiveTopology.QUADS)
		.withColorTargetState(ColorTargetState.DEFAULT)
		.withDepthStencilState(DepthStencilState.DEFAULT)
		.build();

	/** The offscreen star pass's shader id (vertex: ours; fragment: {@link VoidedShaderPatch#patchOffscreen}). */
	static final Identifier STARS_SHADER = TrimsGalore.id("core/voided_stars");
	/** Sky, stars, color strip and the shader pack's inverse ({@link VoidedShaderPatch#PACK_LUT_SAMPLER}). */
	private static final BindGroupLayout STAR_SAMPLERS = BindGroupLayout.builder()
		.withSampler("Sampler0")
		.withSampler("Sampler1")
		.withSampler(VoidedShaderPatch.COLORS_SAMPLER)
		.withSampler(VoidedShaderPatch.PACK_LUT_SAMPLER)
		.build();
	/** The offscreen star pass: one triangle over an RGBA8 target, no depth, no blending, no vertex buffer. */
	static final RenderPipeline STARS = RenderPipeline.builder()
		.withLocation(TrimsGalore.id("pipeline/voided_stars"))
		.withBindGroupLayout(BindGroupLayouts.GLOBALS)
		.withBindGroupLayout(BindGroupLayouts.FOG)
		.withVertexShader(STARS_SHADER)
		.withFragmentShader(STARS_SHADER)
		.withBindGroupLayout(STAR_SAMPLERS)
		.withShaderDefine("PORTAL_LAYERS", PORTAL_LAYERS)
		.withColorTargetState(new ColorTargetState(Optional.empty(), GpuFormat.RGBA8_UNORM, ColorTargetState.WRITE_ALL))
		.withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
		.build();

	/** Color strips kept before an idle one is reused... */
	private static final int SOFT_COLOR_TEXTURES = 64;
	/** ...the most there ever are (1 texel high)... */
	private static final int MAX_COLOR_TEXTURES = 1024;
	/** ...and how many ticks a strip must have been unused to be reused below that. */
	private static final int IDLE_TICKS = 20;
	/** Encoded color arrays remembered. */
	private static final int MAX_ENCODED = 1024;

	/** The last compile of each pipeline: a shader reload clears the device's cache, so the next one is another object. */
	private static CompiledRenderPipeline compiled;
	private static boolean failed;
	private static CompiledRenderPipeline compiledStars;
	private static float[] vanillaColors;
	/** Strip ids by encoded colors; recycled, so render types stay bounded. */
	private static final LeasePool<ColorsKey> STRIP_IDS = new LeasePool<>(SOFT_COLOR_TEXTURES, MAX_COLOR_TEXTURES, IDLE_TICKS);
	/** Each color array's encoded strip, by identity ({@link VoidedColorMemo} hands out one array per look). */
	private static final Map<float[], ColorsKey> ENCODED = new IdentityHashMap<>();
	/** The strip textures by id, with the time texel each holds now ({@link #syncTime}). */
	private static final Map<Identifier, DynamicTexture> STRIPS = new HashMap<>();
	private static final Map<Identifier, Integer> STRIP_TIME = new HashMap<>();
	private static final Map<Identifier, RenderType> WORN_TYPES = new HashMap<>();
	private static final Map<Identifier, RenderType> ITEM_TYPES = new HashMap<>();

	private VoidedPipeline() {
	}

	/** A strip's texels, hashed once. */
	private static final class ColorsKey {
		private final int[] texels;
		private final int hash;

		private ColorsKey(int[] texels) {
			this.texels = texels;
			this.hash = Arrays.hashCode(texels);
		}

		@Override
		public boolean equals(Object o) {
			return o == this || o instanceof ColorsKey k && hash == k.hash && Arrays.equals(texels, k.texels);
		}

		@Override
		public int hashCode() {
			return hash;
		}
	}

	/**
	 * Compiles the pipeline if the device doesn't hold it (first use, or after a shader reload; else a map lookup). False
	 * if the vanilla shader can't be read, patched or compiled; that is logged once per reload and the trim draws unstyled.
	 */
	public static boolean ensureCompiled() {
		CompiledRenderPipeline now = RenderSystem.getDevice().precompilePipeline(PIPELINE, VoidedPipeline::source);
		if (now == compiled) {
			return !failed;
		}
		compiled = now;
		failed = !now.isValid();
		if (failed) {
			TrimsGalore.LOGGER.error("Voided: the patched end portal shader failed to compile; Voided trims draw unstyled");
			return false;
		}
		String vanilla = read(VANILLA_SHADER, ShaderType.FRAGMENT);
		vanillaColors = vanilla == null ? null : VoidedShaderPatch.vanillaColors(vanilla).orElse(null);
		failed = vanillaColors == null;
		return !failed;
	}

	/**
	 * {@link #STARS}, compiled; empty if it can't be built. Only the shader pack route asks, so players without a pack
	 * never compile it; a failure only costs that route (logged once per reload).
	 */
	static Optional<RenderPipeline> stars() {
		if (!ensureCompiled()) {
			return Optional.empty();
		}
		CompiledRenderPipeline now = RenderSystem.getDevice().precompilePipeline(STARS, VoidedPipeline::source);
		if (now != compiledStars) {
			compiledStars = now;
			if (!now.isValid()) {
				TrimsGalore.LOGGER.error("Voided: the offscreen star shader failed to compile; Voided trims draw unstyled under shader packs");
			}
		}
		return now.isValid() ? Optional.of(STARS) : Optional.empty();
	}

	/** Vanilla's 16 layer colors as read from its shader (48 floats); empty before the first successful compile. */
	public static Optional<float[]> vanillaColors() {
		return Optional.ofNullable(vanillaColors);
	}

	/**
	 * Worn layering: armor and its trim draw with vanilla's view-offset layering at strength 1 (view space scaled toward
	 * the camera by 1/4096); Voided's mesh replaces the trim at strength 2, so it wins the depth test against the armor
	 * without a normal offset (which would widen it at silhouette edges). Screen positions are unchanged by the scaling.
	 */
	public static final LayeringTransform WORN_LAYERING = new LayeringTransform("trimsgalore_voided_layering",
		matrix -> RenderSystem.getProjectionType().applyLayeringTransform(matrix, 2f));

	/** The worn render type drawing with {@code colors} (48 floats). */
	public static RenderType worn(float[] colors) {
		return WORN_TYPES.computeIfAbsent(colorTexture(colors), id -> create("trimsgalore_voided_worn", id, WORN_LAYERING));
	}

	/**
	 * The item render type drawing with {@code colors} (48 floats): view-offset layering at strength 1 lifts it off the
	 * coplanar item layer below.
	 */
	public static RenderType item(float[] colors) {
		return ITEM_TYPES.computeIfAbsent(colorTexture(colors), id -> create("trimsgalore_voided_item", id, LayeringTransform.VIEW_OFFSET_Z_LAYERING));
	}

	private static RenderType create(String name, Identifier colors, LayeringTransform layering) {
		return RenderTypeAccessor.trimsgalore$create(name, RenderSetup.builder(PIPELINE)
			.withTexture("Sampler0", AbstractEndPortalRenderer.END_SKY_LOCATION)
			.withTexture("Sampler1", AbstractEndPortalRenderer.END_PORTAL_LOCATION)
			.withTexture(VoidedShaderPatch.COLORS_SAMPLER, colors)
			.setLayeringTransform(layering)
			.setOutline(RenderSetup.OutlineProperty.AFFECTS_OUTLINE)
			.createRenderSetup());
	}

	/** The color strip for {@code colors} (48+ floats), with the pause offset current (for the offscreen star pass). */
	static Identifier strip(float[] colors) {
		return colorTexture(colors);
	}

	private static Identifier colorTexture(float[] colors) {
		ColorsKey key = ENCODED.get(colors);
		if (key == null) {
			if (ENCODED.size() >= MAX_ENCODED) {
				ENCODED.clear();
			}
			key = new ColorsKey(VoidedColors.encode(colors));
			ENCODED.put(colors, key);
		}
		int time = VoidedColors.timeTexel(StyleRenderer.pauseOffset());
		LeasePool.Lease lease = STRIP_IDS.lease(key);
		Identifier id = TrimsGalore.id("voided_colors/" + lease.id());
		if (!lease.write()) {
			syncTime(id, time);
			return id;
		}
		// A new id, or one idle long enough to take over: its texture is rewritten in place (never closed, since render
		// types name the id).
		DynamicTexture texture = STRIPS.get(id);
		boolean reused = texture != null && texture.getPixels() != null;
		NativeImage image = reused ? texture.getPixels() : new NativeImage(VoidedColors.STRIP_TEXELS, 1, false);
		for (int x = 0; x < VoidedColors.STRIP_TEXELS; x++) {
			image.setPixel(x, 0, key.texels[x]);
		}
		image.setPixel(VoidedColors.TIME_TEXEL, 0, time);
		if (reused) {
			texture.upload();
		} else {
			texture = new DynamicTexture(id::toString, image);
			Minecraft.getInstance().getTextureManager().register(id, texture);
			STRIPS.put(id, texture);
		}
		STRIP_TIME.put(id, time);
		return id;
	}

	/** End of a client tick: ages the color strips and the projected route's textures ({@link LeasePool}). */
	public static void endTick() {
		STRIP_IDS.tick();
		VoidedProjected.endTick();
	}

	/**
	 * Vanilla's {@code GameTime} uniform freezes while a singleplayer pause screen is open (the advancements screen), so
	 * the strip carries the style clock's lead over it ({@link VoidedColors#timeTexel}). The texel is rewritten and the
	 * strip re-uploaded only when that changes: every frame while paused, never otherwise.
	 */
	private static void syncTime(Identifier id, int time) {
		Integer held = STRIP_TIME.get(id);
		DynamicTexture texture = STRIPS.get(id);
		if (texture == null || texture.getPixels() == null || (held != null && held == time)) {
			return;
		}
		texture.getPixels().setPixel(VoidedColors.TIME_TEXEL, 0, time);
		texture.upload();
		STRIP_TIME.put(id, time);
	}

	/** Our two shaders: vanilla's end portal sources patched ({@link VoidedShaderPatch}), imports resolved; else null. */
	private static String source(Identifier id, ShaderType type) {
		if (id.equals(STARS_SHADER) && type == ShaderType.VERTEX) {
			return VoidedShaderPatch.offscreenVertex();
		}
		if (!id.equals(FRAGMENT) && !id.equals(STARS_SHADER)) {
			return null;
		}
		String vanilla = read(VANILLA_SHADER, type);
		if (vanilla == null) {
			return null;
		}
		Optional<String> patched = type == ShaderType.VERTEX
			? VoidedShaderPatch.patchVertex(vanilla)
			: VoidedShaderPatch.patch(vanilla);
		if (id.equals(STARS_SHADER)) {
			patched = patched.flatMap(VoidedShaderPatch::patchOffscreen);
		}
		if (patched.isEmpty()) {
			TrimsGalore.LOGGER.error("Voided: vanilla's end portal shader has an unexpected shape ({} {})", id, type);
			return null;
		}
		return imports(patched.get());
	}

	private static String read(Identifier id, ShaderType type) {
		ResourceManager resources = Minecraft.getInstance().getResourceManager();
		try (InputStream in = resources.getResourceOrThrow(type.idConverter().idToFile(id)).open()) {
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		} catch (IOException e) {
			TrimsGalore.LOGGER.error("Voided: cannot read shader {}", id, e);
			return null;
		}
	}

	/** Resolves {@code #moj_import <...>} from the resources, each file once, as vanilla's shader loader does. */
	private static String imports(String source) {
		return String.join("", new GlslPreprocessor() {
			private final Set<String> imported = new HashSet<>();

			@Override
			public String applyImport(boolean relative, String path) {
				if (!imported.add(path)) {
					return null;
				}
				Identifier file = Identifier.parse(path).withPrefix("shaders/include/");
				try (InputStream in = Minecraft.getInstance().getResourceManager().getResourceOrThrow(file).open()) {
					return new String(in.readAllBytes(), StandardCharsets.UTF_8);
				} catch (IOException e) {
					return "#error " + e.getMessage();
				}
			}
		}.process(source));
	}
}
