package io.github.mackle449.trimsgalore.client.station;

import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** The two widgets of the station's load popup. */
final class LoadPopupWidgets {
	private LoadPopupWidgets() {
	}

	/** A design button: the name scrolls inside it; the optional 16 px item icon sits outside, left of the button. */
	static final class DesignButton extends Button {
		/** Icon cell (16 px + gap) left of the button. */
		static final int ICON_SPACE = 18;
		private ItemStack icon = ItemStack.EMPTY;

		DesignButton(int x, int y, int width, int height, OnPress onPress) {
			super(x, y, width, height, Component.empty(), onPress, DEFAULT_NARRATION);
		}

		void setIcon(ItemStack icon) {
			this.icon = icon;
		}

		@Override
		protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
			super.renderWidget(g, mouseX, mouseY, partialTick); // the sprite and the scrolling name
			if (!icon.isEmpty()) {
				g.renderItem(icon, getX() - ICON_SPACE, getY() + (getHeight() - 16) / 2);
			}
		}

		@Override
		public void renderString(GuiGraphics g, Font font, int color) {
			renderScrollingString(g, font, 3, color);
		}
	}

	/** Vanilla's tick box at {@link #BOX} px with a white label (vanilla's own checkbox is too wide for four in a row). */
	static final class TickBox extends AbstractButton {
		static final int BOX = 12;
		private static final int GAP = 3;

		private final BooleanSupplier selected;
		private final Runnable toggle;

		TickBox(int x, int y, Component label, BooleanSupplier selected, Runnable toggle) {
			super(x, y, width(label), BOX, label);
			this.selected = selected;
			this.toggle = toggle;
		}

		static int width(Component label) {
			return BOX + GAP + Minecraft.getInstance().font.width(label);
		}

		@Override
		public void onPress() {
			toggle.run();
		}

		@Override
		protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
			String sprite = "widget/checkbox" + (selected.getAsBoolean() ? "_selected" : "") + (isHoveredOrFocused() ? "_highlighted" : "");
			g.blitSprite(ResourceLocation.withDefaultNamespace(sprite), getX(), getY(), BOX, BOX);
			g.drawString(Minecraft.getInstance().font, getMessage(), getX() + BOX + GAP, getY() + 2, 0xFFFFFFFF, false);
		}

		@Override
		protected void updateWidgetNarration(NarrationElementOutput output) {
			defaultButtonNarrationText(output);
		}
	}
}
