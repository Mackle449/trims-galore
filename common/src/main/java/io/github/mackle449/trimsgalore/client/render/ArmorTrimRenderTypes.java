package io.github.mackle449.trimsgalore.client.render;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/**
 * Vanilla's armor trim render types over one of our textures instead of the trim atlas (26.3's
 * {@code RenderTypes.armorTrim}). Render thread only; texture ids are a bounded pool ({@link IdPool}).
 */
public final class ArmorTrimRenderTypes {
	/** Vanilla memoizes the plain type itself, not the decal one. */
	private static final Map<Identifier, RenderType> DECAL = new HashMap<>();

	private ArmorTrimRenderTypes() {
	}

	public static RenderType of(Identifier texture, boolean decal) {
		return decal ? DECAL.computeIfAbsent(texture, RenderTypes::createArmorDecalCutoutNoCull)
			: RenderTypes.armorCutoutNoCull(texture);
	}
}
