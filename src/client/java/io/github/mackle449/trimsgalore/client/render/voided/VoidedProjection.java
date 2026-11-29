package io.github.mackle449.trimsgalore.client.render.voided;

/**
 * The star coordinate vanilla's end portal shader computes on the GPU ({@code projection_from_position} divided by w),
 * computed per vertex on the CPU for {@link VoidedProjected}. Interpolating it across a face is not exact, but Voided's
 * quads are one texel each, far too small for the error to show. Pure.
 */
final class VoidedProjection {
	/** Closest depth (blocks) a vertex projects from: one at or behind the camera would divide by zero or flip. */
	static final float NEAR = 0.05f;

	private VoidedProjection() {
	}

	/**
	 * Writes u, v (0-1 across the window, v up) of the view space point ({@code x}, {@code y}, {@code z}; the camera looks
	 * down {@code -z}) for a camera with {@code tanHalfFov} = tan(vertical FOV / 2) and {@code aspect} = width / height.
	 */
	static void screenUv(float x, float y, float z, float tanHalfFov, float aspect, float[] out) {
		float depth = Math.max(-z, NEAR);
		out[0] = 0.5f + 0.5f * x / (depth * tanHalfFov * aspect);
		out[1] = 0.5f + 0.5f * y / (depth * tanHalfFov);
	}
}
