package io.github.mackle449.trimsgalore.gametest;

import com.mojang.authlib.GameProfile;
import io.github.mackle449.trimsgalore.knowledge.Knowledge;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.GameType;

/** Test players with a set knowledge level; the knowledge gates are on unless a test turns them off. */
final class Knows {
	/** NeoForge sets this: it refuses custom payloads on a connection that never negotiated channels. */
	static Consumer<Connection> connectionSetup = connection -> {
	};

	private Knows() {
	}

	/**
	 * A mock player in the level, in creative. Not vanilla's {@code makeMockServerPlayerInLevel}: 1.21.1's overrides
	 * {@code isCreative()} to true, so a survival test would never be gated.
	 */
	static ServerPlayer mock(GameTestHelper helper) {
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		return join(helper, connection);
	}

	/** {@link #mock} over the caller's connection, to read what the join sends. */
	static ServerPlayer join(GameTestHelper helper, Connection connection) {
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "test-mock-player"), false);
		ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(), cookie.gameProfile(), cookie.clientInformation());
		connectionSetup.accept(connection);
		helper.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
		player.setGameMode(GameType.CREATIVE);
		return player;
	}

	/** A mock player who knows every pattern (nothing is gated for them). */
	static ServerPlayer player(GameTestHelper helper) {
		return player(helper, 100);
	}

	/** A survival mock player at {@code level} (creative has full knowledge). */
	static ServerPlayer player(GameTestHelper helper, int level) {
		ServerPlayer player = mock(helper);
		player.setGameMode(GameType.SURVIVAL);
		Knowledge.setLevel(player, level);
		return player;
	}
}
