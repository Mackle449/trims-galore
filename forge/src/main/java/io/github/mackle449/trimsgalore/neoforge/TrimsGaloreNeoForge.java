package io.github.mackle449.trimsgalore.neoforge;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.neoforge.config.ConfigFlagCondition;
import io.github.mackle449.trimsgalore.platform.neoforge.NeoForgeBus;
import io.github.mackle449.trimsgalore.trim.TrimTooltips;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** The NeoForge entrypoint: common init, then NeoForge-only registrations, all while the mod bus is open to hooks. */
@Mod("trimsgalore")
public class TrimsGaloreNeoForge {
	public TrimsGaloreNeoForge(IEventBus modBus, ModContainer container) {
		NeoForgeBus.MOD = modBus;
		try {
			TrimsGalore.init();
			ConfigFlagCondition.register();
			// Fired by ItemStack.getTooltipLines on both sides; high, so most other mods' lines stay after ours.
			NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, (ItemTooltipEvent event) ->
				TrimTooltips.insert(event.getItemStack(), event.getContext(), event.getToolTip(), event.getFlags()));
		} finally {
			NeoForgeBus.MOD = null;
		}
	}
}
