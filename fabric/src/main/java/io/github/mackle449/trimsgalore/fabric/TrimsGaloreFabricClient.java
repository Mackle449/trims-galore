package io.github.mackle449.trimsgalore.fabric;

import io.github.mackle449.trimsgalore.client.TrimsGaloreClient;
import io.github.mackle449.trimsgalore.client.config.ClientEffectsCommand;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.platform.fabric.FabricTooltips;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;

/** Fabric client entrypoint: the shared client init, then the Fabric-only registrations. */
public final class TrimsGaloreFabricClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		TrimsGaloreClient.init();
		ClientEffectsCommand.register();
		FabricTooltips.register();
		// No tint. EMI bakes its item list into vanilla's render types, which drops our dust icon; an item with a color
		// provider it draws one by one instead.
		// shortcut: dusts only; a favorited trimmed armor shows untrimmed in EMI's sidebar, fix if anyone reports it.
		ColorProviderRegistry.ITEM.register((stack, tint) -> -1, TrimsGaloreItems.TRIMMING_DUST.get());
	}
}
