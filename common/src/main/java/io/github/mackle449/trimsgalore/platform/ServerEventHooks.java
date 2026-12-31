package io.github.mackle449.trimsgalore.platform;

import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/** Loader hooks for server events. */
public interface ServerEventHooks {
	/** Runs the handler when a player joins. */
	void onPlayerJoin(Consumer<ServerPlayer> handler);

	/** Runs the handler when a player disconnects. */
	void onPlayerLeave(Consumer<ServerPlayer> handler);

	/** Runs the handler at the end of every server tick. */
	void onServerTickEnd(Consumer<MinecraftServer> handler);

	/** Runs the handler once the server has started (worlds loaded). */
	void onServerStarted(Consumer<MinecraftServer> handler);

	/** Runs the handler once the server has stopped. */
	void onServerStopped(Consumer<MinecraftServer> handler);

	/**
	 * Runs the handler when a living entity's equipment in a slot changes, on the server, with the live stack now in
	 * it. Also fires for what an entity already wears on its first tick (so on every join and chunk load).
	 */
	void onEquipmentChange(BiConsumer<EquipmentSlot, ItemStack> handler);

	/** Runs the handler after data packs finish reloading, whether or not the reload succeeded. */
	void onDataPackReloadEnd(Consumer<MinecraftServer> handler);

	/** Runs the handler when the game rule's value changes. */
	void onGameRuleChange(GameRules.Key<GameRules.BooleanValue> rule, Consumer<MinecraftServer> handler);
}
