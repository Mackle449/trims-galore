package io.github.mackle449.trimsgalore.client.render.voided;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.client.render.PixelImage;
import io.github.mackle449.trimsgalore.client.render.StyleRenderer;
import io.github.mackle449.trimsgalore.client.render.TrimOverlays;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * Voided's shader without committing Mojang's: vanilla's {@code rendertype_end_portal} sources are read from the
 * client's resources, patched ({@link VoidedShaderPatch}) and built into our own {@link ShaderInstance}, whose resource
 * provider answers our three files and passes the rest on. No mixin and no loader event: a shader reload gives vanilla a
 * new end portal shader, which {@link #ensureCompiled} notices and rebuilds. Under a shader pack this draws GUI icons and
 * previews only; in the world {@link VoidedProjected} does ({@link VoidedRoute}), sampling stars that {@link #stars} drew
 * offscreen with the same patched fragment ({@link VoidedStarTargets}). Render thread only.
 */
public final class VoidedPipeline {
	/** Vanilla's shader (vertex, fragment), read at runtime. */
	private static final String VANILLA = "shaders/core/rendertype_end_portal";
	/** Our shader's name; 1.21.1 looks shaders up in the default namespace. */
	private static final String NAME = "trimsgalore_voided";
	/**
	 * The blend entry every vanilla 1.20.1 shader has. {@code BlendMode.apply} acts only when it changes: without it our
	 * shader changes it, and the draw after ours (the enchantment glint, under Iris) loses its own blending.
	 */
	static final String BLEND = """
		"blend":{"func":"add","srcrgb":"srcalpha","dstrgb":"1-srcalpha"},""";
	/** Vertex format position + UV0, samplers sky, stars and color strip; 15 layers as vanilla's end portal. */
	static final String JSON = """
		{%3$s"vertex":"%1$s","fragment":"%1$s","samplers":[{"name":"Sampler0"},{"name":"Sampler1"},{"name":"%2$s"}],"uniforms":[
		{"name":"ModelViewMat","type":"matrix4x4","count":16,"values":[1,0,0,0,0,1,0,0,0,0,1,0,0,0,0,1]},
		{"name":"ProjMat","type":"matrix4x4","count":16,"values":[1,0,0,0,0,1,0,0,0,0,1,0,0,0,0,1]},
		{"name":"GameTime","type":"float","count":1,"values":[0]},
		{"name":"EndPortalLayers","type":"int","count":1,"values":[15]}]}""".formatted(NAME, VoidedShaderPatch.COLORS_SAMPLER, BLEND);

	/** The offscreen star pass's shader name, and its JSON: sky, stars, color strip and the shader pack's inverse. */
	private static final String STARS_NAME = "trimsgalore_voided_stars";
	static final String STARS_JSON = """
		{%4$s"vertex":"%1$s","fragment":"%1$s","samplers":[{"name":"Sampler0"},{"name":"Sampler1"},{"name":"%2$s"},{"name":"%3$s"}],
		"uniforms":[{"name":"GameTime","type":"float","count":1,"values":[0]},
		{"name":"EndPortalLayers","type":"int","count":1,"values":[15]}]}"""
		.formatted(STARS_NAME, VoidedShaderPatch.COLORS_SAMPLER, VoidedShaderPatch.PACK_LUT_SAMPLER, BLEND);

	/** Color strips kept before an idle one is reused... */
	private static final int SOFT_COLOR_TEXTURES = 64;
	/** ...the most there ever are (1 texel high)... */
	private static final int MAX_COLOR_TEXTURES = 1024;
	/** ...and how many ticks a strip must have been unused to be reused below that. */
	private static final int IDLE_TICKS = 20;
	/** Encoded color arrays remembered. */
	private static final int MAX_ENCODED = 1024;

	/**
	 * Layering strengths, in steps of vanilla's view-offset layering (armor and its trim draw at 1): worn wins the depth
	 * test against the armor at 2 without a normal offset, items in the world lift off the coplanar layer below at 1, GUI
	 * draws take none (scaling the GUI's view would shift them on screen).
	 */
	private static final int WORN_LAYERING = 2, ITEM_LAYERING = 1;

	/** Vanilla's shader {@link #shader} was built beside; another instance means the shaders were reloaded. */
	private static ShaderInstance builtFor;
	/** Null until built, and while it can't be. */
	private static ShaderInstance shader;
	/** The patched fragment {@link #shader} was built from, and vanilla's resource its files come from. */
	private static String fragment;
	private static Resource vanillaFragment;
	/** The offscreen star pass's shader, built on first shader pack use after each reload; null if that failed. */
	private static ShaderInstance stars;
	private static boolean starsBuilt;
	private static float[] vanillaColors;
	/** Strip ids by encoded colors; recycled, so render types stay bounded. */
	private static final LeasePool<ColorsKey> STRIP_IDS = new LeasePool<>(SOFT_COLOR_TEXTURES, MAX_COLOR_TEXTURES, IDLE_TICKS);
	/** Each color array's encoded strip, by identity ({@link VoidedColorMemo} hands out one array per look). */
	private static final Map<float[], ColorsKey> ENCODED = new IdentityHashMap<>();
	/** The strip textures by id, with the time texel each holds now ({@link #syncTime}). */
	private static final Map<ResourceLocation, DynamicTexture> STRIPS = new HashMap<>();
	private static final Map<ResourceLocation, Integer> STRIP_TIME = new HashMap<>();
	private static final Map<TypeKey, RenderType> TYPES = new HashMap<>();

	private VoidedPipeline() {
	}

	private record TypeKey(ResourceLocation colors, int layering) {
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
	 * Builds the shader if it isn't there yet (first use, or after a shader reload). False if the vanilla shader can't be
	 * read, patched or compiled; that is logged once per reload and the trim draws unstyled.
	 */
	public static boolean ensureCompiled() {
		ShaderInstance vanilla = GameRenderer.getRendertypeEndPortalShader();
		if (vanilla == null) {
			return false;
		}
		if (vanilla != builtFor) {
			builtFor = vanilla;
			if (shader != null) {
				shader.close();
			}
			shader = build();
			if (stars != null) {
				stars.close();
				stars = null;
			}
			starsBuilt = false;
		}
		return shader != null;
	}

	private static ShaderInstance build() {
		ResourceManager game = Minecraft.getInstance().getResourceManager();
		try {
			vanillaFragment = game.getResourceOrThrow(new ResourceLocation(VANILLA + ".fsh"));
			String vanilla = read(vanillaFragment);
			Optional<String> patched = VoidedShaderPatch.patch(vanilla);
			Optional<String> vertex = VoidedShaderPatch.patchVertex(
				read(game.getResourceOrThrow(new ResourceLocation(VANILLA + ".vsh"))));
			Optional<float[]> colors = VoidedShaderPatch.vanillaColors(vanilla);
			if (patched.isEmpty() || vertex.isEmpty() || colors.isEmpty()) {
				TrimsGalore.LOGGER.error("Voided: vanilla's end portal shader has an unexpected shape; Voided trims draw unstyled");
				return null;
			}
			vanillaColors = colors.get();
			fragment = patched.get();
			return compile(NAME, JSON, vertex.get(), fragment, DefaultVertexFormat.POSITION_TEX);
		} catch (IOException | RuntimeException e) {
			TrimsGalore.LOGGER.error("Voided: cannot build the end portal shader; Voided trims draw unstyled", e);
			return null;
		}
	}

	/** Our shader {@code name} from these three sources; null (logged) if it doesn't link. */
	private static ShaderInstance compile(String name, String json, String vertex, String patchedFragment, VertexFormat format)
		throws IOException {
		ResourceManager game = Minecraft.getInstance().getResourceManager();
		Resource source = vanillaFragment;
		Map<String, String> ours = Map.of(".json", json, ".vsh", vertex, ".fsh", patchedFragment);
		String prefix = "shaders/core/" + name;
		ShaderInstance built = new ShaderInstance(id -> {
			String text = id.getPath().startsWith(prefix) ? ours.get(id.getPath().substring(prefix.length())) : null;
			// The program asks its resource for a pack, so ours come from vanilla's.
			return text == null ? game.getResource(id) : Optional.of(new Resource(source.source(),
				() -> new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8))));
		}, name, format);
		// A link failure only warns in the constructor. 35714 = GL_LINK_STATUS.
		if (GlStateManager.glGetProgrami(built.getId(), 35714) == 0) {
			built.close();
			TrimsGalore.LOGGER.error("Voided: the patched end portal shader {} failed to link; Voided trims draw unstyled", name);
			return null;
		}
		return built;
	}

	/** The offscreen star pass's shader ({@link VoidedStarTargets}); empty (logged once per reload) if it can't be built. */
	static Optional<ShaderInstance> stars() {
		if (!ensureCompiled()) {
			return Optional.empty();
		}
		if (!starsBuilt) {
			starsBuilt = true;
			try {
				Optional<String> offscreen = VoidedShaderPatch.patchOffscreen(fragment);
				if (offscreen.isEmpty()) {
					TrimsGalore.LOGGER.error("Voided: vanilla's end portal shader has an unexpected shape; Voided trims draw unstyled under shader packs");
				} else {
					stars = compile(STARS_NAME, STARS_JSON, VoidedShaderPatch.offscreenVertex(), offscreen.get(),
						DefaultVertexFormat.POSITION);
				}
			} catch (IOException | RuntimeException e) {
				TrimsGalore.LOGGER.error("Voided: cannot build the offscreen star shader; Voided trims draw unstyled under shader packs", e);
			}
		}
		return Optional.ofNullable(stars);
	}

	private static String read(Resource resource) throws IOException {
		try (InputStream in = resource.open()) {
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
	}

	/** Vanilla's 16 layer colors as read from its shader (48 floats); empty before the first successful build. */
	public static Optional<float[]> vanillaColors() {
		return Optional.ofNullable(vanillaColors);
	}

	/** The worn render type drawing with {@code colors} (48 floats); {@code flat}: a GUI draw. */
	public static RenderType worn(float[] colors, boolean flat) {
		// A GUI's layering also shifts the armor sideways a fraction of a pixel: take its step, so the lift alone sets the depth.
		return type(colorTexture(colors), flat ? 1 : WORN_LAYERING);
	}

	/** The item render type drawing with {@code colors} (48 floats); {@code flat}: a GUI draw. */
	public static RenderType item(float[] colors, boolean flat) {
		return type(colorTexture(colors), flat ? 0 : ITEM_LAYERING);
	}

	/** Vanilla's end portal state (sky and star textures) with our shader and the color strip. */
	private static RenderType type(ResourceLocation colors, int layering) {
		return TYPES.computeIfAbsent(new TypeKey(colors, layering), key -> TrimOverlays.layered("trimsgalore_voided",
			DefaultVertexFormat.POSITION_TEX, RenderType.endPortal(), false, key.layering(), () -> {
				RenderSystem.setShader(() -> shader);
				RenderSystem.setShaderTexture(2, key.colors());
			}));
	}

	/** The color strip texture for {@code colors}, leased for this frame. */
	static ResourceLocation strip(float[] colors) {
		return colorTexture(colors);
	}

	private static ResourceLocation colorTexture(float[] colors) {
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
		ResourceLocation id = TrimsGalore.id("voided_colors/" + lease.id());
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
			image.setPixelRGBA(x, 0, PixelImage.abgrToArgb(key.texels[x]));
		}
		image.setPixelRGBA(VoidedColors.TIME_TEXEL, 0, PixelImage.abgrToArgb(time));
		if (reused) {
			texture.upload();
		} else {
			texture = new DynamicTexture(image);
			Minecraft.getInstance().getTextureManager().register(id, texture);
			STRIPS.put(id, texture);
		}
		STRIP_TIME.put(id, time);
		return id;
	}

	/** End of a client tick: ages the color strips ({@link LeasePool}). */
	public static void endTick() {
		STRIP_IDS.tick();
		VoidedProjected.endTick();
	}

	/**
	 * Vanilla's {@code GameTime} uniform freezes while a singleplayer pause screen is open (the advancements screen), so
	 * the strip carries the style clock's lead over it ({@link VoidedColors#timeTexel}). The texel is rewritten and the
	 * strip re-uploaded only when that changes: every frame while paused, never otherwise.
	 */
	private static void syncTime(ResourceLocation id, int time) {
		Integer held = STRIP_TIME.get(id);
		DynamicTexture texture = STRIPS.get(id);
		if (texture == null || texture.getPixels() == null || (held != null && held == time)) {
			return;
		}
		texture.getPixels().setPixelRGBA(VoidedColors.TIME_TEXEL, 0, PixelImage.abgrToArgb(time));
		texture.upload();
		STRIP_TIME.put(id, time);
	}
}
