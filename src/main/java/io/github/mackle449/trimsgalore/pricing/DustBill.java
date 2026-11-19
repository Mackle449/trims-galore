package io.github.mackle449.trimsgalore.pricing;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.resources.Identifier;

/**
 * The price of a craft of {@code count} dusts.
 *
 * @param materials    trim material id -> items (in id order; zero entries omitted)
 * @param additive     items of the style's additive (0 without a style)
 * @param glowInk      items of {@link DustTuning#glowItem()} (0 without glow)
 * @param essence      items of {@link DustTuning#essenceItem()}
 * @param approximated per shade, the opaque color the dust really gets: the design's own when some pigment mix
 *                     reaches it, else its nearest reachable color (same lightness). The client previews these.
 */
public record DustBill(Map<Identifier, Integer> materials, int additive, int glowInk, int essence, List<Integer> approximated) {
	public DustBill {
		materials = Collections.unmodifiableMap(new TreeMap<>(materials));
		approximated = List.copyOf(approximated);
	}
}
