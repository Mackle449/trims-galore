package io.github.mackle449.trimsgalore.forge;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.client.TrimsGaloreClient;
import io.github.mackle449.trimsgalore.client.config.ClientEffectsCommand;
import io.github.mackle449.trimsgalore.client.config.ConfigScreen;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraftforge.client.ConfigScreenHandler.ConfigScreenFactory;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

/** The Forge client entrypoint: the shared client init, then Forge-only client registrations, while the mod bus is open. */
public final class TrimsGaloreForgeClient {
	private TrimsGaloreForgeClient() {
	}

	/** Called by {@link TrimsGaloreForge}'s constructor on the client. */
	static void init() {
		TrimsGaloreClient.init();
		ClientEffectsCommand.register();
		// EMI bakes its item list into vanilla's render types, which drops our dust icon; it batches only a plain
		// SimpleBakedModel, so the dust's model is wrapped, unchanged.
		// shortcut: dusts only; a favorited trimmed armor shows untrimmed in EMI's sidebar, fix if anyone reports it.
		FMLJavaModLoadingContext.get().getModEventBus().addListener((ModelEvent.ModifyBakingResult event) -> event.getModels().computeIfPresent(
			new ModelResourceLocation(TrimsGalore.id("trimming_dust"), "inventory"),
			(id, model) -> new BakedModelWrapper<BakedModel>(model) {
			}));
		// The Mods list's "Config" button.
		ModLoadingContext.get().registerExtensionPoint(ConfigScreenFactory.class,
			() -> new ConfigScreenFactory((minecraft, parent) -> new ConfigScreen(parent)));
	}
}
