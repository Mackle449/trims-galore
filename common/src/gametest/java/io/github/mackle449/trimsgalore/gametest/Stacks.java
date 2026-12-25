package io.github.mackle449.trimsgalore.gametest;

import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;

/** Stack plumbing 26.3 has built in. */
final class Stacks {
	private Stacks() {
	}

	/** The stack as the other side gets it: through vanilla's packet form. */
	static ItemStack sent(ItemStack stack) {
		FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
		buf.writeItem(stack);
		return buf.readItem();
	}

	/** A filled crafting grid outside any menu, for asking the recipe manager. */
	static CraftingContainer grid(int width, int height, List<ItemStack> stacks) {
		AbstractContainerMenu menu = new AbstractContainerMenu(null, -1) {
			@Override
			public ItemStack quickMoveStack(Player player, int slot) {
				return ItemStack.EMPTY;
			}

			@Override
			public boolean stillValid(Player player) {
				return false;
			}
		};
		CraftingContainer grid = new TransientCraftingContainer(menu, width, height);
		for (int i = 0; i < stacks.size(); i++) {
			grid.setItem(i, stacks.get(i));
		}
		return grid;
	}
}
