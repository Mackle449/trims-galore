package io.github.mackle449.trimsgalore.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.client.render.ArmorTrimTextures;
import io.github.mackle449.trimsgalore.client.render.BlendPaletteResolver;
import io.github.mackle449.trimsgalore.client.render.CustomTrimTextureCache;
import io.github.mackle449.trimsgalore.client.render.CustomTrimTextures;
import io.github.mackle449.trimsgalore.client.render.ArmorTrimRenderTypes;
import io.github.mackle449.trimsgalore.client.render.LavaTrims;
import io.github.mackle449.trimsgalore.client.render.ShaderGlow;
import io.github.mackle449.trimsgalore.client.render.StyleRenderer;
import io.github.mackle449.trimsgalore.client.render.TrimOverlays;
import io.github.mackle449.trimsgalore.client.render.echoing.EchoingTrims;
import io.github.mackle449.trimsgalore.client.render.slime.SlimeTrims;
import io.github.mackle449.trimsgalore.client.render.voided.VoidedRenderer;
import io.github.mackle449.trimsgalore.trim.PatternSource;
import io.github.mackle449.trimsgalore.trim.ResolvedTrim;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import io.github.mackle449.trimsgalore.trim.TrimResolver;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.trim.MaterialAssetGroup;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import net.minecraft.world.item.equipment.trim.TrimPattern;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Why: vanilla reads only {@code minecraft:trim} and draws trims from its atlas, built from registry patterns and
 * materials; there is no data or API route to render {@code trimsgalore:trim} (custom palettes) on worn armor, so
 * three minimal MixinExtras wraps in {@code renderLayers} substitute our resolved trim: the stack's trim, the atlas
 * sprite lookup (skipped) and the trim layer's {@code submitModel}, which draws our own texture with the trim
 * style's light and submits the style's overlay pass right after the trim (no API exposes those per layer or adds a
 * pass to it); glowing, gateway and magmatic trims also get the shader-pack pass ({@code ShaderGlow}) there. Magmatic
 * trims' texture is the lava-recolored frame, Echoing trims' the sculk frame (its overlay goes through the same
 * overlay call, which also receives the entity's render state, so no extra mixin finds the wearer). A drawn design
 * takes the same wraps with a generated base texture. A Voided trim replaces the trim submit with its end-portal
 * texel mesh ({@code VoidedRenderer}). Stacks without our component never touch the shared ref, so they take the
 * untouched vanilla path.
 */
@Mixin(EquipmentLayerRenderer.class)
public class EquipmentLayerRendererMixin {
	private static final String RENDER_LAYERS = "renderLayers(Lnet/minecraft/client/resources/model/EquipmentClientInfo$LayerType;"
		+ "Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;"
		+ "Lnet/minecraft/world/item/ItemStack;Lcom/mojang/blaze3d/vertex/PoseStack;"
		+ "Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/resources/Identifier;II)V";

	/** The synthetic material's asset; never looked up because the sprite wrap below bypasses vanilla. */
	private static final TrimMaterial SENTINEL_MATERIAL =
		new TrimMaterial(MaterialAssetGroup.create("trimsgalore_custom"), Component.empty());

	private static boolean loggedFallback;

	/** Pattern on the synthetic trim of a drawn design; its texture is never looked up (the sprite wrap bypasses vanilla). */
	private static final Holder<TrimPattern> SENTINEL_PATTERN =
		Holder.direct(new TrimPattern(TrimsGalore.id("design"), Component.empty(), false));

	@WrapOperation(
		method = RENDER_LAYERS,
		at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/item/ItemStack;get(Lnet/minecraft/core/component/DataComponentType;)Ljava/lang/Object;"))
	private Object trimsgalore$resolveTrim(
		ItemStack stack, DataComponentType<?> type, Operation<Object> original,
		@Share("trimsgalore$resolved") LocalRef<ResolvedTrim> resolved
	) {
		if (type == DataComponents.TRIM && stack.has(TrimsGaloreComponents.TRIM.get())) {
			ResolvedTrim trim = TrimResolver.resolve(stack).orElse(null);
			if (trim == null) {
				return null; // a hidden drawing: plain armor, not a vanilla trim under it
			}
			resolved.set(trim);
			Holder<TrimPattern> pattern = switch (trim.pattern()) {
				case PatternSource.Vanilla vanilla -> vanilla.pattern();
				case PatternSource.Design design -> SENTINEL_PATTERN;
			};
			return new ArmorTrim(Holder.direct(SENTINEL_MATERIAL), pattern);
		}
		return original.call(stack, type);
	}

	/** {@code Function.apply} ordinal 1 is the trim sprite lookup (0: the armor layers' textures). Ours has none. */
	@WrapOperation(
		method = RENDER_LAYERS,
		at = @At(value = "INVOKE", ordinal = 1,
			target = "Ljava/util/function/Function;apply(Ljava/lang/Object;)Ljava/lang/Object;"))
	private Object trimsgalore$noTrimSprite(
		Function<Object, Object> lookup, Object key, Operation<Object> original,
		@Share("trimsgalore$resolved") LocalRef<ResolvedTrim> resolved
	) {
		return resolved.get() == null ? original.call(lookup, key) : null;
	}

	/** The texture our trim draws with on this layer: the trim's own picture, its palette and style applied. */
	@Unique
	private static Identifier trimsgalore$trimTexture(ResolvedTrim trim, EquipmentClientInfo.LayerType layerType,
		ResourceKey<EquipmentAsset> assetKey) {
		Minecraft minecraft = Minecraft.getInstance();
		Identifier base = ArmorTrimTextures.baseTexture(trim, layerType);
		// Styles and designs read every palette kind as colors.
		Optional<TrimPalette> colors = trim.style().isPresent() || trim.pattern() instanceof PatternSource.Design
			? TrimOverlays.palette(trim, Optional.of(assetKey.identifier())) : Optional.empty();
		// Echoing: the lit sculk frame (ranks onto the palette).
		Optional<Identifier> echo = EchoingTrims.wornBaseKey(trim, base, Optional.of(assetKey.identifier()))
			.flatMap(echoKey -> CustomTrimTextures.cache().getOrBuild(minecraft.getResourceManager(), echoKey))
			.map(CustomTrimTextureCache.Entry::textureLocation);
		if (echo.isPresent()) {
			return echo.get();
		}
		// Slime: the trim texture recolored by the scrolling gradient.
		Optional<Identifier> slime = SlimeTrims.key(base, trim.style(), trim.params(), colors,
				CustomTrimTextureCache.Kind.TRIM)
			.flatMap(slimeKey -> CustomTrimTextures.cache().getOrBuild(minecraft.getResourceManager(), slimeKey))
			.map(CustomTrimTextureCache.Entry::textureLocation);
		if (slime.isPresent()) {
			return slime.get();
		}
		// Magmatic / gateway: the trim texture is this frame's recolor (palette-specific); else as below.
		Optional<Identifier> lava = LavaTrims.animated(trim.style(), trim.params()).flatMap(effect -> colors
			.flatMap(palette -> LavaTrims.key(base, palette, LavaTrims.range(effect), effect))
			.flatMap(lavaKey -> CustomTrimTextures.cache().getOrBuild(minecraft.getResourceManager(), lavaKey))
			.map(CustomTrimTextureCache.Entry::textureLocation));
		if (lava.isPresent()) {
			return lava.get();
		}
		// Pulsing: the palette read as colors (a Ref too), slid toward its darkest color for now.
		Optional<Identifier> pulsed = StyleRenderer.isPulsing(trim.style())
			? colors
				.map(palette -> StyleRenderer.paletteKey(base, trim.style(), trim.params(), palette,
					CustomTrimTextureCache.Kind.TRIM))
				.flatMap(pulseKey -> CustomTrimTextures.cache().getOrBuild(minecraft.getResourceManager(), pulseKey))
				.map(CustomTrimTextureCache.Entry::textureLocation)
			: Optional.empty();
		if (pulsed.isPresent()) {
			return pulsed.get();
		}
		// Vanilla's gray key palette maps the base onto itself, so the plain base file is the fallback.
		Identifier plain = base.withPath(p -> "textures/" + p + ".png");
		Function<TrimPalette, Optional<Identifier>> paint = palette -> CustomTrimTextures.cache()
			.getOrBuild(minecraft.getResourceManager(), base, palette).map(CustomTrimTextureCache.Entry::textureLocation);
		if (trim.pattern() instanceof PatternSource.Design) {
			// A generated base has no resource texture: every palette kind is read as colors (plain gray if the palette
			// can't be read).
			return paint.apply(colors.orElse(ArmorTrimTextures.GRAY_PALETTE)).orElse(plain);
		}
		return ArmorTrimTextures.select(
			trim.palette(),
			BlendPaletteResolver::palette,
			paint,
			composition -> BlendPaletteResolver.resolve(composition, Optional.of(assetKey.identifier())),
			() -> {
				if (!loggedFallback) {
					loggedFallback = true;
					TrimsGalore.LOGGER.debug("Custom trim texture for {} unavailable; using its plain gray base", base);
				}
				return plain;
			});
	}

	/**
	 * The trim layer's submit ({@code submitModel} ordinal 2 in {@code renderLayers}: 0 is the armor layers' loop,
	 * 1 their glint). Ours draws with our texture, full-bright if glow is on, over its style's own look; then its
	 * overlay pass, if it has one (twinkling). Vanilla trims pass their arguments through unchanged.
	 */
	@WrapOperation(
		method = RENDER_LAYERS,
		at = @At(value = "INVOKE", ordinal = 2,
			target = "Lnet/minecraft/client/renderer/OrderedSubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;"
				+ "Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/rendertype/RenderType;"
				+ "IIILnet/minecraft/client/renderer/texture/TextureAtlasSprite;I"
				+ "Lnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V"))
	private void trimsgalore$styleTrimLayer(
		OrderedSubmitNodeCollector collector, Model<?> model, Object state, PoseStack poseStack, RenderType renderType,
		int packedLight, int packedOverlay, int color, TextureAtlasSprite sprite, int outlineColor,
		ModelFeatureRenderer.CrumblingOverlay crumbling, Operation<Void> original,
		@Share("trimsgalore$resolved") LocalRef<ResolvedTrim> resolved,
		@Local(argsOnly = true) EquipmentClientInfo.LayerType layerType,
		@Local(argsOnly = true) ResourceKey<EquipmentAsset> assetKey,
		@Local(argsOnly = true) SubmitNodeCollector submits
	) {
		ResolvedTrim trim = resolved.get();
		if (trim == null) {
			original.call(collector, model, state, poseStack, renderType, packedLight, packedOverlay, color, sprite, outlineColor,
				crumbling);
			return;
		}
		// Voided: the trim's texels become an end-portal mesh drawn instead of the trim layer (falls back if unavailable).
		if (VoidedRenderer.isVoided(trim.style())) {
			Optional<TrimPalette> palette = TrimOverlays.palette(trim, Optional.of(assetKey.identifier()));
			if (palette.isPresent() && VoidedRenderer.submitWorn(submits, collector, model, state, poseStack, palette.get(),
				VoidedRenderer.settings(trim.style(), trim.params()), ArmorTrimTextures.baseTexture(trim, layerType))) {
				return;
			}
		}
		if (trim.style().isPresent() || trim.glow()) {
			packedLight = StyleRenderer.look(trim.style(), trim.params(), trim.glow()).light(packedLight);
		}
		Identifier texture = trimsgalore$trimTexture(trim, layerType, assetKey);
		boolean decal = trim.pattern() instanceof PatternSource.Vanilla vanilla && vanilla.pattern().value().decal();
		original.call(collector, model, state, poseStack, ArmorTrimRenderTypes.of(texture, decal), packedLight, packedOverlay,
			color, null, outlineColor, crumbling);
		// Under a shader pack the lightmap alone barely blooms: glowing, gateway and magmatic trims add an emissive pass
		// (no pack: nothing; twinkling and echoing add theirs with their overlay).
		ShaderGlow.submitTrim(collector, model, state, poseStack, trim, texture,
			ArmorTrimTextures.baseTexture(trim, layerType), Optional.of(assetKey.identifier()));
		if (trim.style().isPresent()) {
			TrimOverlays.submitWorn(collector, model, state, poseStack, trim,
				ArmorTrimTextures.baseTexture(trim, layerType),
				Optional.of(assetKey.identifier()), outlineColor);
		}
	}
}
