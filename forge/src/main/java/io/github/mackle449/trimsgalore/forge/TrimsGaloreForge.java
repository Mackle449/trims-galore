package io.github.mackle449.trimsgalore.forge;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.forge.config.ConfigFlagCondition;
import io.github.mackle449.trimsgalore.platform.forge.ForgeBus;
import io.github.mackle449.trimsgalore.trim.RegistryView;
import io.github.mackle449.trimsgalore.trim.TrimTooltips;
import net.minecraft.core.RegistryAccess;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

/** The Forge entrypoint: common init, then Forge-only registrations, all while the mod bus is open to hooks. */
@Mod("trimsgalore")
public class TrimsGaloreForge {
	public TrimsGaloreForge() {
		// get(), not a constructor parameter: Forge 47.0-47.2 has no such constructor.
		IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
		ForgeBus.MOD = modBus;
		try {
			TrimsGalore.init();
			// Forge's condition list is not thread-safe; data packs use it later, at server start.
			modBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(ConfigFlagCondition::register));
			// Fired by ItemStack.getTooltipLines on both sides; high, so most other mods' lines stay after ours.
			MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGH, (ItemTooltipEvent event) -> {
				RegistryAccess registries = RegistryView.current();
				if (registries != null) {
					TrimTooltips.insert(event.getItemStack(), registries, event.getToolTip(), event.getFlags());
				}
			});
			// Item NBT is read with the running server's registries, on its thread only.
			MinecraftForge.EVENT_BUS.addListener((ServerAboutToStartEvent event) -> {
				MinecraftServer server = event.getServer();
				RegistryView.server(() -> server.isSameThread() ? server.registryAccess() : null);
			});
			MinecraftForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> RegistryView.serverStopped());
			// The double lambda keeps a dedicated server from loading the client class.
			DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> TrimsGaloreForgeClient::init);
		} finally {
			ForgeBus.MOD = null;
		}
	}
}
