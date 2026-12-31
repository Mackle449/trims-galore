package io.github.mackle449.trimsgalore.client;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.mackle449.trimsgalore.client.render.BlendPaletteResolver;
import io.github.mackle449.trimsgalore.client.tuner.TunerSettingLines;
import io.github.mackle449.trimsgalore.platform.ClientServices;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.StyleEffect;
import io.github.mackle449.trimsgalore.trim.StyleParamSpec;
import io.github.mackle449.trimsgalore.trim.StyleParams;
import io.github.mackle449.trimsgalore.trim.TooltipView;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import io.github.mackle449.trimsgalore.trim.TrimTooltip;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeUpdateListener;
import net.minecraft.network.chat.Component;
import net.minecraft.Util;
import net.minecraft.world.inventory.Slot;

/** The client's side of the item tooltips: Shift, colors, settings lines, and Ctrl+C on a hovered slot. */
final class TooltipClient implements TooltipView {
	private static final long COPIED_MS = 2000;

	private String copied;
	private long copiedAt;

	static void register() {
		TooltipClient client = new TooltipClient();
		TrimTooltip.view = client;
		ClientServices.EVENTS.onScreenKeyPressed(client::copy);
	}

	@Override
	public boolean shiftDown() {
		return Screen.hasShiftDown();
	}

	@Override
	public Optional<TrimPalette> palette(PaletteSource source) {
		if (source instanceof PaletteSource.Colors colors) {
			return Optional.of(colors.palette());
		}
		if (source instanceof PaletteSource.Blend blend) {
			return BlendPaletteResolver.resolve(blend.composition(), Optional.empty());
		}
		return BlendPaletteResolver.palette(((PaletteSource.Ref) source).paletteId());
	}

	@Override
	public List<Component> settings(StyleEffect effect, Map<String, StyleParamSpec> specs, Optional<StyleParams> params) {
		return TunerSettingLines.of(effect, specs, params);
	}

	@Override
	public boolean justCopied(String text) {
		return text.equals(copied) && Util.getMillis() - copiedAt < COPIED_MS;
	}

	/** Ctrl+C (Command on a Mac) with the cursor on a slot; not {@code isCopy()}, which is false while Shift is held. */
	private boolean copy(Screen screen, int key) {
		if (!(screen instanceof AbstractContainerScreen<?> container) || key != InputConstants.KEY_C
				|| !Screen.hasControlDown() || Screen.hasAltDown()) {
			return false;
		}
		Slot slot = container.hoveredSlot;
		if (slot == null || !slot.hasItem() || textSelected(screen)) {
			return false;
		}
		List<String> codes = TrimTooltip.share(slot.getItem()).codes();
		if (codes.isEmpty()) {
			return false;
		}
		copied = String.join(" ", codes);
		copiedAt = Util.getMillis();
		Minecraft.getInstance().keyboardHandler.setClipboard(copied);
		return true;
	}

	private static boolean textSelected(Screen screen) {
		// The recipe book's search box is not one of the screen's children.
		if (screen instanceof RecipeUpdateListener book && selected(book.getRecipeBookComponent().searchBox)) {
			return true;
		}
		return screen.children().stream().anyMatch(TooltipClient::selected);
	}

	private static boolean selected(GuiEventListener widget) {
		return widget instanceof EditBox box && box.isFocused() && !box.getHighlighted().isEmpty();
	}
}
