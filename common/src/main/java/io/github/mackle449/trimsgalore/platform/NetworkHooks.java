package io.github.mackle449.trimsgalore.platform;

import java.util.function.BiConsumer;
import net.minecraft.server.level.ServerPlayer;

/** Loader hooks for play-phase payloads. */
public interface NetworkHooks {
	/**
	 * Registers a client-to-server payload and its handler, which runs on the server thread. The payload is read there
	 * too ({@link Payload.Type#read}).
	 */
	<T extends Payload> void registerServerbound(Payload.Type<T> type, BiConsumer<T, ServerPlayer> handler);

	/** Registers a server-to-client payload type only; client receivers are registered client side. */
	<T extends Payload> void registerClientbound(Payload.Type<T> type);

	/** Sends a registered clientbound payload to the player. */
	void send(ServerPlayer player, Payload payload);
}
