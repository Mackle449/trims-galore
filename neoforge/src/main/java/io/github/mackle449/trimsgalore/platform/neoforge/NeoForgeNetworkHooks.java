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
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class NeoForgeNetworkHooks implements NetworkHooks {
	private static final String VERSION = "1";
	/** Client receivers by payload type; no client classes here, so a dedicated server can load this. */
	static final Map<CustomPacketPayload.Type<?>, Consumer<?>> CLIENT_HANDLERS = new ConcurrentHashMap<>();

	public NeoForgeNetworkHooks() {
	}

	@Override
	public <T extends CustomPacketPayload> void registerServerbound(CustomPacketPayload.Type<T> type,
			StreamCodec<? super RegistryFriendlyByteBuf, T> codec, BiConsumer<T, ServerPlayer> handler) {
		NeoForgeBus.mod().addListener((RegisterPayloadHandlersEvent event) -> registrar(event)
			.playToServer(type, codec, (payload, context) -> handler.accept(payload, (ServerPlayer) context.player())));
	}

	/** 1.21.1 takes the handler at registration: it looks up what the client side put in {@link #CLIENT_HANDLERS} (B2). */
	@Override
	@SuppressWarnings("unchecked")
	public <T extends CustomPacketPayload> void registerClientbound(CustomPacketPayload.Type<T> type,
			StreamCodec<? super RegistryFriendlyByteBuf, T> codec) {
		NeoForgeBus.mod().addListener((RegisterPayloadHandlersEvent event) -> registrar(event).playToClient(type, codec, (payload, context) -> {
			Consumer<T> handler = (Consumer<T>) CLIENT_HANDLERS.get(type);
			if (handler != null) {
				handler.accept(payload);
			}
		}));
	}

	/**
	 * Optional on a physical client only, so it can join a server without the mod. A dedicated server keeps them required
	 * and refuses clients as before; a LAN host's refusal is in TrimsGaloreNeoForge. Versions are checked either way.
	 */
	private static PayloadRegistrar registrar(RegisterPayloadHandlersEvent event) {
		PayloadRegistrar registrar = event.registrar(VERSION);
		return FMLEnvironment.dist.isClient() ? registrar.optional() : registrar;
	}

	@Override
	public void send(ServerPlayer player, CustomPacketPayload payload) {
		PacketDistributor.sendToPlayer(player, payload);
	}
}
