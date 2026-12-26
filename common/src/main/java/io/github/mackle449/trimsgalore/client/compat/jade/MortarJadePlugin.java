package io.github.mackle449.trimsgalore.client.compat.jade;

import io.github.mackle449.trimsgalore.mortar.MortarBlock;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

/**
 * Jade's entry: found by the annotation on NeoForge, by the {@code jade} entrypoint on Fabric. Client only: the mortar's
 * block entity already syncs its contents and progress, so no server data provider is needed.
 */
@WailaPlugin
public final class MortarJadePlugin implements IWailaPlugin {
	@Override
	public void registerClient(IWailaClientRegistration registration) {
		registration.registerBlockComponent(new MortarJadeProvider(), MortarBlock.class);
	}
}
