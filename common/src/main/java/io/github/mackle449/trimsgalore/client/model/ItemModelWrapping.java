package io.github.mackle449.trimsgalore.client.model;

import io.github.mackle449.trimsgalore.TrimsGalore;
import java.util.Optional;
import net.minecraft.client.renderer.item.BlockModelWrapper;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ModelRenderProperties;
import net.minecraft.client.renderer.item.SelectItemModel;
import net.minecraft.client.renderer.item.properties.select.TrimMaterialProperty;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ResolvedModel;
import net.minecraft.resources.Identifier;

/**
 * Wraps baked item models for custom trims; each loader calls {@link #wrap} after an item model bakes. An item is
 * wrapped when its client item definition contains a {@code select} on {@code trim_material}, which is how vanilla
 * (and resource packs following it) give armor trim icons. The untrimmed model used for our layer's transforms is that
 * select's fallback.
 */
public final class ItemModelWrapping {
	private ItemModelWrapping() {
	}

	/**
	 * @param itemId        the client item's id
	 * @param baked         the model vanilla baked
	 * @param unbaked       the unbaked model it was baked from
	 * @param bakingContext the context it was baked in
	 * @return {@code baked}, or a wrapper around it
	 */
	public static ItemModel wrap(Identifier itemId, ItemModel baked, ItemModel.Unbaked unbaked,
			ItemModel.BakingContext bakingContext) {
		if (itemId.equals(TrimsGalore.id("trimming_dust"))) {
			return wrapDust(baked, unbaked, bakingContext);
		}
		Optional<Base> base = findBase(unbaked, false);
		if (base.isEmpty()) {
			return baked;
		}
		ModelBaker baker = bakingContext.blockModelBaker();
		try {
			ResolvedModel resolved = baker.getModel(base.get().model());
			ModelRenderProperties properties = ModelRenderProperties.fromResolvedModel(baker, resolved, resolved.getTopTextureSlots());
			return new TrimmedArmorItemModel(baked, properties);
		} catch (RuntimeException e) {
			TrimsGalore.LOGGER.warn("Not wrapping item model {} for custom trims", itemId, e);
			return baked;
		}
	}

	/** The dust's client item is a plain {@code minecraft:model}; its model gives the icon layer its transforms. */
	private static ItemModel wrapDust(ItemModel baked, ItemModel.Unbaked unbaked, ItemModel.BakingContext bakingContext) {
		if (!(unbaked instanceof BlockModelWrapper.Unbaked cuboid)) {
			return baked;
		}
		ModelBaker baker = bakingContext.blockModelBaker();
		try {
			ResolvedModel resolved = baker.getModel(cuboid.model());
			ModelRenderProperties properties = ModelRenderProperties.fromResolvedModel(baker, resolved, resolved.getTopTextureSlots());
			return new TrimmingDustItemModel(baked, properties);
		} catch (RuntimeException e) {
			TrimsGalore.LOGGER.warn("Not wrapping the trimming dust item model", e);
			return baked;
		}
	}

	private record Base(Identifier model) {
	}

	/**
	 * Walks the unbaked tree to the trim select and then down its fallback to a plain model.
	 */
	private static Optional<Base> findBase(ItemModel.Unbaked unbaked, boolean underTrimSelect) {
		return switch (unbaked) {
			case BlockModelWrapper.Unbaked model -> underTrimSelect
				? Optional.of(new Base(model.model()))
				: Optional.empty();
			case SelectItemModel.Unbaked select -> {
				boolean trimSelect = underTrimSelect || select.unbakedSwitch().property() instanceof TrimMaterialProperty;
				yield select.fallback().flatMap(fallback -> findBase(fallback, trimSelect));
			}
			default -> Optional.empty(); // other shapes (conditions, composites, specials) are left alone
		};
	}
}
