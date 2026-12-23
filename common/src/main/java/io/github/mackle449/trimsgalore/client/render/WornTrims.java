package io.github.mackle449.trimsgalore.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.client.render.slime.SlimeTrims;
import io.github.mackle449.trimsgalore.trim.PatternSource;
import io.github.mackle449.trimsgalore.trim.ResolvedTrim;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import io.github.mackle449.trimsgalore.trim.TrimResolver;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.armortrim.ArmorTrim;
import net.minecraft.world.item.armortrim.TrimMaterial;
import net.minecraft.world.item.armortrim.TrimPattern;

/**
 * A {@code trimsgalore:trim} on worn armor, where vanilla would draw its own trim. The two loaders' armor layer mixins
 * call this (their signatures differ). Twinkling, Echoing and glow (B5) and Voided (B6) draw as the plain trim for now.
 * Render thread only.
 */
public final class WornTrims {
	/** Stands in for {@code minecraft:trim} so the layer reaches its trim call, which the mixin replaces; never drawn. */
	public static final ArmorTrim SENTINEL = new ArmorTrim(
		Holder.direct(new TrimMaterial("custom", Items.AIR.builtInRegistryHolder(), 0f, Map.of(), Component.empty())),
		Holder.direct(new TrimPattern(TrimsGalore.id("design"), Items.AIR.builtInRegistryHolder(), Component.empty(), false)));

	/** Vanilla's decal render type is not memoized; one per texture id (a bounded set: {@link IdPool} and patterns). */
	private static final Map<ResourceLocation, RenderType> DECALS = new HashMap<>();

	private WornTrims() {
	}

	/** Our trim of a stack; null leaves the stack on the untouched vanilla path. */
	public static ResolvedTrim of(ItemStack stack) {
		return stack.has(TrimsGaloreComponents.TRIM.get()) ? TrimResolver.resolve(stack).orElse(null) : null;
	}

	/** Draws the trim layer of one armor piece. */
	public static void draw(ResolvedTrim trim, Holder<ArmorMaterial> armor, PoseStack poseStack, MultiBufferSource buffers,
		int packedLight, Model model, boolean leggings) {
		ResourceLocation texture = texture(trim, armor, leggings);
		if (texture == null) {
			return;
		}
		boolean decal = trim.pattern() instanceof PatternSource.Vanilla vanilla && vanilla.pattern().value().decal();
		RenderType type = decal ? DECALS.computeIfAbsent(texture, RenderType::createArmorDecalCutoutNoCull)
			: RenderType.armorCutoutNoCull(texture);
		// The style's own light (magmatic, gateway); glow joins in B5.
		if (trim.style().isPresent()) {
			packedLight = StyleRenderer.look(trim.style(), trim.params(), false).light(packedLight);
		}
		model.renderToBuffer(poseStack, buffers.getBuffer(type), packedLight, OverlayTexture.NO_OVERLAY);
	}

	/** The texture to draw the trim with now; null = nothing can be drawn (a design whose texture can't be built). */
	private static ResourceLocation texture(ResolvedTrim trim, Holder<ArmorMaterial> armor, boolean leggings) {
		ResourceManager resources = Minecraft.getInstance().getResourceManager();
		CustomTrimTextureCache cache = CustomTrimTextures.cache();
		ResourceLocation base = ArmorTrimTextures.baseTexture(trim, leggings);
		Optional<Holder<ArmorMaterial>> on = Optional.of(armor);
		// Styles and designs read every palette kind as colors; a special trim's is its preset palette (SpecialPresets).
		Optional<TrimPalette> colors = trim.style().isPresent() || trim.pattern() instanceof PatternSource.Design
			? TrimOverlays.palette(trim, on) : Optional.empty();
		// Slime: the trim texture recolored by the scrolling gradient.
		Optional<CustomTrimTextureCache.Entry> styled = SlimeTrims
			.key(base, trim.palette(), trim.style(), trim.params(), colors, CustomTrimTextureCache.Kind.TRIM)
			.flatMap(key -> cache.getOrBuild(resources, key));
		// Magmatic / gateway: the trim texture is this frame's recolor (palette-specific); else as below.
		if (styled.isEmpty()) {
			styled = LavaTrims.animated(trim.palette(), trim.style(), trim.params()).flatMap(effect -> colors
				.flatMap(palette -> LavaTrims.key(base, palette, LavaTrims.range(effect), effect))
				.flatMap(key -> cache.getOrBuild(resources, key)));
		}
		// Pulsing: the palette read as colors (a Ref too), slid toward its darkest color for now.
		if (styled.isEmpty() && StyleRenderer.isPulsing(trim.style())) {
			styled = colors
				.map(palette -> StyleRenderer.paletteKey(base, trim.style(), trim.params(), trim.palette(), palette,
					CustomTrimTextureCache.Kind.TRIM))
				.flatMap(key -> cache.getOrBuild(resources, key));
		}
		if (styled.isPresent()) {
			return styled.get().textureLocation();
		}
		if (trim.pattern() instanceof PatternSource.Design) {
			// A generated base has no resource texture: plain gray if the palette can't be read.
			return cache.getOrBuild(resources, base, colors.orElse(ArmorTrimTextures.GRAY_PALETTE))
				.map(CustomTrimTextureCache.Entry::textureLocation).orElse(null);
		}
		return ArmorTrimTextures.select(
			trim.palette(),
			paletteId -> BlendPaletteResolver.palette(paletteId)
				.flatMap(palette -> cache.getOrBuild(resources, base, palette))
				.map(CustomTrimTextureCache.Entry::textureLocation)
				.orElseGet(() -> TrimAtlas.png(base)),
			custom -> cache.getOrBuild(resources, base, custom).map(CustomTrimTextureCache.Entry::textureLocation),
			composition -> BlendPaletteResolver.resolve(composition, on),
			SpecialPresets.palette(trim.palette(), trim.style()),
			// The vanilla texture as it is: already in the gray key palette.
			() -> TrimAtlas.png(base));
	}
}
