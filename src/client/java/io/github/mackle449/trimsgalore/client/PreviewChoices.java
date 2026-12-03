package io.github.mackle449.trimsgalore.client;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.Predicate;

/** The pure lists behind the preview pickers (what each tab offers), kept apart from the screens so they can be tested. */
public final class PreviewChoices {
	private PreviewChoices() {
	}

	/**
	 * The dusts among {@code stacks} (a player's inventory, in slot order): the ones {@code usable} accepts (it also
	 * rejects empty slots), an identical dust ({@code same}: item and components) only once. Generic so it needs no
	 * item registry to test; the screens pass {@code ItemStack}.
	 */
	public static <T> List<T> dusts(List<T> stacks, Predicate<T> usable, BiPredicate<T, T> same) {
		List<T> out = new ArrayList<>();
		for (T stack : stacks) {
			if (usable.test(stack) && out.stream().noneMatch(o -> same.test(o, stack))) {
				out.add(stack);
			}
		}
		return out;
	}

	/**
	 * The styles a player may preview: all of {@code styles} once {@code known} reaches {@code styleLevel} (every style
	 * unlocks together), none before.
	 */
	public static <T> List<T> knownStyles(List<T> styles, int styleLevel, int known) {
		return known >= styleLevel ? List.copyOf(styles) : List.of();
	}
}
