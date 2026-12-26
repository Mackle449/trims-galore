package io.github.mackle449.trimsgalore.gametest;

import io.github.mackle449.trimsgalore.trim.TrimTooltips;
import java.util.List;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** A tooltip as a player reads it. */
final class Tooltips {
	/** Fabric sets this: its tooltip event is client-only, so the server test makes the event's one call itself. */
	static boolean insertHere;

	private Tooltips() {
	}

	static List<Component> of(GameTestHelper helper, ItemStack stack) {
		Item.TooltipContext context = Item.TooltipContext.of(helper.getLevel());
		List<Component> lines = stack.getTooltipLines(context, null, TooltipFlag.NORMAL);
		if (insertHere) {
			TrimTooltips.insert(stack, context, lines, TooltipFlag.NORMAL);
		}
		return lines;
	}
}
