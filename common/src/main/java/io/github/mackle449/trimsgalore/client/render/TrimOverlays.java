package io.github.mackle449.trimsgalore.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat;
import io.github.mackle449.trimsgalore.client.render.overlay.OverlayMask;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.PatternSource;
import io.github.mackle449.trimsgalore.trim.ResolvedTrim;
import io.github.mackle449.trimsgalore.trim.StyleParams;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ArmorMaterial;

/**
 * Draws a style's {@link OverlayMask} as a second pass over the trim, everywhere the trim draws. The overlay frame
 * texture (white, alpha = intensity; see {@link CustomTrimTextureCache.OverlayKey}) is tinted by
 * {@link StyleRenderer#overlayTint} (twinkling: the palette's lightest shade; other overlays: palette
 * index 0) and drawn full-bright with translucent blending.
 *
 * <p>Render type: translucent, no custom shader. Items use vanilla's {@code entityTranslucentCull}. Worn armor uses
 * {@link #wornRenderType}: vanilla's {@code entityTranslucent} plus armor's view-offset layering, because the armor and
 * trim render types draw pulled toward the camera and a plain translucent pass loses the depth test against them
 * (nothing shows).
 *
 * <p>The worn pass itself ({@code submitWorn}) comes with C5 ({@link LaterLooks}).
 *
 * <p>The frame is {@code mask.frameAt(StyleRenderer.clientTime())}, the same clock pulsing uses, so armor, icons
 * and the dust icon stay in sync. Render thread only.
 */
public final class TrimOverlays {
	/** One render type per overlay texture id; ids are a bounded pool ({@link IdPool}), so this stays small. */
	private static final Map<ResourceLocation, RenderType> WORN_RENDER_TYPES = new HashMap<>();

	private TrimOverlays() {
	}

	/** {@code entityTranslucent} with armor's view-offset layering, sampling {@code texture}. */
	public static RenderType wornRenderType(ResourceLocation texture) {
		return WORN_RENDER_TYPES.computeIfAbsent(texture,
			id -> layered("trimsgalore_trim_overlay", RenderType.entityTranslucent(id), 1, () -> { }));
	}

	/**
	 * {@code base} pulled toward the camera by {@code strength} steps of vanilla's view-offset layering (armor and trims
	 * use 1), then {@code state} on top. {@code RenderType}'s constructor is public; vanilla's builder is not, and every
	 * piece of state but these two is {@code base}'s own.
	 */
	static RenderType layered(String name, RenderType base, int strength, Runnable state) {
		return layered(name, base.format(), base, true, strength, state);
	}

	/** As above with its own vertex {@code format} and sorting (Voided's type over the end portal's). */
	public static RenderType layered(String name, VertexFormat format, RenderType base, boolean sort, float strength, Runnable state) {
		float scale = 1f - strength / 4096f;
		return new RenderType(name, format, base.mode(), base.bufferSize(), false, sort, () -> {
			base.setupRenderState();
			RenderSystem.getModelViewStack().pushPose();
			RenderSystem.getModelViewStack().scale(scale, scale, scale);
			RenderSystem.applyModelViewMatrix();
			state.run();
		}, () -> {
			RenderSystem.getModelViewStack().popPose();
			RenderSystem.applyModelViewMatrix();
			base.clearRenderState();
		}) {
		};
	}

	/** The frame of {@code mask} to show now. */
	public static long frameNow(OverlayMask mask) {
		return mask.frameAt(StyleRenderer.clientTime());
	}

	/** The overlay's vertex color for a style and palette ({@link StyleRenderer#overlayTint}); index 0 if unstyled. */
	public static int color(OverlayMask mask, Optional<Holder<TrimStyle>> style, TrimPalette palette) {
		return color(mask, style, Optional.empty(), palette);
	}

	/** As {@link #color(OverlayMask, Optional, TrimPalette)} with the trim's params (the twinkling sparkle color). */
	public static int color(OverlayMask mask, Optional<Holder<TrimStyle>> style, Optional<StyleParams> params, TrimPalette palette) {
		if (mask.colored()) {
			return 0xFFFFFFFF; // the frame carries its own colors
		}
		return StyleSettings.effect(style, params).map(e -> StyleRenderer.overlayTint(e, palette))
			.orElse(0xFF000000 | palette.color(0));
	}

	/**
	 * The palette a worn trim draws with, read as colors (Ref palettes are read from resources; a design's takes the
	 * armor's darker variant, {@link BlendPaletteResolver#refPalette}).
	 */
	public static Optional<TrimPalette> palette(ResolvedTrim trim, Optional<ArmorMaterial> armor) {
		if (trim.palette() instanceof PaletteSource.Ref ref) {
			return trim.pattern() instanceof PatternSource.Design
				? BlendPaletteResolver.refPalette(ref.paletteId(), armor)
				: BlendPaletteResolver.palette(ref.paletteId());
		}
		if (trim.palette() instanceof PaletteSource.Colors colors) {
			return Optional.of(colors.palette());
		}
		if (trim.palette() instanceof PaletteSource.Blend blend) {
			return BlendPaletteResolver.resolve(blend.composition(), armor);
		}
		throw new IllegalStateException("Unknown palette source " + trim.palette());
	}
}
