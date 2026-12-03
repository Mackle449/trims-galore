package io.github.mackle449.trimsgalore.client;

/**
 * The paging math of {@link IconPicker}'s grid (pure): square cells of {@link #CELL} px in a frame of
 * {@link #PAD} px padding, with {@link #BAR} px reserved at the right for the scrollbar (always, so the columns never
 * change when the entry count does). The scrollbar exists only when the entries overflow the visible rows.
 *
 * @param cols  columns (at least 1)
 * @param rows  visible rows (at least 1)
 * @param count entries
 */
public record PickerGrid(int cols, int rows, int count) {
	public static final int CELL = 18;
	public static final int PAD = 3;
	public static final int BAR = 6;

	public PickerGrid {
		cols = Math.max(1, cols);
		rows = Math.max(1, rows);
		count = Math.max(0, count);
	}

	/** The grid that fits a frame of {@code width} x {@code height} px (the height left under any tab row). */
	public static PickerGrid fit(int width, int height, int count) {
		return new PickerGrid((width - 2 * PAD - BAR) / CELL, (height - 2 * PAD) / CELL, count);
	}

	/** Frame width for {@code cols} columns. */
	public static int widthFor(int cols) {
		return 2 * PAD + BAR + cols * CELL;
	}

	/** Frame height for {@code rows} rows. */
	public static int heightFor(int rows) {
		return 2 * PAD + rows * CELL;
	}

	/** Rows all entries need. */
	public int totalRows() {
		return (count + cols - 1) / cols;
	}

	public boolean overflows() {
		return totalRows() > rows;
	}

	/** The largest scroll offset, in rows. */
	public int maxScroll() {
		return Math.max(0, totalRows() - rows);
	}

	public int clamp(int scroll) {
		return Math.max(0, Math.min(scroll, maxScroll()));
	}

	/** {@code scroll} moved one row per wheel notch (positive wheel = up), clamped. */
	public int scrolled(int scroll, double wheel) {
		return clamp(scroll - (int) Math.signum(wheel));
	}

	/** Index of the entry at grid-relative pixel ({@code x}, {@code y}) with {@code scroll} rows scrolled off, or -1. */
	public int indexAt(int scroll, int x, int y) {
		if (x < 0 || y < 0 || x >= cols * CELL || y >= rows * CELL) {
			return -1;
		}
		int index = (clamp(scroll) + y / CELL) * cols + x / CELL;
		return index < count ? index : -1;
	}

	/** Scrollbar thumb height in px for a track of {@code track} px (the whole track when nothing overflows). */
	public int thumbHeight(int track) {
		return overflows() ? Math.max(8, track * rows / totalRows()) : track;
	}

	/** Scrollbar thumb offset in px from the track top. */
	public int thumbOffset(int scroll, int track) {
		int max = maxScroll();
		return max == 0 ? 0 : (track - thumbHeight(track)) * clamp(scroll) / max;
	}
}
