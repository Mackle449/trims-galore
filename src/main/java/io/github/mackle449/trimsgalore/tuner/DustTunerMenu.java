package io.github.mackle449.trimsgalore.tuner;

import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * The Dust Tuner's menu (workbench Tuner tab v189): a dust slot (load a dust / Modify) and a take-only output; then the
 * player inventory. No input slots: materials
 * come from every adjacent container ({@link TunerStock}), which the menu sends to its player every
 * {@link #STOCK_INTERVAL} ticks when it changed. Items left in the two slots go back on close.
 * Craft and Modify arrive as packets ({@link DustTuner}).
 */
public class DustTunerMenu extends AbstractContainerMenu {
	public static final int DUST_SLOT = 0;
	public static final int OUTPUT_SLOT = 1;
	private static final int INVENTORY_START = 2;
	private static final int INVENTORY_END = INVENTORY_START + 36;
	private static final int HOTBAR_START = INVENTORY_END - 9;

	/** Slot positions in the screen's coordinates (workbench v189; a slot's item sits 1 px inside its 18 px frame). */
	public static final int DUST_X = 281;
	public static final int DUST_Y = 22;
	public static final int OUTPUT_X = 271;
	public static final int OUTPUT_Y = 213;
	public static final int INVENTORY_X = 8;
	public static final int INVENTORY_Y = 160;

	static final int STOCK_INTERVAL = 10;

	private final ContainerLevelAccess access;
	private final Player player;
	private final Container slots2 = new SimpleContainer(2) {
		@Override
		public void setChanged() {
			super.setChanged();
			DustTunerMenu.this.slotsChanged(this);
		}
	};
	/** Client only: the Advanced page hides every slot (the workbench draws no inventory there). */
	private boolean advancedPage;
	private TunerStock lastStock;
	private int stockTimer;

	public DustTunerMenu(int containerId, Inventory inventory) {
		this(containerId, inventory, ContainerLevelAccess.NULL);
	}

	public DustTunerMenu(int containerId, Inventory inventory, ContainerLevelAccess access) {
		super(DustTuners.MENU, containerId);
		this.access = access;
		this.player = inventory.player;
		addSlot(new PageSlot(slots2, DUST_SLOT, DUST_X, DUST_Y) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return isDust(stack);
			}
		});
		addSlot(new PageSlot(slots2, OUTPUT_SLOT, OUTPUT_X, OUTPUT_Y) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return false;
			}
		});
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				addSlot(new InventorySlot(inventory, col + row * 9 + 9, INVENTORY_X + col * 18, INVENTORY_Y + row * 18));
			}
		}
		for (int col = 0; col < 9; col++) {
			addSlot(new InventorySlot(inventory, col, INVENTORY_X + col * 18, INVENTORY_Y + 58));
		}
	}

	/** A tuner slot, hidden on the Advanced page. */
	private class PageSlot extends Slot {
		PageSlot(Container container, int index, int x, int y) {
			super(container, index, x, y);
		}

		@Override
		public boolean isActive() {
			return !advancedPage;
		}
	}

	private class InventorySlot extends Slot {
		InventorySlot(Container container, int index, int x, int y) {
			super(container, index, x, y);
		}

		@Override
		public boolean isActive() {
			return !advancedPage;
		}
	}

	/** What the dust slot takes: any trimming dust (mortar, tuned or special). */
	public static boolean isDust(ItemStack stack) {
		return stack.is(TrimsGaloreItems.TRIMMING_DUST);
	}

	public ItemStack getSlotItem(int index) {
		return slots2.getItem(index);
	}

	/** Server (and tests): replaces a tuner slot's stack. */
	public void setSlotItem(int index, ItemStack stack) {
		slots2.setItem(index, stack);
	}

	/** Client: the Advanced page hides every slot. */
	public void setAdvancedPage(boolean advanced) {
		advancedPage = advanced;
	}

	/** The tuner's level and position (empty for a menu not bound to a block). */
	public Optional<Level> level() {
		return access.evaluate((level, pos) -> level);
	}

	public Optional<BlockPos> pos() {
		return access.evaluate((level, pos) -> pos);
	}

	/** Server: the adjacent storage containers {@code player} could open, now. */
	public List<Container> containers(Player player) {
		return access.evaluate((level, pos) -> TunerStock.adjacent(level, pos, player)).orElse(List.of());
	}

	/** Server: sends the adjacent stock to the player when it changed (checked every {@link #STOCK_INTERVAL} ticks). */
	@Override
	public void broadcastChanges() {
		super.broadcastChanges();
		if (player instanceof ServerPlayer server && --stockTimer <= 0) {
			stockTimer = STOCK_INTERVAL;
			TunerStock stock = TunerStock.of(containers(server));
			if (!stock.equals(lastStock)) {
				lastStock = stock;
				ServerPlayNetworking.send(server, new TunerPayloads.Stock(containerId, stock));
			}
		}
	}

	/** Ignores clicks on slots the Advanced page hides (a hacked or stale client can't use them). */
	@Override
	public void clicked(int slotId, int button, net.minecraft.world.inventory.ContainerInput input, Player player) {
		if (slotId >= 0 && slotId < INVENTORY_START && !slots.get(slotId).isActive()) {
			return;
		}
		super.clicked(slotId, button, input, player);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = slots.get(index);
		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem();
		ItemStack original = stack.copy();
		if (index < INVENTORY_START) {
			if (!moveItemStackTo(stack, INVENTORY_START, INVENTORY_END, true)) {
				return ItemStack.EMPTY;
			}
		} else if (isDust(stack) && moveItemStackTo(stack, DUST_SLOT, DUST_SLOT + 1, false)) {
			// moved into the dust slot
		} else if (index < HOTBAR_START) {
			if (!moveItemStackTo(stack, HOTBAR_START, INVENTORY_END, false)) {
				return ItemStack.EMPTY;
			}
		} else if (!moveItemStackTo(stack, INVENTORY_START, HOTBAR_START, false)) {
			return ItemStack.EMPTY;
		}
		if (stack.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}
		if (stack.getCount() == original.getCount()) {
			return ItemStack.EMPTY;
		}
		slot.onTake(player, stack);
		return original;
	}

	@Override
	public boolean stillValid(Player player) {
		return stillValid(access, player, DustTuners.BLOCK);
	}

	@Override
	public void removed(Player player) {
		super.removed(player);
		access.execute((level, pos) -> clearContainer(player, slots2));
	}
}
