package io.github.mackle449.trimsgalore.platform.neoforge;

import io.github.mackle449.trimsgalore.platform.NetworkHooks;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class NeoForgeNetworkHooks implements NetworkHooks {
	private static final String VERSION = "1";
	/** Client receivers by payload type; no client classes here, so a dedicated server can load this. */
	static final Map<CustomPacketPayload.Type<?>, Consumer<?>> CLIENT_HANDLERS = new ConcurrentHashMap<>();

	public NeoForgeNetworkHooks() {
	}

	@Override
	public <T extends CustomPacketPayload> void registerServerbound(CustomPacketPayload.Type<T> type,
			StreamCodec<? super RegistryFriendlyByteBuf, T> codec, BiConsumer<T, ServerPlayer> handler) {
		NeoForgeBus.mod().addListener((RegisterPayloadHandlersEvent event) -> event.registrar(VERSION)
			.playToServer(type, codec, (payload, context) -> handler.accept(payload, (ServerPlayer) context.player())));
	}

	/** 1.21.1 takes the handler at registration: it looks up what the client side put in {@link #CLIENT_HANDLERS} (B2). */
	@Override
	@SuppressWarnings("unchecked")
	public <T extends CustomPacketPayload> void registerClientbound(CustomPacketPayload.Type<T> type,
			StreamCodec<? super RegistryFriendlyByteBuf, T> codec) {
		NeoForgeBus.mod().addListener((RegisterPayloadHandlersEvent event) -> event.registrar(VERSION).playToClient(type, codec, (payload, context) -> {
			Consumer<T> handler = (Consumer<T>) CLIENT_HANDLERS.get(type);
			if (handler != null) {
				handler.accept(payload);
			}
		}));
	}

	@Override
	public void send(ServerPlayer player, CustomPacketPayload payload) {
		PacketDistributor.sendToPlayer(player, payload);
	}
}
