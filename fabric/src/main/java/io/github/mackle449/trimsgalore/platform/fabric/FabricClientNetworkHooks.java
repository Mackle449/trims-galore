package io.github.mackle449.trimsgalore.platform.fabric;

import io.github.mackle449.trimsgalore.platform.ClientNetworkHooks;
import io.github.mackle449.trimsgalore.platform.Payload;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.network.FriendlyByteBuf;

public final class FabricClientNetworkHooks implements ClientNetworkHooks {
	@Override
	public <T extends Payload> void registerReceiver(Payload.Type<T> type, Consumer<T> handler) {
		ClientPlayNetworking.registerGlobalReceiver(type.id(), (client, listener, buf, sender) -> {
			FriendlyByteBuf copy = new FriendlyByteBuf(buf.copy()); // the network thread's buffer is released on return
			client.execute(() -> ClientNetworkHooks.receive(type, copy, handler));
		});
	}

	@Override
	@SuppressWarnings("unchecked")
	public void sendToServer(Payload payload) {
		FriendlyByteBuf buf = PacketByteBufs.create();
		((Payload.Type<Payload>) payload.type()).write().accept(buf, payload);
		ClientPlayNetworking.send(payload.type().id(), buf);
	}
}
