package io.github.mackle449.trimsgalore.gametest;

import com.mojang.authlib.GameProfile;
import io.github.mackle449.trimsgalore.knowledge.Knowledge;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

/** Test players with a set knowledge level; the knowledge gates are on unless a test turns them off. */
final class Knows {
	private Knows() {
	}

	/**
	 * A mock player in the level, in creative. Not vanilla's {@code makeMockServerPlayerInLevel}: 1.20.1's overrides
	 * {@code isCreative()} to true, so a survival test would never be gated.
	 */
	static ServerPlayer mock(GameTestHelper helper) {
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		return join(helper, connection);
	}

	/** {@link #mock} over the caller's connection, to read what the join sends. */
	static ServerPlayer join(GameTestHelper helper, Connection connection) {
		ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(), new GameProfile(UUID.randomUUID(), "test-mock-player"));
		helper.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player);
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
