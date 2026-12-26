package io.github.mackle449.trimsgalore.platform;

import java.util.function.Consumer;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client networking: receiving server payloads and sending to the server. */
public interface ClientNetworkHooks {
	/** Handles a server-to-client payload; {@code handler} runs on the client thread. */
	<T extends CustomPacketPayload> void registerReceiver(CustomPacketPayload.Type<T> type, Consumer<T> handler);

	/** Sends a client-to-server payload. */
	void sendToServer(CustomPacketPayload payload);

	/** Whether the connected server declared this client-to-server payload. Only call while in a world. */
	boolean serverTakes(CustomPacketPayload.Type<?> type);
}
