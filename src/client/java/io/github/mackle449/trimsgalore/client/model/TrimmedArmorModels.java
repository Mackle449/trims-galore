package io.github.mackle449.trimsgalore.client.model;

import com.mojang.math.Transformation;
import io.github.mackle449.trimsgalore.TrimsGalore;
import java.util.Optional;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelModifier;
import net.minecraft.client.renderer.item.CuboidItemModelWrapper;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ModelRenderProperties;
import net.minecraft.client.renderer.item.SelectItemModel;
import net.minecraft.client.renderer.item.properties.select.TrimMaterialProperty;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ResolvedModel;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4fc;

/**
 * Registers the item-model wrapper (Fabric model loading API, no mixin). An item is wrapped when its
 * client item definition contains a {@code select} on {@code trim_material}, which is how vanilla (and
 * resource packs following it) give armor trim icons. The untrimmed model used for our layer's transforms is
 * that select's fallback.
 */
public final class TrimmedArmorModels {
	private TrimmedArmorModels() {
	}

	public static void register() {
		ModelLoadingPlugin.register(context ->
			context.modifyItemModelAfterBake().register(TrimmedArmorModels::wrap));
	}

	private static ItemModel wrap(ItemModel model, ModelModifier.AfterBakeItem.Context context) {
		if (context.itemId().equals(TrimsGalore.id("trimming_dust"))) {
			return wrapDust(model, context);
		}
		Optional<Base> base = findBase(context.sourceModel(), context.transformation(), false);
		if (base.isEmpty()) {
			return model;
		}
		ModelBaker baker = context.bakingContext().blockModelBaker();
		try {
			ResolvedModel resolved = baker.getModel(base.get().model());
			ModelRenderProperties properties = ModelRenderProperties.fromResolvedModel(baker, resolved, resolved.getTopTextureSlots());
			return new TrimmedArmorItemModel(model, properties, base.get().transform());
		} catch (RuntimeException e) {
			TrimsGalore.LOGGER.warn("Not wrapping item model {} for custom trims", context.itemId(), e);
			return model;
		}
	}

	/** The dust's client item is a plain {@code minecraft:model}; its model and transform give the icon layer its shape. */
	private static ItemModel wrapDust(ItemModel model, ModelModifier.AfterBakeItem.Context context) {
		if (!(context.sourceModel() instanceof CuboidItemModelWrapper.Unbaked cuboid)) {
			return model;
		}
		ModelBaker baker = context.bakingContext().blockModelBaker();
		try {
			ResolvedModel resolved = baker.getModel(cuboid.model());
			ModelRenderProperties properties = ModelRenderProperties.fromResolvedModel(baker, resolved, resolved.getTopTextureSlots());
			return new TrimmingDustItemModel(model, properties, Transformation.compose(context.transformation(), cuboid.transformation()));
		} catch (RuntimeException e) {
			TrimsGalore.LOGGER.warn("Not wrapping the trimming dust item model", e);
			return model;
		}
	}

	private record Base(Identifier model, Matrix4fc transform) {
	}

	/**
	 * Walks the unbaked tree to the trim select and then down its fallback to a plain model, composing local
	 * transforms the way each unbaked model's {@code bake} does ({@code Transformation.compose}).
	 */
	private static Optional<Base> findBase(ItemModel.Unbaked unbaked, Matrix4fc transform, boolean underTrimSelect) {
		return switch (unbaked) {
			case CuboidItemModelWrapper.Unbaked model -> underTrimSelect
				? Optional.of(new Base(model.model(), Transformation.compose(transform, model.transformation())))
				: Optional.empty();
			case SelectItemModel.Unbaked select -> {
				Matrix4fc composed = Transformation.compose(transform, select.transformation());
				boolean trimSelect = underTrimSelect || select.unbakedSwitch().property() instanceof TrimMaterialProperty;
				yield select.fallback().flatMap(fallback -> findBase(fallback, composed, trimSelect));
			}
			default -> Optional.empty(); // other shapes (conditions, composites, specials) are left alone
		};
	}
}
