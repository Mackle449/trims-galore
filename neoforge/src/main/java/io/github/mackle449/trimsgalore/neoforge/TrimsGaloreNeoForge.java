package io.github.mackle449.trimsgalore.neoforge;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.journal.SaveHeldDustPayload;
import io.github.mackle449.trimsgalore.neoforge.config.ConfigFlagCondition;
import io.github.mackle449.trimsgalore.platform.neoforge.NeoForgeBus;
import io.github.mackle449.trimsgalore.trim.TrimTooltips;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.network.event.RegisterConfigurationTasksEvent;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

/** The NeoForge entrypoint: common init, then NeoForge-only registrations, all while the mod bus is open to hooks. */
@Mod("trimsgalore")
public class TrimsGaloreNeoForge {
	public TrimsGaloreNeoForge(IEventBus modBus, ModContainer container) {
		NeoForgeBus.MOD = modBus;
		try {
			TrimsGalore.init();
			ConfigFlagCondition.register();
			modBus.addListener(TrimsGaloreNeoForge::refuseClientWithoutUs);
			// Fired by ItemStack.getTooltipLines on both sides; high, so most other mods' lines stay after ours.
			NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, (ItemTooltipEvent event) ->
				TrimTooltips.insert(event.getItemStack(), event.getContext(), event.getToolTip(), event.getFlags()));
		} finally {
			NeoForgeBus.MOD = null;
		}
	}

	/**
	 * A LAN host registered its payloads as optional (see NeoForgeNetworkHooks), so negotiation lets a client without
	 * the mod through; refuse it here. A dedicated server has already refused it.
	 */
	private static void refuseClientWithoutUs(RegisterConfigurationTasksEvent event) {
		var listener = event.getListener();
		if (!NetworkRegistry.hasChannel(listener.getConnection(), ConnectionProtocol.PLAY, SaveHeldDustPayload.TYPE.id())) {
			listener.disconnect(Component.literal("This world needs Trims Galore. Install it to join."));
		}
	}
}
