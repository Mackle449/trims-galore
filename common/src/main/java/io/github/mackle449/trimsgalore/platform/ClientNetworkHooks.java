package io.github.mackle449.trimsgalore.platform;

import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;

/** Client networking: receiving server payloads and sending to the server. */
public interface ClientNetworkHooks {
	/** Handles a server-to-client payload; {@code handler} runs on the client thread. */
	<T extends Payload> void registerReceiver(Payload.Type<T> type, Consumer<T> handler);

	/** Sends a client-to-server payload. */
	void sendToServer(Payload payload);

	/**
	 * Reads a clientbound payload from {@code data} (a copy of its bytes, released here) and handles it; call on the
	 * client thread. Dropped without a connection: the registries to read it with are gone.
	 */
	static <T extends Payload> void receive(Payload.Type<T> type, FriendlyByteBuf data, Consumer<T> handler) {
		try {
			if (Minecraft.getInstance().getConnection() != null) {
				handler.accept(type.read().apply(data));
			}
		} finally {
			data.release();
		}
	}
}
