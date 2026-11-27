package io.github.mackle449.trimsgalore.client.model;

import io.github.mackle449.trimsgalore.client.render.ArmorTrimTextures;
import io.github.mackle449.trimsgalore.client.render.BlendPaletteResolver;
import io.github.mackle449.trimsgalore.client.render.CustomTrimTextureCache;
import io.github.mackle449.trimsgalore.client.render.ItemTrimLayers;
import io.github.mackle449.trimsgalore.client.render.LavaTrims;
import io.github.mackle449.trimsgalore.client.render.StyleRenderer;
import io.github.mackle449.trimsgalore.client.render.TrimOverlays;
import io.github.mackle449.trimsgalore.client.render.SpecialPresets;
import io.github.mackle449.trimsgalore.client.render.echoing.EchoingTrims;
import io.github.mackle449.trimsgalore.client.render.slime.SlimeTrims;
import io.github.mackle449.trimsgalore.client.render.overlay.OverlayMask;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.StyleParams;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import net.minecraft.core.Holder;
import io.github.mackle449.trimsgalore.client.render.voided.VoidedRenderer;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import io.github.mackle449.trimsgalore.trim.TrimStyleComponent;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import io.github.mackle449.trimsgalore.trim.TunedDust;
import java.util.Optional;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBakedItemModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.item.ModelRenderProperties;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4fc;

/**
 * Wraps the {@code trimming_dust} item model: a dust with a resolvable composition draws vanilla's redstone
 * texture (read from resources at runtime) recolored with its blended palette (tuned dust: its own palette; special
 * dust: its style's preset palette; plain dust: the grayscale trim key ramp, never vanilla's red). Every
 * style layer reads the dust's own params ({@link #params}: tuned dust, incl. a modified special dust), so e.g. a
 * Voided dust anchored to the armor draws its stars fixed to the icon (the item path writes the icon's UVs).
 */
public final class TrimmingDustItemModel extends WrapperBakedItemModel {
	/** The vanilla texture reskinned (resolved as {@code textures/item/redstone.png}); never copied into this repo. */
	public static final Identifier SOURCE_TEXTURE = Identifier.withDefaultNamespace("item/redstone");

	private final ModelRenderProperties baseProperties;
	private final Matrix4fc baseTransform;

	public TrimmingDustItemModel(ItemModel wrapped, ModelRenderProperties baseProperties, Matrix4fc baseTransform) {
		super(wrapped);
		this.baseProperties = baseProperties;
		this.baseTransform = baseTransform;
	}

	/**
	 * The icon palette for a dust stack (no armor overrides): its tuned colors, its blend, or for special dust (a style,
	 * no composition) the style's preset palette ({@link SpecialPresets}); a dust with none of these (plain dust in the
	 * creative tab, glow-only dust) or whose palette can't be read is grayscale ({@link #orGray}), never vanilla's red.
	 */
	public static Optional<TrimPalette> iconPalette(ItemStack stack) {
		return Optional.of(orGray(ownPalette(stack), () -> BlendPaletteResolver.palette(ArmorTrimTextures.BASE_PALETTE)));
	}

	private static Optional<TrimPalette> ownPalette(ItemStack stack) {
		TunedDust tuned = stack.get(TrimsGaloreComponents.TUNED);
		if (tuned != null && tuned.palette().isPresent()) {
			return tuned.palette();
		}
		DustComposition composition = stack.get(TrimsGaloreComponents.DUST);
		return composition != null
			? BlendPaletteResolver.resolve(composition, Optional.empty())
			: SpecialPresets.palette(new PaletteSource.None(), style(stack));
	}

	/**
	 * The dust's own palette, else the grayscale key ramp the trim textures are drawn in (vanilla's {@code trim_base}
	 * palette, read at runtime: {@code base}), else the built-in grays {@link ArmorTrimTextures#GRAY_PALETTE}. Pure.
	 */
	public static TrimPalette orGray(Optional<TrimPalette> own, java.util.function.Supplier<Optional<TrimPalette>> base) {
		return own.or(base).orElse(ArmorTrimTextures.GRAY_PALETTE);
	}

	/** A dust's style params: tuned dust's own (clamped to its style), else none (the style's defaults and special preset). */
	public static Optional<StyleParams> params(ItemStack stack) {
		TunedDust tuned = stack.get(TrimsGaloreComponents.TUNED);
		Optional<Holder<TrimStyle>> style = style(stack);
		if (tuned == null || style.isEmpty() || !style.get().isBound()) {
			return Optional.empty();
		}
		return StyleParams.sanitize(tuned.params(), style.get().value().params());
	}

	/** Palette None for special dust (no composition, not tuned), else its colors. */
	private static PaletteSource source(ItemStack stack, TrimPalette colors) {
		return TunedDust.isSpecial(stack) ? new PaletteSource.None() : new PaletteSource.Colors(colors);
	}

	private static Optional<Holder<TrimStyle>> style(ItemStack stack) {
		return Optional.ofNullable(stack.get(TrimsGaloreComponents.STYLE)).flatMap(TrimStyleComponent::style);
	}

	/** The dust's style look (the whole icon takes it); {@link StyleRenderer.Look#NONE} if unstyled. */
	public static StyleRenderer.Look iconLook(ItemStack stack) {
		TrimStyleComponent style = stack.get(TrimsGaloreComponents.STYLE);
		return style == null ? StyleRenderer.Look.NONE : StyleRenderer.look(style.style(), params(stack), style.glow());
	}

	/**
	 * The dust's style overlay (twinkling), drawn over the whole icon; empty if none. {@code colors} is the icon's palette
	 * ({@link #iconPalette}), which random and under sparkle colors are taken from.
	 */
	public static Optional<OverlayMask> iconOverlay(ItemStack stack, TrimPalette colors) {
		return StyleRenderer.overlay(source(stack, colors), style(stack), params(stack), Optional.of(colors));
	}

	@Override
	public void update(ItemStackRenderState state, ItemStack stack, ItemModelResolver resolver,
		ItemDisplayContext displayContext, ClientLevel level, ItemOwner owner, int seed) {
		Optional<TrimPalette> palette = iconPalette(stack);
		if (palette.isEmpty()) {
			wrapped.update(state, stack, resolver, displayContext, level, owner, seed);
			return;
		}
		TrimPalette colors = palette.get();
		Optional<Holder<TrimStyle>> style = style(stack);
		// Special dust has no composition: palette None (its colors above are the preset's), so the style's preset
		// settings apply below.
		PaletteSource source = source(stack, colors);
		Optional<StyleParams> params = params(stack);
		// Voided: the redstone shape's texels show the end portal sky in palette shades.
		if (VoidedRenderer.isVoided(style) && VoidedRenderer.appendItemLayer(state, SOURCE_TEXTURE, colors,
			VoidedRenderer.settings(source, style, params), baseProperties, baseTransform, displayContext)) {
			return;
		}
		// Echoing: the redstone shape shows the lit sculk frame plus its full-bright specks.
		Optional<CustomTrimTextureCache.EchoKey> echoBase = EchoingTrims.key(SOURCE_TEXTURE, style, params, palette, false);
		if (echoBase.isPresent() && ItemTrimLayers.appendTexture(state, stack, echoBase.get(), iconLook(stack), baseProperties, baseTransform, displayContext)) {
			EchoingTrims.key(SOURCE_TEXTURE, style, params, palette, true).ifPresent(glow ->
				ItemTrimLayers.appendOverlay(state, SOURCE_TEXTURE, glow, 0xFFFFFFFF, baseProperties, baseTransform, displayContext));
			return;
		}
		// Slime: the redstone shape recolored by the scrolling gradient.
		Optional<CustomTrimTextureCache.SlimeKey> slime = SlimeTrims.key(SOURCE_TEXTURE, source, style, params, palette, CustomTrimTextureCache.Kind.DUST_ICON);
		if (slime.isPresent() && ItemTrimLayers.appendTexture(state, stack, slime.get(), iconLook(stack), baseProperties, baseTransform, displayContext)) {
			return;
		}
		// Magmatic / gateway: the icon's pixels are recolored from this frame (alpha of the vanilla icon = the shape);
		// else the palette, pulsed (see StyleRenderer#pulsedPalette).
		CustomTrimTextureCache.TextureKey key = LavaTrims.animated(source, style, params)
			.<CustomTrimTextureCache.TextureKey>flatMap(effect -> LavaTrims.key(SOURCE_TEXTURE, colors, LavaTrims.range(effect), effect).map(k -> k))
			.orElseGet(() -> new CustomTrimTextureCache.Key(SOURCE_TEXTURE, StyleRenderer.pulsedPalette(style, params, source, colors),
				CustomTrimTextureCache.Kind.DUST_ICON));
		if (ItemTrimLayers.appendTexture(state, stack, key, iconLook(stack), baseProperties, baseTransform, displayContext)) {
			iconOverlay(stack, colors).ifPresent(mask -> ItemTrimLayers.appendOverlay(state, SOURCE_TEXTURE, mask,
				TrimOverlays.color(mask, style, params, colors), baseProperties, baseTransform, displayContext));
			return;
		}
		wrapped.update(state, stack, resolver, displayContext, level, owner, seed);
	}
}
