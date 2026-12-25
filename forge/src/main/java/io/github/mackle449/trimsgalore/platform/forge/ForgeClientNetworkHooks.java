package io.github.mackle449.trimsgalore.platform.forge;

import io.github.mackle449.trimsgalore.platform.ClientNetworkHooks;
import java.util.function.Consumer;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.PacketDistributor;

/** Handlers for the clientbound types {@link ForgeNetworkHooks#registerClientbound} declared without one. */
public final class ForgeClientNetworkHooks implements ClientNetworkHooks {
	@Override
	public <T extends CustomPacketPayload> void registerReceiver(CustomPacketPayload.Type<T> type, Consumer<T> handler) {
		ForgeNetworkHooks.CLIENT_HANDLERS.put(type, handler);
	}

	@Override
	public void sendToServer(CustomPacketPayload payload) {
		PacketDistributor.sendToServer(payload);
	}
}
