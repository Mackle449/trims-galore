package io.github.mackle449.trimsgalore.neoforge;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.client.TrimsGaloreClient;
import io.github.mackle449.trimsgalore.client.config.ClientEffectsCommand;
import io.github.mackle449.trimsgalore.client.config.ConfigScreen;
import io.github.mackle449.trimsgalore.platform.neoforge.NeoForgeBus;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.model.BakedModelWrapper;

/** The NeoForge client entrypoint: the shared client init, then NeoForge-only client registrations, while the mod bus is open. */
@Mod(value = "trimsgalore", dist = Dist.CLIENT)
public class TrimsGaloreNeoForgeClient {
	public TrimsGaloreNeoForgeClient(IEventBus modBus, ModContainer container) {
		NeoForgeBus.MOD = modBus;
		try {
			TrimsGaloreClient.init();
			ClientEffectsCommand.register();
			container.registerExtensionPoint(IConfigScreenFactory.class, (mod, parent) -> new ConfigScreen(parent));
			// EMI bakes its item list into vanilla's render types, which drops our dust icon; it batches only a plain
			// SimpleBakedModel, so the dust's model is wrapped, unchanged.
			// shortcut: dusts only; a favorited trimmed armor shows untrimmed in EMI's sidebar, fix if anyone reports it.
			modBus.addListener((ModelEvent.ModifyBakingResult event) -> event.getModels().computeIfPresent(
				ModelResourceLocation.inventory(TrimsGalore.id("trimming_dust")), (id, model) -> new BakedModelWrapper<BakedModel>(model) {
				}));
		} finally {
			NeoForgeBus.MOD = null;
		}
	}
}
