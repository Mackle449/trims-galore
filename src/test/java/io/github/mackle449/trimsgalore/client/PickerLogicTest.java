package io.github.mackle449.trimsgalore.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** The picker's paging/grid math and the lists its tabs offer. */
class PickerLogicTest {
	@Test
	void gridFitsTheFrame() {
		PickerGrid g = PickerGrid.fit(200, 99, 12); // the station box under its tab row
		assertEquals(10, g.cols());
		assertEquals(5, g.rows());
		assertEquals(2, g.totalRows());
		assertFalse(g.overflows());
		assertEquals(0, g.maxScroll());
		assertEquals(192, PickerGrid.widthFor(10));
		assertEquals(96, PickerGrid.heightFor(5));
	}

	@Test
	void scrollbarOnlyWhenOverflowing() {
		PickerGrid fits = new PickerGrid(7, 3, 21);
		assertFalse(fits.overflows());
		PickerGrid over = new PickerGrid(7, 3, 22);
		assertTrue(over.overflows());
		assertEquals(1, over.maxScroll());
		assertEquals(0, over.clamp(-4));
		assertEquals(1, over.clamp(9));
		assertEquals(1, over.scrolled(0, -1.0)); // wheel down = next row
		assertEquals(0, over.scrolled(1, 1.0));
		assertEquals(0, over.scrolled(0, 1.0));
	}

	@Test
	void indexAtMapsPixelsToEntries() {
		PickerGrid g = new PickerGrid(4, 2, 7);
		assertEquals(0, g.indexAt(0, 0, 0));
		assertEquals(1, g.indexAt(0, 18, 17));
		assertEquals(4, g.indexAt(0, 0, 18));
		assertEquals(6, g.indexAt(0, 40, 20));
		assertEquals(-1, g.indexAt(0, 60, 20)); // past the last entry
		assertEquals(-1, g.indexAt(0, 72, 0)); // right of the grid
		assertEquals(-1, g.indexAt(0, -1, 0));
		assertEquals(0, g.indexAt(1, 0, 0)); // scroll clamps to the max of 0 (both rows fit)
	}

	@Test
	void indexAtHonoursScroll() {
		PickerGrid g = new PickerGrid(3, 2, 10); // 4 rows, scroll 0..2
		assertEquals(6, g.indexAt(2, 0, 0));
		assertEquals(9, g.indexAt(2, 0, 18));
		assertEquals(-1, g.indexAt(2, 20, 18));
	}

	@Test
	void thumbTracksScroll() {
		PickerGrid g = new PickerGrid(3, 2, 12); // 4 rows, 2 visible, max scroll 2
		assertEquals(18, g.thumbHeight(36));
		assertEquals(0, g.thumbOffset(0, 36));
		assertEquals(18, g.thumbOffset(2, 36));
		assertEquals(36, new PickerGrid(3, 2, 4).thumbHeight(36));
	}

	@Test
	void inventoryDustsKeepOrderAndDropDuplicatesAndOthers() {
		List<String> slots = List.of("", "gold", "tuned", "gold", "dirt", "special", "tuned");
		List<String> out = PreviewChoices.dusts(slots, s -> !s.isEmpty() && !s.equals("dirt"), String::equals);
		assertEquals(List.of("gold", "tuned", "special"), out);
		assertEquals(List.of(), PreviewChoices.dusts(List.of(), s -> true, String::equals));
	}

	@Test
	void stylesListOnlyAtTheKnowledgeLevel() {
		List<String> styles = List.of("pulsing", "slime");
		assertEquals(styles, PreviewChoices.knownStyles(styles, 6, 6));
		assertEquals(styles, PreviewChoices.knownStyles(styles, 0, 0));
		assertEquals(List.of(), PreviewChoices.knownStyles(styles, 6, 5));
	}
}
