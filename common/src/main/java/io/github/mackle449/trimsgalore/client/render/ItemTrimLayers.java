package io.github.mackle449.trimsgalore.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.mackle449.trimsgalore.client.config.TrimsGaloreClientConfig;
import io.github.mackle449.trimsgalore.client.mortar.FloorCrop;
import io.github.mackle449.trimsgalore.client.render.echoing.EchoingTrims;
import io.github.mackle449.trimsgalore.client.render.slime.SlimeTrims;
import io.github.mackle449.trimsgalore.client.render.voided.VoidedRenderer;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.PatternSource;
import io.github.mackle449.trimsgalore.trim.ResolvedTrim;
import io.github.mackle449.trimsgalore.trim.StyleEffect;
import io.github.mackle449.trimsgalore.trim.StyleParams;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import io.github.mackle449.trimsgalore.trim.TrimResolver;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import io.github.mackle449.trimsgalore.trim.TrimStyleComponent;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.OutlineBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.renderer.item.ItemPropertyFunction;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.util.FastColor;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The item-icon path, both loaders: decides whether a stack needs our layer and draws it from the item renderer mixin.
 * A trimmed armor item gets our trim layer over its base model; the dust draws our recolored redstone instead of its
 * own. A style's overlay (twinkling sparkles, Echoing specks) is a second layer over either, and glow floors the light.
 * Voided draws its own mesh instead of the layer ({@link VoidedRenderer}). Render thread only.
 */
public final class ItemTrimLayers {
	private static final ResourceLocation TRIM_TYPE = new ResourceLocation("trim_type");
	private static ItemTrimQuads quads;

	private ItemTrimLayers() {
	}

	/** One icon's layer: the texture to draw, the style look it takes and the overlay over it, if any. */
	private record Layer(CustomTrimTextureCache.TextureKey key, StyleRenderer.Look look, Optional<Overlay> overlay) {
	}

	/** A Voided layer in place of {@code base}'s: its opaque texels show the end portal sky in palette shades. */
	private record Voided(ResourceLocation base, TrimPalette colors, StyleEffect.EndPortal settings) {
	}

	/** A style's second layer: {@code key}'s frame, tinted {@code color}, shaped like {@code base}'s trim pixels. */
	private record Overlay(ResourceLocation base, CustomTrimTextureCache.TextureKey key, int color, boolean fullBright) {
	}

	/** What a layer is made of, as read from the stack's data; the frame drawn from it still follows the clock. */
	private record Source(ResourceLocation base, Optional<Holder<TrimStyle>> style, Optional<StyleParams> params, boolean glow,
		TrimPalette palette) {
	}

	/** A stack's data: its layer's source, and whether it has a drawn trim that is switched off. */
	record Read(Optional<Source> source, boolean hidden) {
		static final Read NONE = new Read(Optional.empty(), false);
	}

	private record Kept(CompoundTag tag, long tick, Read read) {
	}

	/**
	 * The last read per stack, as {@link WornTrims#read}: a read hashes the whole sub-tag, too much for every frame. Reused
	 * while the stack holds the same tag instance, for one client tick.
	 */
	private static final Map<ItemStack, Kept> MEMO = new WeakHashMap<>();

	/**
	 * Makes vanilla's {@code trim_type} predicate say "none" for trims we draw or hide, so their base model stays untrimmed
	 * (ours wins over {@code minecraft:trim}). Once, on the client thread.
	 */
	public static void register() {
		ItemPropertyFunction vanilla = ItemProperties.getProperty(Items.IRON_CHESTPLATE, TRIM_TYPE);
		ItemProperties.registerGeneric(TRIM_TYPE, (stack, level, entity, seed) ->
			TrimsGaloreComponents.TRIM.has(stack) || drawsTrim(stack) ? Float.NEGATIVE_INFINITY : vanilla.call(stack, level, entity, seed));
	}

	/**
	 * The custom palette to draw if the stack's resolved trim is {@link PaletteSource.Colors} or
	 * {@link PaletteSource.Blend} (blended for the item's armor material, so gold dust on gold armor takes the darker
	 * palette as vanilla's icon does), our own component's {@link PaletteSource.Ref} (likewise darker on its own material's
	 * armor), or a styled vanilla pattern's {@code Ref} (its palette as is: the style needs our layer); else vanilla
	 * handles it.
	 */
	public static Optional<TrimPalette> customPalette(ItemStack stack, Optional<ResolvedTrim> resolved) {
		return resolved.flatMap(trim -> {
			if (trim.palette() instanceof PaletteSource.Colors colors) {
				return Optional.of(colors.palette());
			}
			if (trim.palette() instanceof PaletteSource.Blend blend) {
				return BlendPaletteResolver.resolve(blend.composition(), armorMaterial(stack));
			}
			if (trim.palette() instanceof PaletteSource.Ref ref) {
				return trim.style().isPresent() && trim.pattern() instanceof PatternSource.Vanilla
					? BlendPaletteResolver.palette(ref.paletteId())
					: TrimsGaloreComponents.TRIM.has(stack)
						? BlendPaletteResolver.refPalette(ref.paletteId(), armorMaterial(stack)) : Optional.empty();
			}
			throw new IllegalStateException("Unknown palette source " + trim.palette());
		});
	}

	/** The material of the stack's armor item, if it is one. */
	public static Optional<ArmorMaterial> armorMaterial(ItemStack stack) {
		return stack.getItem() instanceof ArmorItem armor ? Optional.of(armor.getMaterial()) : Optional.empty();
	}

	/**
	 * Vanilla's item trim texture for an equipment slot (the {@code layer1} of its {@code *_trim} item models).
	 * Item icons use one texture per slot regardless of pattern.
	 */
	public static Optional<ResourceLocation> baseTexture(EquipmentSlot slot) {
		String name = switch (slot) {
			case HEAD -> "helmet";
			case CHEST -> "chestplate";
			case LEGS -> "leggings";
			case FEET -> "boots";
			default -> null;
		};
		return Optional.ofNullable(name).map(n -> new ResourceLocation("trims/items/" + n + "_trim"));
	}

	/** True if the stack is an armor item whose trim icon is ours to draw. */
	private static boolean drawsTrim(ItemStack stack) {
		return stack.getItem() instanceof ArmorItem && TrimsGaloreClientConfig.options().trimItemIcons()
			&& read(stack).source().isPresent();
	}

	/** True if our layer is drawn instead of the stack's own model quads (the dust, when its texture can be built). */
	public static boolean replacesBase(ItemStack stack) {
		return stack.is(TrimsGaloreItems.TRIMMING_DUST.get()) && layer(stack).flatMap(l -> texture(l.key())).isPresent();
	}

	/**
	 * Draws the stack's layer, if any, with the pose the item's own quads were drawn with. Silently does nothing if the
	 * texture can't be built: the item then shows untrimmed rather than broken.
	 */
	public static void draw(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers, int light,
		int overlay, BakedModel model) {
		if (model.isCustomRenderer()) {
			return;
		}
		Optional<Voided> voided = voided(stack);
		if (voided.isPresent()) {
			flush(buffers, ItemBlockRenderTypes.getRenderType(stack, true));
			// The base's glint too, or a GUI icon's glint lands on the coplanar stars.
			flush(buffers, RenderType.glintDirect());
			Voided v = voided.get();
			if (VoidedRenderer.appendItemLayer(pose, buffers, v.base(), v.colors(), v.settings(), context)) {
				return;
			}
		}
		Optional<Layer> layer = layer(stack);
		Optional<ResourceLocation> texture = layer.flatMap(l -> texture(l.key()));
		if (texture.isEmpty()) {
			return;
		}
		RenderType baseType = ItemBlockRenderTypes.getRenderType(stack, true);
		flush(buffers, baseType);
		Runnable end = IrisCompat.inOrder(buffers, baseType);
		ItemTrimQuads.Variant variant = ItemTrimQuads.Variant.of(layer.get().look());
		int lit = emissive(light, variant.lightEmission());
		int color = variant.tinted() ? layer.get().look().color() : -1;
		// The glint samples by UV, so it takes the base sprite's atlas UVs; over our 0 to 1 UVs its pattern is far too fine.
		if (stack.hasFoil()) {
			// The glint vanilla draws the base with here.
			put(buffers.getBuffer(RenderType.glintDirect()), pose, quads(texture.get(), model.getParticleIcon(), model), -1, lit, overlay);
		}
		put(buffers.getBuffer(RenderType.entityTranslucentCull(texture.get())), pose,
			quads(texture.get(), ItemTrimQuads.unitSprite(), model), color, lit, overlay);
		layer.get().overlay().ifPresent(o -> drawOverlay(o, pose, buffers, light, overlay, model));
		end.run();
	}

	/** The overlay over the layer just drawn, on the trim's own shape: its frames are mostly clear. */
	private static void drawOverlay(Overlay o, PoseStack pose, MultiBufferSource buffers, int light, int overlay, BakedModel model) {
		Optional<CustomTrimTextureCache.AlphaMask> geometry =
			CustomTrimTextures.cache().trimAlpha(Minecraft.getInstance().getResourceManager(), o.base());
		Optional<ResourceLocation> texture = texture(o.key());
		if (geometry.isEmpty() || texture.isEmpty()) {
			return;
		}
		put(buffers.getBuffer(RenderType.entityTranslucentCull(texture.get())), pose,
			cropped(bakery().getOverlay(texture.get(), geometry.get()), model), o.color(),
			emissive(light, o.fullBright() ? StyleRenderer.MAX_LIGHT : 0), overlay);
	}

	/** {@code light} with its block light floored at {@code emission}. */
	private static int emissive(int light, int emission) {
		return emission > 0 ? LightTexture.pack(Math.max(LightTexture.block(light), emission), LightTexture.sky(light)) : light;
	}

	/**
	 * Draws the base first: its sheet has a buffer of its own, which would otherwise be drawn after ours and hide it. A
	 * glowing entity's source wraps the main one.
	 */
	private static void flush(MultiBufferSource buffers, RenderType base) {
		if (buffers instanceof MultiBufferSource.BufferSource source) {
			source.endBatch(base);
		} else if (buffers instanceof OutlineBufferSource) {
			Minecraft.getInstance().renderBuffers().bufferSource().endBatch(base);
		}
	}

	private static List<BakedQuad> quads(ResourceLocation texture, TextureAtlasSprite sprite, BakedModel model) {
		return cropped(bakery().get(texture, sprite,
			() -> ((DynamicTexture) Minecraft.getInstance().getTextureManager().getTexture(texture)).getPixels()), model);
	}

	private static ItemTrimQuads bakery() {
		if (quads == null) {
			quads = new ItemTrimQuads(CustomTrimTextures.cache());
		}
		return quads;
	}

	/** An item sunk into the mortar's floor: our layers are cut where its own quads are. */
	private static List<BakedQuad> cropped(List<BakedQuad> quads, BakedModel model) {
		return model instanceof FloorCrop.Cropped crop ? FloorCrop.crop(quads, crop.sink()) : quads;
	}

	private static void put(VertexConsumer consumer, PoseStack pose, List<BakedQuad> quads, int color, int light, int overlay) {
		for (BakedQuad quad : quads) {
			consumer.putBulkData(pose.last(), quad, FastColor.ARGB32.red(color) / 255f, FastColor.ARGB32.green(color) / 255f,
				FastColor.ARGB32.blue(color) / 255f, light, overlay);
		}
	}

	private static Optional<ResourceLocation> texture(CustomTrimTextureCache.TextureKey key) {
		return CustomTrimTextures.cache().getOrBuild(Minecraft.getInstance().getResourceManager(), key)
			.map(CustomTrimTextureCache.Entry::textureLocation);
	}

	/** The stack's data, if its icon is ours to draw: the dust, or armor while trim icons are on. */
	private static Optional<Source> source(ItemStack stack) {
		if (!stack.is(TrimsGaloreItems.TRIMMING_DUST.get())
			&& !(stack.getItem() instanceof ArmorItem && TrimsGaloreClientConfig.options().trimItemIcons())) {
			return Optional.empty();
		}
		return read(stack).source();
	}

	/** The stack's Voided layer, if its icon is ours to draw and Voided is on. */
	private static Optional<Voided> voided(ItemStack stack) {
		return source(stack).filter(s -> VoidedRenderer.isVoided(s.style()))
			.map(s -> new Voided(s.base(), s.palette(), VoidedRenderer.settings(s.style(), s.params())));
	}

	private static Optional<Layer> layer(ItemStack stack) {
		boolean dust = stack.is(TrimsGaloreItems.TRIMMING_DUST.get());
		CustomTrimTextureCache.Kind kind = dust ? CustomTrimTextureCache.Kind.DUST_ICON : CustomTrimTextureCache.Kind.TRIM;
		return source(stack).map(s -> new Layer(
			key(s.base(), s.style(), s.params(), s.palette(), kind),
			StyleRenderer.look(s.style(), s.params(), s.glow()),
			overlay(s.base(), s.style(), s.params(), s.palette())));
	}

	static Read read(ItemStack stack) {
		boolean dust = stack.is(TrimsGaloreItems.TRIMMING_DUST.get());
		CompoundTag tag = stack.getTag();
		if (tag == null && !dust) {
			return Read.NONE;
		}
		Kept last = MEMO.get(stack);
		if (last == null || last.tag() != tag || last.tick() != WornTrims.tick) {
			last = new Kept(tag, WornTrims.tick, dust ? dustRead(stack) : armorRead(stack));
			MEMO.put(stack, last);
		}
		return last.read();
	}

	/** The dust's recolored redstone (tuned dust: its own palette; plain dust: the grayscale ramp). */
	private static Read dustRead(ItemStack stack) {
		TrimStyleComponent style = TrimsGaloreComponents.STYLE.get(stack);
		return new Read(DustIcons.iconPalette(stack).map(colors -> new Source(DustIcons.SOURCE_TEXTURE, DustIcons.style(stack),
			DustIcons.params(stack), style != null && style.glow(), colors)), false);
	}

	private static Read armorRead(ItemStack stack) {
		Optional<ResolvedTrim> resolved = TrimResolver.resolve(stack);
		if (resolved.isEmpty()) {
			return new Read(Optional.empty(), TrimResolver.hidden(stack));
		}
		ResolvedTrim trim = resolved.get();
		return new Read(customPalette(stack, resolved).flatMap(palette -> stack.getItem() instanceof ArmorItem armor
			? baseTexture(armor.getEquipmentSlot()).map(base -> new Source(base, trim.style(), trim.params(), trim.glow(), palette))
			: Optional.empty()), false);
	}

	/**
	 * The texture key of {@code base} now: Echoing's lit sculk frame, Slime's scrolling gradient, else this frame's
	 * magmatic or gateway recolor, else the (pulsed) palette.
	 */
	private static CustomTrimTextureCache.TextureKey key(ResourceLocation base, Optional<Holder<TrimStyle>> style,
		Optional<StyleParams> params, TrimPalette palette, CustomTrimTextureCache.Kind kind) {
		return EchoingTrims.key(base, style, params, Optional.of(palette), false)
			.<CustomTrimTextureCache.TextureKey>map(k -> k)
			.or(() -> SlimeTrims.key(base, style, params, Optional.of(palette), kind).map(k -> k))
			.or(() -> LavaTrims.animated(style, params)
				.flatMap(effect -> LavaTrims.key(base, palette, LavaTrims.range(effect), effect))
				.map(k -> k))
			.orElseGet(() -> StyleRenderer.paletteKey(base, style, params, palette, kind));
	}

	/** Echoing's full-bright speck frame (full color), else the style's mask frame (twinkling), tinted; else none. */
	private static Optional<Overlay> overlay(ResourceLocation base, Optional<Holder<TrimStyle>> style,
		Optional<StyleParams> params, TrimPalette palette) {
		return EchoingTrims.key(base, style, params, Optional.of(palette), true)
			.map(echo -> new Overlay(base, echo, 0xFFFFFFFF, true))
			.or(() -> StyleRenderer.overlay(style, params, Optional.of(palette)).map(mask -> new Overlay(base,
				new CustomTrimTextureCache.OverlayKey(base, mask, TrimOverlays.frameNow(mask)),
				TrimOverlays.color(mask, style, params, palette), mask.fullBright())));
	}
}
