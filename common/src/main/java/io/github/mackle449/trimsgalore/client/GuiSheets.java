package io.github.mackle449.trimsgalore.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * 1.20.1 has no GUI sprites: the vanilla widget looks our custom-drawn controls borrow, cut from vanilla's own sheets at
 * runtime (with the same source rectangles vanilla's widgets use), so resource packs restyle them too.
 */
public final class GuiSheets {
	private static final ResourceLocation STATS_ICONS = new ResourceLocation("textures/gui/container/stats_icons.png");
	private static final ResourceLocation WIDGETS = new ResourceLocation("textures/gui/widgets.png");
	private static final ResourceLocation SLIDER = new ResourceLocation("textures/gui/slider.png");
	private static final ResourceLocation CHECKBOX = new ResourceLocation("textures/gui/checkbox.png");

	private GuiSheets() {
	}

	/** The 18 x 18 container slot, top left at ({@code x}, {@code y}). */
	public static void slot(GuiGraphics g, int x, int y) {
		g.blit(STATS_ICONS, x, y, 0, 0, 18, 18, 128, 128);
	}

	public static void button(GuiGraphics g, int x, int y, int w, int h, boolean active, boolean hover) {
		g.blitNineSliced(WIDGETS, x, y, w, h, 20, 4, 200, 20, 0, 46 + (!active ? 0 : hover ? 40 : 20));
	}

	public static void slider(GuiGraphics g, int x, int y, int w, int h, boolean hover) {
		g.blitNineSliced(SLIDER, x, y, w, h, 20, 4, 200, 20, 0, hover ? 20 : 0);
	}

	/** The slider's 8 x 20 handle. */
	public static void handle(GuiGraphics g, int x, int y, boolean hover) {
		g.blitNineSliced(SLIDER, x, y, 8, 20, 20, 4, 200, 20, 0, hover ? 60 : 40);
	}

	/** The 20 x 20 checkbox. */
	public static void checkbox(GuiGraphics g, int x, int y, boolean on, boolean hover) {
		checkbox(g, x, y, 20, on, hover);
	}

	/** The checkbox scaled to {@code size} x {@code size}. */
	public static void checkbox(GuiGraphics g, int x, int y, int size, boolean on, boolean hover) {
		g.blit(CHECKBOX, x, y, size, size, hover ? 20 : 0, on ? 20 : 0, 20, 20, 64, 64);
	}
}
