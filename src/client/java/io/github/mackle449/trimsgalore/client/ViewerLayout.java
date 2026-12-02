package io.github.mackle449.trimsgalore.client;

/**
 * Where the shared 3D panel ({@link PreviewViewer}) goes, and its parts' sizes (panel-relative): pure numbers, so
 * both screens place it identically and a test can pin them.
 */
public final class ViewerLayout {
	public static final int PANEL_W = 160;
	/** Space between the GUI and the panel. */
	public static final int GAP = 4;
	public static final int VIEW_X = 6;
	public static final int VIEW_Y = 6;
	public static final int VIEW_W = 148;
	public static final int VIEW_H = 208;
	public static final int RESET_Y = 220;
	public static final int RESET_W = 48;
	public static final int WALK_W = 64;
	public static final int BUTTON_H = 12;

	private ViewerLayout() {
	}

	/**
	 * The GUI's left edge: with the panel open and room for both, the pair is centered; else {@code defaultLeft} (the
	 * screen's own centered position).
	 */
	public static int guiLeft(int screenWidth, int imageWidth, int defaultLeft, boolean open) {
		int total = imageWidth + GAP + PANEL_W;
		return open && screenWidth >= total ? (screenWidth - total) / 2 : defaultLeft;
	}

	/** The panel's left edge: beside the GUI, or against the screen's right edge (over the GUI if it must) when too narrow. */
	public static int panelX(int screenWidth, int guiLeft, int imageWidth) {
		return Math.max(0, Math.min(guiLeft + imageWidth + GAP, screenWidth - PANEL_W));
	}

	/** True when the panel could not fit beside the GUI and lies over it. */
	public static boolean overlays(int panelX, int guiLeft, int imageWidth) {
		return panelX < guiLeft + imageWidth + GAP;
	}

	/** True if the point is inside the panel's box (the GUI's height tall). */
	public static boolean inPanel(double mx, double my, int panelX, int top, int imageHeight) {
		return mx >= panelX && mx < panelX + PANEL_W && my >= top && my < top + imageHeight;
	}

	/** True if the point is inside the view well. */
	public static boolean inView(double mx, double my, int panelX, int top) {
		return mx >= panelX + VIEW_X && mx < panelX + VIEW_X + VIEW_W && my >= top + VIEW_Y && my < top + VIEW_Y + VIEW_H;
	}
}
