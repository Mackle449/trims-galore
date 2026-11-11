package io.github.mackle449.trimsgalore.client.model;

import io.github.mackle449.trimsgalore.client.render.ArmorTrimTextures;
import io.github.mackle449.trimsgalore.client.render.BlendPaletteResolver;
import io.github.mackle449.trimsgalore.client.render.CustomTrimTextureCache;
import io.github.mackle449.trimsgalore.client.render.ItemTrimLayers;
import io.github.mackle449.trimsgalore.client.render.LavaTrims;
import io.github.mackle449.trimsgalore.client.render.StyleRenderer;
import io.github.mackle449.trimsgalore.client.render.TrimOverlays;
import io.github.mackle449.trimsgalore.client.render.echoing.EchoingTrims;
import io.github.mackle449.trimsgalore.client.render.slime.SlimeTrims;
import io.github.mackle449.trimsgalore.client.render.overlay.OverlayMask;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import net.minecraft.core.Holder;
import io.github.mackle449.trimsgalore.client.render.voided.VoidedRenderer;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import io.github.mackle449.trimsgalore.trim.TrimStyleComponent;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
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
 * texture (read from resources at runtime) recolored with its blended palette; anything else falls through to the
 * static placeholder model.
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

	/** The icon palette for a dust stack (no armor overrides); empty falls back to the placeholder. */
	public static Optional<TrimPalette> iconPalette(ItemStack stack) {
		DustComposition composition = stack.get(TrimsGaloreComponents.DUST);
		return composition == null ? Optional.empty() : BlendPaletteResolver.resolve(composition, Optional.empty());
	}

	/** The dust's style look (the whole icon takes it); {@link StyleRenderer.Look#NONE} if unstyled. */
	public static StyleRenderer.Look iconLook(ItemStack stack) {
		return StyleRenderer.look(Optional.ofNullable(stack.get(TrimsGaloreComponents.STYLE)).map(TrimStyleComponent::style));
	}

	/** The dust's style overlay (twinkling), drawn over the whole icon; empty if none. */
	public static Optional<OverlayMask> iconOverlay(ItemStack stack) {
		TrimStyleComponent style = stack.get(TrimsGaloreComponents.STYLE);
		return StyleRenderer.overlay(Optional.ofNullable(style).map(TrimStyleComponent::style));
	}

	@Override
	public void update(ItemStackRenderState state, ItemStack stack, ItemModelResolver resolver,
		ItemDisplayContext displayContext, ClientLevel level, ItemOwner owner, int seed) {
		Optional<TrimPalette> palette = iconPalette(stack);
		// Voided: the redstone shape's texels show the end portal sky (palette shades; vanilla colors if uncolored).
		TrimStyleComponent styleComponent = stack.get(TrimsGaloreComponents.STYLE);
		if (styleComponent != null && VoidedRenderer.isVoided(Optional.of(styleComponent.style()))
			&& (palette.isPresent() || stack.get(TrimsGaloreComponents.DUST) == null)
			&& VoidedRenderer.appendItemLayer(state, SOURCE_TEXTURE, palette,
				VoidedRenderer.brightness(Optional.of(styleComponent.style())), baseProperties, baseTransform, displayContext)) {
			return;
		}
		// Echoing: the redstone shape shows the lit sculk frame plus its full-bright specks (the sculk's own colors when
		// the dust is uncolored: a style, no composition).
		if (styleComponent != null && (palette.isPresent() || stack.get(TrimsGaloreComponents.DUST) == null)) {
			Optional<Holder<TrimStyle>> echoStyle = Optional.of(styleComponent.style());
			PaletteSource echoSource = palette.<PaletteSource>map(PaletteSource.Colors::new).orElseGet(PaletteSource.None::new);
			Optional<CustomTrimTextureCache.EchoKey> echoBase = EchoingTrims.key(SOURCE_TEXTURE, echoSource, echoStyle, palette, false);
			if (echoBase.isPresent() && ItemTrimLayers.appendTexture(state, stack, echoBase.get(), iconLook(stack), baseProperties, baseTransform, displayContext)) {
				EchoingTrims.key(SOURCE_TEXTURE, echoSource, echoStyle, palette, true).ifPresent(glow ->
					ItemTrimLayers.appendOverlay(state, SOURCE_TEXTURE, glow, 0xFFFFFFFF, baseProperties, baseTransform, displayContext));
				return;
			}
		}
		// Slime: the redstone shape recolored by the scrolling gradient (rainbow when the dust is uncolored).
		if (styleComponent != null && (palette.isPresent() || stack.get(TrimsGaloreComponents.DUST) == null)) {
			PaletteSource slimeSource = palette.<PaletteSource>map(PaletteSource.Colors::new).orElseGet(PaletteSource.None::new);
			Optional<CustomTrimTextureCache.SlimeKey> slime = SlimeTrims.key(SOURCE_TEXTURE, slimeSource,
				Optional.of(styleComponent.style()), palette, CustomTrimTextureCache.Kind.DUST_ICON);
			if (slime.isPresent() && ItemTrimLayers.appendTexture(state, stack, slime.get(), iconLook(stack), baseProperties, baseTransform, displayContext)) {
				return;
			}
		}
		// Pulsing draws the icon with the palette slid toward its darkest color (see StyleRenderer#shiftPalette).
		Optional<TrimPalette> shifted = palette.map(p -> StyleRenderer.shiftedPalette(
			Optional.ofNullable(stack.get(TrimsGaloreComponents.STYLE)).map(TrimStyleComponent::style), p));
		Optional<io.github.mackle449.trimsgalore.trim.StyleEffect.Animated> lava = LavaTrims.animated(
			Optional.ofNullable(stack.get(TrimsGaloreComponents.STYLE)).map(TrimStyleComponent::style));
		// Magmatic: the icon's pixels are recolored from the lava frame (alpha of the vanilla icon = the shape).
		CustomTrimTextureCache.TextureKey key = palette.<CustomTrimTextureCache.TextureKey>map(p -> lava
				.<CustomTrimTextureCache.TextureKey>flatMap(effect -> LavaTrims.key(SOURCE_TEXTURE, p, effect).map(k -> k))
				.orElseGet(() -> new CustomTrimTextureCache.Key(SOURCE_TEXTURE, shifted.get(), CustomTrimTextureCache.Kind.DUST_ICON)))
			.orElse(null);
		// Uncolored dust (a style, no composition): the redstone shape filled with the lava's own pixels.
		if (key == null && stack.get(TrimsGaloreComponents.DUST) == null) {
			key = lava.filter(effect -> stack.get(TrimsGaloreComponents.STYLE).style().value().uncolored())
				.flatMap(effect -> LavaTrims.rawKey(SOURCE_TEXTURE, effect))
				.orElse(null);
		}
		// Uncolored pulsing dust: the rainbow of the current hue, pulsed.
		if (key == null && stack.get(TrimsGaloreComponents.DUST) == null && styleComponent != null
			&& StyleRenderer.isPulsing(Optional.of(styleComponent.style())) && styleComponent.style().value().uncolored()) {
			key = new CustomTrimTextureCache.Key(SOURCE_TEXTURE, StyleRenderer.pulsedPalette(Optional.of(styleComponent.style()),
				new PaletteSource.None(), ArmorTrimTextures.GRAY_PALETTE), CustomTrimTextureCache.Kind.DUST_ICON);
		}
		if (key != null && ItemTrimLayers.appendTexture(state, stack, key,
			iconLook(stack), baseProperties, baseTransform, displayContext)) {
			// Overlays (twinkling) need a palette; uncolored dust is magmatic, which has none.
			palette.ifPresent(p -> iconOverlay(stack).ifPresent(mask -> ItemTrimLayers.appendOverlay(state, SOURCE_TEXTURE, mask,
				TrimOverlays.color(Optional.ofNullable(stack.get(TrimsGaloreComponents.STYLE)).map(TrimStyleComponent::style), p),
				baseProperties, baseTransform, displayContext)));
			return;
		}
		wrapped.update(state, stack, resolver, displayContext, level, owner, seed);
	}
}
