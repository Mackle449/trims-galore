package io.github.mackle449.trimsgalore.gametest;

import io.github.mackle449.trimsgalore.knowledge.Knowledge;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

/** Test players with a set knowledge level; the gate is on for every crafting, smithing and station test. */
final class Knows {
	private Knows() {
	}

	/** A mock player who knows every pattern (nothing is gated for them). */
	static ServerPlayer player(GameTestHelper helper) {
		return player(helper, 100);
	}

	static ServerPlayer player(GameTestHelper helper, int level) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Knowledge.setLevel(player, level);
		return player;
	}
}
