package io.github.mackle449.trimsgalore.grindstone;

import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Prediction;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Grindstone trim removal. A trimmed piece alone in the grindstone (one item, no second input) comes out without
 * either trim component; the enchantment handling stays vanilla's. Taking the result also gives trimming essence,
 * put into the player's inventory (dropped at their feet if it is full), and nothing else (no XP).
 * Merging two pieces is untouched, so a merged result keeps its trim.
 */
public final class Grinding {
	private Grinding() {
	}

	/** The one stack in the two inputs if exactly one slot is filled with a single item, else empty. */
	private static ItemStack onlyInput(ItemStack first, ItemStack second) {
		if (first.isEmpty() == second.isEmpty()) {
			return ItemStack.EMPTY;
		}
		ItemStack only = first.isEmpty() ? second : first;
		return only.getCount() == 1 ? only : ItemStack.EMPTY;
	}

	private static boolean trimmed(ItemStack stack) {
		return stack.has(DataComponents.TRIM) || stack.has(TrimsGaloreComponents.TRIM);
	}

	/**
	 * The grindstone result for these inputs: {@code vanilla} (what the menu computed) unless a lone trimmed piece is
	 * in, in which case it is the vanilla result (disenchanted) or a plain copy, with the trim removed.
	 */
	public static ItemStack result(ItemStack vanilla, ItemStack first, ItemStack second) {
		ItemStack only = onlyInput(first, second);
		if (only.isEmpty() || !trimmed(only)) {
			return vanilla;
		}
		ItemStack out = vanilla.isEmpty() ? only.copy() : vanilla; // vanilla's is already a copy
		out.remove(DataComponents.TRIM);
		out.remove(TrimsGaloreComponents.TRIM);
		return out;
	}

	/** Gives the essence for the grindstone's current inputs (call before they are cleared); a no-op without a trim. */
	public static void giveEssence(Player player, Container inputs) {
		ItemStack only = onlyInput(inputs.getItem(0), inputs.getItem(1));
		int amount = only.isEmpty() ? 0 : EssenceRules.current().amount(only);
		while (amount > 0) {
			ItemStack essence = new ItemStack(TrimsGaloreItems.TRIMMING_ESSENCE, Math.min(amount, 64));
			amount -= essence.getCount();
			player.getInventory().add(essence);
			if (!essence.isEmpty()) {
				player.drop(essence, false, Prediction.SERVER_ONLY);
			}
		}
	}
}
