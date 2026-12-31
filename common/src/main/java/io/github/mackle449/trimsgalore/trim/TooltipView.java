package io.github.mackle449.trimsgalore.trim;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.chat.Component;

/**
 * The client state tooltips need, so common code loads no client class. The defaults are a dedicated server's view; the
 * client swaps {@link TrimTooltip#view} at init.
 */
public interface TooltipView {
	default boolean shiftDown() {
		return false;
	}

	/** The 8 colors {@code source} shows as, when they can be resolved here (never on a server). */
	default Optional<TrimPalette> palette(PaletteSource source) {
		return Optional.empty();
	}

	/** The style's settings that differ from its defaults, one line each, in the Dust Tuner's words. */
	default List<Component> settings(StyleEffect effect, Map<String, StyleParamSpec> specs, Optional<StyleParams> params) {
		return List.of();
	}

	/** Whether {@code text} was copied a moment ago. */
	default boolean justCopied(String text) {
		return false;
	}
}
