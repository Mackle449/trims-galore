package io.github.mackle449.trimsgalore.client;

import io.github.mackle449.trimsgalore.client.mixin.HoveredSlotAccessor;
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
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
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
		return Minecraft.getInstance().hasShiftDown();
	}

	@Override
	public Optional<TrimPalette> palette(PaletteSource source) {
		return switch (source) {
			case PaletteSource.Colors colors -> Optional.of(colors.palette());
			case PaletteSource.Blend blend -> BlendPaletteResolver.resolve(blend.composition(), Optional.empty());
			case PaletteSource.Ref ref -> BlendPaletteResolver.palette(ref.paletteId());
		};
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
	private boolean copy(Screen screen, KeyEvent event) {
		if (!(screen instanceof AbstractContainerScreen<?> container) || event.shortcutKey() != 'c'
				|| !event.hasControlDownWithQuirk() || event.hasAltDown()) {
			return false;
		}
		SlotWidget hovered = ((HoveredSlotAccessor) container).trimsgalore$hoveredSlot();
		Slot slot = hovered == null ? null : hovered.slot();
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
		if (screen instanceof AbstractRecipeBookScreen<?> book && selected(book.recipeBookComponent.searchBox)) {
			return true;
		}
		return screen.children().stream().anyMatch(TooltipClient::selected);
	}

	private static boolean selected(GuiEventListener widget) {
		return widget instanceof EditBox box && box.isFocused() && !box.getHighlighted().isEmpty();
	}
}
