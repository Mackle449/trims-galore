package io.github.mackle449.trimsgalore.item;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.item.Item;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * The trimming journal. It carries no state: using it only asks the client to open the journal screen, which shows
 * the player's own attachments, so no menu or container is needed.
 */
public class TrimmingJournalItem extends Item {
	/** Set by the client entrypoint to open the screen; a no-op on a dedicated server. */
	public static volatile Runnable clientOpener = () -> {
	};

	public TrimmingJournalItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		if (level.isClientSide()) {
			clientOpener.run();
		}
		return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide());
	}
}
