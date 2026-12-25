package io.github.mackle449.trimsgalore.client.compat.viewer;

import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.TrimStyleComponent;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * What a recipe viewer tells dusts apart by, first match wins: tuned; style; glow; single material;
 * mix; none. Apart from {@link ViewerRecipes} because REI's common plugin runs it on servers too: keep it client-free.
 */
public final class DustKind {
	private DustKind() {
	}

	public static String of(ItemStack dust) {
		return of(TrimsGaloreComponents.DUST.get(dust), TrimsGaloreComponents.STYLE.get(dust), TrimsGaloreComponents.TUNED.has(dust));
	}

	static String of(@Nullable DustComposition composition, @Nullable TrimStyleComponent style, boolean tuned) {
		if (tuned) {
			return "tuned";
		}
		if (style != null && style.style().isPresent()) {
			String id = style.style().get().unwrapKey().map(key -> key.location().toString()).orElse("");
			return "style:" + id;
		}
		if (style != null && style.glow()) {
			return "glow";
		}
		if (composition == null) {
			return "none";
		}
		return composition.weights().size() == 1 ? "material:" + composition.weights().firstKey().location() : "mix";
	}
}
