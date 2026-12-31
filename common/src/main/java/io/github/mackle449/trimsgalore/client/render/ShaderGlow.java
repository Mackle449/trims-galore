package io.github.mackle449.trimsgalore.client.render;

import io.github.mackle449.trimsgalore.client.config.TrimsGaloreClientConfig;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexSorting;
import io.github.mackle449.trimsgalore.trim.ResolvedTrim;
import io.github.mackle449.trimsgalore.trim.StyleEffect;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ArmorMaterial;

/**
 * Glow under a shader pack. Packs light entities themselves, so a full-bright lightmap barely blooms (Complementary
 * even caps entity block light). While a pack is in use, the lit parts of a worn trim are drawn a second time,
 * additively, through the pack's {@code gbuffers_spidereyes} program, so those pixels get brighter and the pack's bloom
 * turns that into a halo. Which parts ({@link #pass}): a glowing trim's whole texture; else Gateway (any
 * animated_texture style) its whole texture, scaled by its light; Magmatic its whole trim, eased up to full on its hot spots
 * ({@link CustomTrimTextureCache.LavaGlowKey}); Twinkling its sparkle frame; Echoing its spreading blooms. A trim takes
 * one of these, never glow's pass and a style's. Voided blooms through its own route.
 *
 * <p>Vanilla's own {@code eyes} type adds color whatever the texture's alpha, so it can't be masked or faded. Hence our
 * type: {@code eyes} (its shader, which Iris swaps for the pack's spider-eyes program without being asked) with the blend
 * swapped for alpha-scaled additive, so texture alpha masks and fades the pass and the vertex alpha, the strength, sets
 * how much is added.
 *
 * <p>Without a pack in use nothing here draws or builds a texture: additive blending would change the vanilla look.
 * Render thread only.
 */
public final class ShaderGlow {
	/** The default share of the trim's own color a pass adds, 0..1. */
	public static final float DEFAULT_STRENGTH = TrimsGaloreClientConfig.DEFAULT_GLOW_STRENGTH;

	/** The configured base strength ({@code shaderGlowStrength}, clamped there): glow, sparkles, hot spots, blooms. */
	public static float strength() {
		return TrimsGaloreClientConfig.options().shaderGlowStrength();
	}

	/** What of a worn trim the pass covers. */
	public enum Part {
		NONE, TRIM, SPARKLES, HOT_SPOTS, BLOOMS
	}

	/** The pass a worn trim takes: what it covers and how strongly (0..1). */
	public record Pass(Part part, float strength) {
		public static final Pass NONE = new Pass(Part.NONE, 0f);
	}

	private static volatile Float strengthOverride;
	private static final long[] submitted = new long[Part.values().length];

	private ShaderGlow() {
	}

	/** Gateway's strength: glow's, scaled by the light it draws with (standard 11 of 15). */
	public static float lightStrength(int light) {
		return strength() * Mth.clamp(light, 0, StyleRenderer.MAX_LIGHT) / StyleRenderer.MAX_LIGHT;
	}

	/**
	 * The pass of a trim with the effective style effect {@code effect} (empty = unstyled) and glow flag, supposing a
	 * pack draws it. Glow covers the whole trim whatever the style, so no style adds to it.
	 */
	static Pass pass(Optional<StyleEffect> effect, boolean glow) {
		if (glow) {
			return new Pass(Part.TRIM, strength());
		}
		return effect.map(ShaderGlow::pass).orElse(Pass.NONE);
	}

	private static Pass pass(StyleEffect e) {
		if (e instanceof StyleEffect.Twinkling twinkling) {
			// Sparkles set to take world light (glow off) are not meant to shine.
			return twinkling.glow() ? new Pass(Part.SPARKLES, strength()) : Pass.NONE;
		}
		if (e instanceof StyleEffect.AnimatedTexture texture) {
			return texture.light() > 0 ? new Pass(Part.TRIM, lightStrength(texture.light())) : Pass.NONE;
		}
		if (e instanceof StyleEffect.Magmatic) {
			return new Pass(Part.HOT_SPOTS, strength());
		}
		if (e instanceof StyleEffect.Echoing) {
			return new Pass(Part.BLOOMS, strength());
		}
		if (e instanceof StyleEffect.Pulsing || e instanceof StyleEffect.Slime || e instanceof StyleEffect.EndPortal) {
			return Pass.NONE;
		}
		throw new IllegalStateException("Unknown style effect " + e);
	}

	/** Whether a worn trim layer that wants a pass gets it. */
	static boolean draws(IrisCompat.State iris, boolean wanted, boolean guiPreview, boolean shadowPass) {
		// GUI entity previews aren't drawn by the pack (no bloom there), and the shadow map needs only the trim itself.
		return wanted && iris == IrisCompat.State.PACK && !guiPreview && !shadowPass;
	}

	/**
	 * The pass to draw for this worn trim now: {@link Pass#NONE} without a pack, in a GUI preview or the shadow pass. Ask before building a mask, so nothing is built that won't draw.
	 */
	public static Pass passNow(ResolvedTrim trim) {
		IrisCompat.State iris = IrisCompat.state();
		if (iris != IrisCompat.State.PACK) {
			return Pass.NONE;
		}
		Pass pass = pass(StyleSettings.effect(trim), trim.glow());
		boolean gui = RenderSystem.getVertexSorting() == VertexSorting.ORTHOGRAPHIC_Z;
		if (!draws(iris, pass.part() != Part.NONE, gui, IrisCompat.renderingShadowPass())) {
			return Pass.NONE;
		}
		Float override = strengthOverride;
		float strength = override == null ? pass.strength() : pass.strength() * override / strength();
		return strength > 0f ? new Pass(pass.part(), Math.min(strength, 1f)) : Pass.NONE;
	}

	/**
	 * Draws the passes that draw from the trim's own texture or a mask of it (glow, Gateway, Magmatic), after the trim
	 * and with the same model and pose; {@code texture} is the trim layer's. Twinkling and Echoing draw theirs beside
	 * their overlay. Does nothing unless {@link #passNow} says so.
	 */
	public static void submitTrim(MultiBufferSource buffers, Model model, PoseStack poseStack, ResolvedTrim trim,
		ResourceLocation texture, ResourceLocation baseTexture, Optional<ArmorMaterial> armor) {
		Pass pass = passNow(trim);
		if (pass.part() == Part.TRIM) {
			submit(pass, buffers, model, poseStack, texture, 0xFFFFFF);
		} else if (pass.part() == Part.HOT_SPOTS) {
			LavaTrims.animated(trim.style(), trim.params()).flatMap(effect -> TrimOverlays.palette(trim, armor)
				.flatMap(palette -> LavaTrims.key(baseTexture, palette, LavaTrims.range(effect), effect)))
				.flatMap(key -> CustomTrimTextures.cache().getOrBuild(Minecraft.getInstance().getResourceManager(),
					new CustomTrimTextureCache.LavaGlowKey(key)))
				.ifPresent(mask -> submit(pass, buffers, model, poseStack, mask.textureLocation(), 0xFFFFFF));
		}
	}

	/** Draws {@code pass} (one {@link #passNow} returned) over {@code texture}, tinted {@code rgb}. */
	public static void submit(Pass pass, MultiBufferSource buffers, Model model, PoseStack poseStack, ResourceLocation texture,
		int rgb) {
		if (pass.part() == Part.NONE) {
			return;
		}
		submitted[pass.part().ordinal()]++;
		model.renderToBuffer(poseStack, buffers.getBuffer(type(texture)), StyleRenderer.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
			FastColor.ARGB32.red(rgb) / 255f, FastColor.ARGB32.green(rgb) / 255f, FastColor.ARGB32.blue(rgb) / 255f,
			Math.round(pass.strength() * 255) / 255f);
	}

	/** One type per texture: our bounded pools of runtime textures. */
	private static final Map<ResourceLocation, RenderType> TYPES = new HashMap<>();

	/** Strength 2 (armor, trim and overlays use 1), so the pass never loses the depth test to what it brightens. */
	private static RenderType type(ResourceLocation texture) {
		return TYPES.computeIfAbsent(texture, id -> IrisCompat.overTrim(TrimOverlays.layered("trimsgalore_shader_glow", RenderType.eyes(id), 2,
			() -> RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE)), id));
	}

	/**
	 * Test-only: another base strength, every style's scaling with it (0 = no pass); null = the shipped strengths.
	 */
	public static void overrideStrength(Float strength) {
		strengthOverride = strength;
	}

	/** Test-only: how many passes have been submitted. */
	public static long submitted() {
		long sum = 0;
		for (long count : submitted) {
			sum += count;
		}
		return sum;
	}

	/** Test-only: how many passes covering {@code part} have been submitted. */
	public static long submitted(Part part) {
		return submitted[part.ordinal()];
	}
}
