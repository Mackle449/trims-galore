package io.github.mackle449.trimsgalore.client.compat.rei;

import io.github.mackle449.trimsgalore.client.compat.viewer.DustKind;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import me.shedaniel.rei.api.common.entry.comparison.ItemComparatorRegistry;
import me.shedaniel.rei.api.common.plugins.REICommonPlugin;

/**
 * Tells dust apart by {@link DustKind}. REI takes comparators from common plugins only ({@code rei_common} on Fabric,
 * the annotated subclass on NeoForge), so this one also loads on servers: nothing client-side here.
 */
public class TrimsGaloreReiCommonPlugin implements REICommonPlugin {
	@Override
	public void registerItemComparators(ItemComparatorRegistry registry) {
		registry.register((context, stack) -> DustKind.of(stack).hashCode(), TrimsGaloreItems.TRIMMING_DUST.get());
	}
}
