package io.github.mackle449.trimsgalore.client.render;

import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.ResolvedTrim;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import io.github.mackle449.trimsgalore.trim.TrimResolver;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.item.ModelRenderProperties;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;
import org.joml.Matrix4fc;

/**
 * Loader-free half of the item-icon path: decides whether a stack needs our trim layer and appends it to an
 * {@link ItemStackRenderState}. The loader-specific model wrapper only calls {@link #customPalette} and
 * {@link #appendLayer}.
 */
public final class ItemTrimLayers {
	private static ItemTrimQuads quads;

	private ItemTrimLayers() {
	}

	/**
	 * The custom palette to draw if the stack's resolved trim is {@link PaletteSource.Colors} or
	 * {@link PaletteSource.Blend} (blended for the item's {@code minecraft:equippable} asset, so gold dust on gold
	 * armor takes the darker palette as vanilla's icon {@code select} does); else vanilla handles it.
	 */
	public static Optional<TrimPalette> customPalette(ItemStack stack) {
		return TrimResolver.resolve(stack).map(ResolvedTrim::palette).flatMap(source -> switch (source) {
			case PaletteSource.Colors colors -> Optional.of(colors.palette());
			case PaletteSource.Blend blend -> BlendPaletteResolver.resolve(blend.composition(), equipmentAssetId(stack));
			case PaletteSource.Ref ref -> Optional.empty();
		});
	}

	/** The id of the stack's {@code minecraft:equippable} asset, if any. */
	public static Optional<Identifier> equipmentAssetId(ItemStack stack) {
		return Optional.ofNullable(stack.get(DataComponents.EQUIPPABLE))
			.flatMap(Equippable::assetId)
			.map(ResourceKey::identifier);
	}

	/**
	 * Vanilla's item trim texture for an equipment slot (the {@code layer1} of its {@code *_trim} item models).
	 * Item icons use one texture per slot regardless of pattern.
	 */
	public static Optional<Identifier> baseTexture(EquipmentSlot slot) {
		String name = switch (slot) {
			case HEAD -> "helmet";
			case CHEST -> "chestplate";
			case LEGS -> "leggings";
			case FEET -> "boots";
			default -> null;
		};
		return Optional.ofNullable(name).map(n -> Identifier.withDefaultNamespace("trims/items/" + n + "_trim"));
	}

	/**
	 * Appends the custom trim layer (after the base model has filled its layers). Silently does nothing if the
	 * item has no armor slot or the texture can't be built: the item then shows untrimmed rather than broken.
	 */
	public static void appendLayer(ItemStackRenderState state, ItemStack stack, TrimPalette palette,
		ModelRenderProperties properties, Matrix4fc localTransform, ItemDisplayContext displayContext) {
		Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
		if (equippable == null) {
			return;
		}
		Optional<Identifier> base = baseTexture(equippable.slot());
		if (base.isEmpty()) {
			return;
		}
		appendTexture(state, stack, new CustomTrimTextureCache.Key(base.get(), palette), properties, localTransform, displayContext);
	}

	/**
	 * Appends a layer drawing the cached runtime texture for {@code key} (a trim or a dust icon); false (nothing
	 * appended) if it can't be built. GUI renders are cached by model identity, so the key is appended to it.
	 */
	public static boolean appendTexture(ItemStackRenderState state, ItemStack stack, CustomTrimTextureCache.Key key,
		ModelRenderProperties properties, Matrix4fc localTransform, ItemDisplayContext displayContext) {
		Minecraft minecraft = Minecraft.getInstance();
		CustomTrimTextureCache cache = CustomTrimTextures.cache();
		Optional<CustomTrimTextureCache.Entry> entry = cache.getOrBuild(minecraft.getResourceManager(), key);
		if (entry.isEmpty()) {
			return false;
		}
		Identifier textureId = entry.get().textureLocation();
		AbstractTexture texture = minecraft.getTextureManager().getTexture(textureId);
		if (!(texture instanceof DynamicTexture dynamic) || dynamic.getPixels() == null) {
			return false;
		}
		ItemTrimQuads.Baked baked = quads(cache).get(textureId, dynamic::getPixels);
		// GUI item renders are cached by model identity; the key keeps two palettes from sharing a cached image.
		state.appendModelIdentityElement(key);
		ItemStackRenderState.LayerRenderState layer = state.newLayer();
		if (stack.hasFoil()) {
			layer.setFoilType(ItemStackRenderState.FoilType.STANDARD);
		}
		layer.setExtents(baked.extents());
		layer.setLocalTransform(localTransform);
		properties.applyToLayer(layer, displayContext);
		layer.setQuads(baked.quads());
		return true;
	}

	private static ItemTrimQuads quads(CustomTrimTextureCache cache) {
		if (quads == null) {
			quads = new ItemTrimQuads(cache);
		}
		return quads;
	}
}
