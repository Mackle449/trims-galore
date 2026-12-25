package io.github.mackle449.trimsgalore.platform.forge;

import io.github.mackle449.trimsgalore.platform.ClientNetworkHooks;
import io.github.mackle449.trimsgalore.platform.Payload;
import java.util.function.Consumer;

/** Handlers for the clientbound types {@link ForgeNetworkHooks#registerClientbound} declared without one. */
public final class ForgeClientNetworkHooks implements ClientNetworkHooks {
	@Override
	public <T extends Payload> void registerReceiver(Payload.Type<T> type, Consumer<T> handler) {
		ForgeNetworkHooks.CLIENT_HANDLERS.put(type, data -> ClientNetworkHooks.receive(type, data, handler));
	}

	@Override
	public void sendToServer(Payload payload) {
		ForgeNetworkHooks.sendToServer(payload);
	}
}
