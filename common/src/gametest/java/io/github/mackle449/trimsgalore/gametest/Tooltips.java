package io.github.mackle449.trimsgalore.gametest;

import io.github.mackle449.trimsgalore.trim.TrimTooltips;
import java.util.List;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** A tooltip as a player reads it. */
final class Tooltips {
	/** Fabric sets this: its tooltip event is client-only, so the server test makes the event's one call itself. */
	static boolean insertHere;

	private Tooltips() {
	}

	static List<Component> of(GameTestHelper helper, ItemStack stack) {
		return of(helper, stack, null);
	}

	/** Vanilla adds its trim lines only when it is given a player. */
	static List<Component> of(GameTestHelper helper, ItemStack stack, Player player) {
		List<Component> lines = stack.getTooltipLines(player, TooltipFlag.NORMAL);
		if (insertHere) {
			TrimTooltips.insert(stack, helper.getLevel().registryAccess(), lines, TooltipFlag.NORMAL);
		}
		return lines;
	}
}
