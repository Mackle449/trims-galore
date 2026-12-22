package io.github.mackle449.trimsgalore.platform;

import java.util.function.Consumer;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

// In fabric/ until A2e gives common the client classes; then it moves.
/** Client networking: receiving server payloads and sending to the server. */
public interface ClientNetworkHooks {
	/** Handles a server-to-client payload; {@code handler} runs on the client thread. */
	<T extends CustomPacketPayload> void registerReceiver(CustomPacketPayload.Type<T> type, Consumer<T> handler);

	/** Sends a client-to-server payload. */
	void sendToServer(CustomPacketPayload payload);
}
