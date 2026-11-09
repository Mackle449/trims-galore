package io.github.mackle449.trimsgalore.client.render.overlay;

/**
 * A palette-independent overlay for animated trim styles (phase 3 step 3): per-pixel intensity masks, one per frame,
 * drawn over the trim as a second, full-bright pass tinted with the trim palette's lightest color. Implementations
 * are pure (no GL, no Minecraft classes), so they are unit-testable.
 */
public interface OverlayMask {
	/** Frames in one loop of the animation (at least 1). */
	int frameCount();

	/** The frame to show at a client time in ticks (game time plus partial tick); always in [0, frameCount). */
	int frameAt(double timeTicks);

	/**
	 * Fills {@code outAlpha} (length width * height, row-major) with this frame's overlay intensity in [0, 255].
	 * {@code trimAlpha} is the base trim texture's alpha per pixel: pixels with trimAlpha 0 are not trim and must get 0.
	 */
	void fill(int frame, int width, int height, int[] trimAlpha, int[] outAlpha);
}
