package io.github.mackle449.trimsgalore.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.mackle449.trimsgalore.client.render.echoing.EchoingTrims;
import io.github.mackle449.trimsgalore.client.render.slime.SlimeTrims;
import io.github.mackle449.trimsgalore.client.render.voided.VoidedRenderer;
import io.github.mackle449.trimsgalore.trim.PatternSource;
import io.github.mackle449.trimsgalore.trim.ResolvedTrim;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import io.github.mackle449.trimsgalore.trim.TrimResolver;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;

/**
 * A {@code trimsgalore:trim} on worn armor, where vanilla would draw its own trim. The two loaders' armor layer mixins
 * call this (Forge's armor model differs). A trim with glow on draws full-bright over its style's own look; its style's
 * overlay pass (twinkling, echoing) follows the trim, and under a shader pack so does the emissive pass
 * ({@link ShaderGlow}). Voided draws its own mesh instead ({@link VoidedRenderer}). Render thread only.
 */
public final class WornTrims {
	/** One type per texture id (a bounded set: {@link IdPool} and patterns), each marked for Iris once. */
	private static final Map<ResourceLocation, RenderType> CUTOUTS = new HashMap<>();

	/** What a stack's trim read gave: our trim to draw, a drawn trim that is switched off, or neither (vanilla's). */
	public record Read(ResolvedTrim trim, boolean hidden) {
		static final Read NONE = new Read(null, false);
	}

	private record Kept(Tag raw, long tick, Read read) {
	}

	/**
	 * The last read per wearer and armor slot: a read hashes the whole sub-tag (0.4-3.6 us), too much for every frame.
	 * Reused while the stack holds the same tag instance, for one client tick, so a change in place shows 50 ms late.
	 */
	private static final Map<Object, Kept[]> MEMO = new WeakHashMap<>();
	/** Client ticks so far; {@link ItemTrimLayers#read} expires by it too. */
	static long tick;

	private WornTrims() {
	}

	/** End of a client tick: every remembered read is read again. */
	public static void tick() {
		tick++;
	}

	/** The client left its world. */
	public static void forget() {
		MEMO.clear();
	}

	/** Our trim of a stack; null leaves the stack on the untouched vanilla path. */
	public static ResolvedTrim of(ItemStack stack) {
		return TrimsGaloreComponents.TRIM.has(stack) ? TrimResolver.resolve(stack).orElse(null) : null;
	}

	/** {@link #of} and {@link TrimResolver#hidden} of the stack {@code wearer} has in {@code slot}, remembered. */
	public static Read read(Object wearer, EquipmentSlot slot, ItemStack stack) {
		CompoundTag tag = stack.getTag();
		Tag raw = tag == null ? null : tag.get(TrimsGaloreComponents.TRIM.key());
		if (raw == null) {
			return Read.NONE;
		}
		Kept[] kept = MEMO.computeIfAbsent(wearer, w -> new Kept[4]);
		Kept last = kept[slot.getIndex()];
		if (last == null || last.raw() != raw || last.tick() != tick) {
			ResolvedTrim trim = of(stack);
			Read read = new Read(trim, trim == null && TrimResolver.hidden(stack));
			kept[slot.getIndex()] = last = new Kept(raw, tick, read);
		}
		return last.read();
	}

	/** Draws the trim layer of one armor piece. */
	public static void draw(ResolvedTrim trim, ArmorMaterial armor, PoseStack poseStack, MultiBufferSource buffers,
		int packedLight, Model model, boolean leggings, LivingEntity wearer) {
		Runnable done = IrisCompat.asTrim();
		try {
			layers(trim, armor, poseStack, buffers, packedLight, model, leggings, wearer);
		} finally {
			done.run();
		}
	}

	private static void layers(ResolvedTrim trim, ArmorMaterial armor, PoseStack poseStack, MultiBufferSource buffers,
		int packedLight, Model model, boolean leggings, LivingEntity wearer) {
		// Voided: the trim's texels become an end-portal mesh drawn instead of the trim layer (falls back if unavailable).
		if (VoidedRenderer.isVoided(trim.style())) {
			Optional<TrimPalette> palette = TrimOverlays.palette(trim, Optional.of(armor));
			if (palette.isPresent() && VoidedRenderer.submitWorn(buffers, model, poseStack, palette.get(),
				VoidedRenderer.settings(trim.style(), trim.params()), ArmorTrimTextures.baseTexture(trim, leggings))) {
				return;
			}
		}
		ResourceLocation texture = texture(trim, armor, leggings);
		if (texture == null) {
			return;
		}
		RenderType type = CUTOUTS.computeIfAbsent(texture, id -> IrisCompat.asDecal(RenderType.armorCutoutNoCull(id)));
		boolean plain = trim.style().isEmpty() && !trim.glow();
		if (!plain) {
			packedLight = StyleRenderer.look(trim.style(), trim.params(), trim.glow()).light(packedLight);
		}
		model.renderToBuffer(poseStack, buffers.getBuffer(type), packedLight, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f);
		if (plain) {
			return;
		}
		ResourceLocation base = ArmorTrimTextures.baseTexture(trim, leggings);
		// Under a shader pack the lightmap alone barely blooms: glowing, gateway and magmatic trims add an emissive pass
		// (no pack: nothing; twinkling and echoing add theirs with their overlay).
		Runnable end = IrisCompat.overTrimInOrder(buffers, type);
		ShaderGlow.submitTrim(buffers, model, poseStack, trim, texture, base, Optional.of(armor));
		if (trim.style().isPresent()) {
			TrimOverlays.submitWorn(buffers, model, wearer, poseStack, trim, base, Optional.of(armor));
		}
		end.run();
	}

	/** The texture to draw the trim with now; null = nothing can be drawn (a design whose texture can't be built). */
	private static ResourceLocation texture(ResolvedTrim trim, ArmorMaterial armor, boolean leggings) {
		ResourceManager resources = Minecraft.getInstance().getResourceManager();
		CustomTrimTextureCache cache = CustomTrimTextures.cache();
		ResourceLocation base = ArmorTrimTextures.baseTexture(trim, leggings);
		Optional<ArmorMaterial> on = Optional.of(armor);
		// Styles and designs read every palette kind as colors.
		Optional<TrimPalette> colors = trim.style().isPresent() || trim.pattern() instanceof PatternSource.Design
			? TrimOverlays.palette(trim, on) : Optional.empty();
		// Echoing: the lit sculk frame (ranks onto the palette).
		Optional<CustomTrimTextureCache.Entry> styled = EchoingTrims.wornBaseKey(trim, base, on)
			.flatMap(key -> cache.getOrBuild(resources, key));
		// Slime: the trim texture recolored by the scrolling gradient.
		if (styled.isEmpty()) {
			styled = SlimeTrims.key(base, trim.style(), trim.params(), colors, CustomTrimTextureCache.Kind.TRIM)
				.flatMap(key -> cache.getOrBuild(resources, key));
		}
		// Magmatic / gateway: the trim texture is this frame's recolor (palette-specific); else as below.
		if (styled.isEmpty()) {
			styled = LavaTrims.animated(trim.style(), trim.params()).flatMap(effect -> colors
				.flatMap(palette -> LavaTrims.key(base, palette, LavaTrims.range(effect), effect))
				.flatMap(key -> cache.getOrBuild(resources, key)));
		}
		// Pulsing: the palette read as colors (a Ref too), slid toward its darkest color for now.
		if (styled.isEmpty() && StyleRenderer.isPulsing(trim.style())) {
			styled = colors
				.map(palette -> StyleRenderer.paletteKey(base, trim.style(), trim.params(), palette,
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
			// The vanilla texture as it is: already in the gray key palette.
			() -> TrimAtlas.png(base));
	}
}
