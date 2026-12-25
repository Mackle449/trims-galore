package io.github.mackle449.trimsgalore.platform.fabric;

import io.github.mackle449.trimsgalore.trim.RegistryView;
import io.github.mackle449.trimsgalore.trim.TrimTooltips;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.core.RegistryAccess;

/** Client only (Fabric's tooltip event is): called by the client entrypoint. */
public final class FabricTooltips {
	private FabricTooltips() {
	}

	public static void register() {
		ItemTooltipCallback.EVENT.register((stack, flag, lines) -> {
			RegistryAccess registries = RegistryView.current();
			if (registries != null) {
				TrimTooltips.insert(stack, registries, lines, flag);
			}
		});
	}
}
