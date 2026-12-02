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
	public static final int RESET_W = 40;
	public static final int WALK_W = 54;
	/** The "3D: Off" close button of the panel's button row (shown only when the panel lies over the GUI). */
	public static final int CLOSE_W = 44;
	public static final int ROW_GAP = 2;
	public static final int BUTTON_H = 12;
	/** The 3D toggle, the same on every screen: top-right of the GUI, {@link #TOGGLE_INSET} from the right edge and {@link #TOGGLE_Y} from the top. */
	public static final int TOGGLE_W = 80;
	public static final int TOGGLE_INSET = 8;
	public static final int TOGGLE_Y = 4;

	private ViewerLayout() {
	}

	/** The toggle's left edge relative to the GUI. */
	public static int toggleX(int imageWidth) {
		return imageWidth - TOGGLE_INSET - TOGGLE_W;
	}

	/** Panel-relative left edges of the Reset, Walk and Close buttons. */
	public static int resetX() {
		return VIEW_X;
	}

	public static int walkX() {
		return resetX() + RESET_W + ROW_GAP;
	}

	public static int closeX() {
		return walkX() + WALK_W + ROW_GAP;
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
