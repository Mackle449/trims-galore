package io.github.mackle449.trimsgalore.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ViewerLayoutTest {
	@Test
	void roomForBothCentersThePair() {
		// 320 + 4 + 160 = 484 wide: on a 600 screen the pair starts at 58 and the panel sits 4 right of the GUI
		int left = ViewerLayout.guiLeft(600, 320, 140, true);
		assertEquals(58, left);
		int panel = ViewerLayout.panelX(600, left, 320);
		assertEquals(left + 320 + ViewerLayout.GAP, panel);
		assertFalse(ViewerLayout.overlays(panel, left, 320));
	}

	@Test
	void closedPanelKeepsTheGuiWhereItIs() {
		assertEquals(140, ViewerLayout.guiLeft(600, 320, 140, false));
	}

	@Test
	void tooNarrowOverlaysAgainstTheRightEdge() {
		int left = ViewerLayout.guiLeft(400, 320, 40, true);
		assertEquals(40, left);
		int panel = ViewerLayout.panelX(400, left, 320);
		assertEquals(400 - ViewerLayout.PANEL_W, panel);
		assertTrue(ViewerLayout.overlays(panel, left, 320));
		assertEquals(0, ViewerLayout.panelX(100, 0, 320));
	}

	@Test
	void exactFitIsBeside() {
		assertEquals(0, ViewerLayout.guiLeft(484, 320, 82, true));
		assertFalse(ViewerLayout.overlays(ViewerLayout.panelX(484, 0, 320), 0, 320));
	}

	@Test
	void hitBoxes() {
		assertTrue(ViewerLayout.inPanel(500, 10, 500, 10, 240));
		assertFalse(ViewerLayout.inPanel(660, 10, 500, 10, 240));
		assertTrue(ViewerLayout.inView(506, 16, 500, 10));
		assertFalse(ViewerLayout.inView(505, 16, 500, 10));
		assertFalse(ViewerLayout.inView(506, 16 + ViewerLayout.VIEW_H, 500, 10));
	}

	@Test
	void toggleIsTheSameTopRightSpotOnEveryGui() {
		// station 304 wide, tuner 320 wide: 8 from the right edge, 80x12, on the top row
		assertEquals(216, ViewerLayout.toggleX(304));
		assertEquals(232, ViewerLayout.toggleX(320));
		assertEquals(304 - ViewerLayout.TOGGLE_INSET, ViewerLayout.toggleX(304) + ViewerLayout.TOGGLE_W);
		assertEquals(320 - ViewerLayout.TOGGLE_INSET, ViewerLayout.toggleX(320) + ViewerLayout.TOGGLE_W);
		assertEquals(80, ViewerLayout.TOGGLE_W);
		assertEquals(12, ViewerLayout.BUTTON_H);
	}

	@Test
	void panelButtonRowFitsWithTheCloseButton() {
		assertEquals(ViewerLayout.resetX() + ViewerLayout.RESET_W + ViewerLayout.ROW_GAP, ViewerLayout.walkX());
		assertEquals(ViewerLayout.walkX() + ViewerLayout.WALK_W + ViewerLayout.ROW_GAP, ViewerLayout.closeX());
		// inside the well's width (the row ends with the well)
		assertTrue(ViewerLayout.closeX() + ViewerLayout.CLOSE_W <= ViewerLayout.VIEW_X + ViewerLayout.VIEW_W);
		assertTrue(ViewerLayout.RESET_Y + ViewerLayout.BUTTON_H < 240);
	}

	@Test
	void armorSetsAreOneListWithChainmail() {
		assertEquals(7, ArmorSets.FULL.size());
		assertTrue(ArmorSets.FULL.contains("chainmail"));
		assertEquals(ArmorSets.FULL, ArmorSets.ALL.subList(0, 7));
	}
}
