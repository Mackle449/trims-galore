package io.github.mackle449.trimsgalore.platform.forge;

import io.github.mackle449.trimsgalore.platform.GameRuleListeners;
import io.github.mackle449.trimsgalore.platform.ServerEventHooks;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.entity.living.LivingEquipmentChangeEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

public final class ForgeServerEventHooks implements ServerEventHooks {
	public ForgeServerEventHooks() {
	}

	@Override
	public void onPlayerJoin(Consumer<ServerPlayer> handler) {
		// Not PlayerLoggedInEvent: that fires after the recipes are sent, and JEI starts on those, before our tables arrive.
		MinecraftForge.EVENT_BUS.addListener((OnDatapackSyncEvent event) -> {
			if (event.getPlayer() != null) {
				handler.accept(event.getPlayer());
			}
		});
	}

	@Override
	public void onPlayerLeave(Consumer<ServerPlayer> handler) {
		MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> handler.accept((ServerPlayer) event.getEntity()));
	}

	@Override
	public void onServerTickEnd(Consumer<MinecraftServer> handler) {
		MinecraftForge.EVENT_BUS.addListener((TickEvent.ServerTickEvent event) -> {
			if (event.phase == TickEvent.Phase.END) {
				handler.accept(event.getServer());
			}
		});
	}

	@Override
	public void onServerStarted(Consumer<MinecraftServer> handler) {
		MinecraftForge.EVENT_BUS.addListener((ServerStartedEvent event) -> handler.accept(event.getServer()));
	}

	/** A null player is the /reload broadcast; a join syncs one player and Fabric's END_DATA_PACK_RELOAD skips joins. */
	@Override
	public void onDataPackReloadEnd(Consumer<MinecraftServer> handler) {
		MinecraftForge.EVENT_BUS.addListener((OnDatapackSyncEvent event) -> {
			if (event.getPlayer() == null) {
				handler.accept(event.getPlayerList().getServer());
			}
		});
	}

	@Override
	public void onServerStopped(Consumer<MinecraftServer> handler) {
		MinecraftForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> handler.accept(event.getServer()));
	}

	@Override
	public void onEquipmentChange(BiConsumer<EquipmentSlot, ItemStack> handler) {
		MinecraftForge.EVENT_BUS.addListener((LivingEquipmentChangeEvent event) -> handler.accept(event.getSlot(), event.getTo()));
	}

	@Override
	public void onGameRuleChange(GameRules.Key<GameRules.BooleanValue> rule, Consumer<MinecraftServer> handler) {
		GameRuleListeners.add(rule.getId(), handler);
	}
}
