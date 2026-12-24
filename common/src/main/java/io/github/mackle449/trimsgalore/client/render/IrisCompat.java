package io.github.mackle449.trimsgalore.client.render;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.platform.Services;
import java.lang.reflect.Method;
import net.minecraft.Util;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

/**
 * The only door to Iris, without depending on it: its public v0 API ({@code IrisApi.getInstance()}) is looked up by
 * reflection once. Everything answers "no Iris" when Iris is absent or the API can't be reached.
 *
 * <p>Who asks: the lit parts of worn trims add an emissive pass ({@link ShaderGlow}); Voided routes its world draws ({@code VoidedRoute}).
 * 1.21.1's Iris has no {@code assignPipeline}: it swaps vanilla's shader getters for the pack's programs by itself.
 *
 * <p>{@link #shaderPackInUse} is cached for {@link #RECHECK_NANOS} (about a frame): renderers ask per piece and per
 * item every frame, and a reflective call each time added up with several Voided wearers in view. A pack change reloads
 * shaders anyway, so a few milliseconds of lag never shows. Render thread only.
 */
public final class IrisCompat {
	/** Iris, as renderers care: not there, there without a shader pack, or drawing with one. */
	public enum State {
		ABSENT, NO_PACK, PACK
	}

	/** How long an answer is reused (5 ms: at most a frame at 200 fps). */
	static final long RECHECK_NANOS = 5_000_000L;

	private static Class<?> type;
	private static Object api;
	private static Method inUse;
	private static Method shadowPass;
	private static boolean resolved;
	private static boolean cached;
	private static long checkedAt;
	private static boolean everChecked;

	private IrisCompat() {
	}

	private static void resolve() {
		if (resolved) {
			return;
		}
		resolved = true;
		if (Services.PLATFORM.isModLoaded("iris")) {
			try {
				type = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
				api = type.getMethod("getInstance").invoke(null);
				inUse = type.getMethod("isShaderPackInUse");
				shadowPass = type.getMethod("isRenderingShadowPass");
			} catch (ReflectiveOperationException | RuntimeException e) {
				TrimsGalore.LOGGER.warn("Iris is loaded but its API is unreachable; assuming no shader pack", e);
				inUse = null;
			}
		}
	}

	/** Iris is loaded but can't be asked: what needs to know whether a pack draws falls back to the plain trim. */
	public static boolean unreachable() {
		resolve();
		return inUse == null && Services.PLATFORM.isModLoaded("iris");
	}

	public static State state() {
		boolean pack = shaderPackInUse();
		return inUse == null ? State.ABSENT : pack ? State.PACK : State.NO_PACK;
	}

	public static boolean shaderPackInUse() {
		resolve();
		if (inUse == null) {
			return false;
		}
		long now = Util.getNanos();
		if (everChecked && now - checkedAt < RECHECK_NANOS) {
			return cached;
		}
		everChecked = true;
		checkedAt = now;
		try {
			cached = (boolean) inUse.invoke(api);
		} catch (ReflectiveOperationException | RuntimeException e) {
			cached = false;
		}
		return cached;
	}

	/**
	 * Iris batches entity draws and reorders them by type. It keeps vanilla's trim sheet after the armor under it by
	 * marking it a decal; our per-texture trim types need the same mark, or a trim is drawn first and painted over.
	 * Call once per type. Returns {@code type}.
	 */
	public static RenderType asDecal(RenderType type) {
		return mark(type, "OPAQUE_DECAL");
	}

	/**
	 * A type built with {@code RenderType}'s constructor is transparent to Iris's batching; this one draws with the opaque
	 * types, before every transparent one. Call once per type. Returns {@code type}.
	 */
	public static RenderType asOpaque(RenderType type) {
		return mark(type, "OPAQUE");
	}

	private static RenderType mark(RenderType type, String order) {
		if (Services.PLATFORM.isModLoaded("iris")) {
			try {
				Class<?> holder = Class.forName("net.irisshaders.batchedentityrendering.impl.BlendingStateHolder");
				Class<?> kind = Class.forName("net.irisshaders.batchedentityrendering.impl.TransparencyType");
				holder.getMethod("setTransparencyType", kind).invoke(type, kind.getField(order).get(null));
			} catch (ReflectiveOperationException | RuntimeException e) {
				TrimsGalore.LOGGER.warn("Could not mark a trim render type for Iris; shaders may hide some trims", e);
			}
		}
		return type;
	}

	/**
	 * Iris orders a frame's render types itself, keeping the request order only inside a "group". Its hand pass has none
	 * (and ignores {@code endBatch}), and an entity's one group also records layer -> the next item's base, a cycle it may
	 * break the wrong way; either draws a layer before its own base, which then paints over it. Gives this item a group
	 * of its own with {@code base} first, so what is requested next draws after it; run the result when done. Does
	 * nothing without Iris.
	 */
	public static Runnable inOrder(MultiBufferSource buffers, RenderType base) {
		if (Services.PLATFORM.isModLoaded("iris")) {
			try {
				Class<?> groupable = Class.forName("net.irisshaders.batchedentityrendering.impl.Groupable");
				if (groupable.isInstance(buffers)) {
					Method begin = groupable.getMethod("startGroup");
					Method end = groupable.getMethod("endGroup");
					boolean outer = !(boolean) groupable.getMethod("maybeStartGroup").invoke(buffers);
					if (outer) {
						end.invoke(buffers);
						begin.invoke(buffers);
					}
					buffers.getBuffer(base);
					return () -> {
						try {
							end.invoke(buffers);
							if (outer) {
								begin.invoke(buffers);
							}
						} catch (ReflectiveOperationException e) {
							throw new IllegalStateException("Could not end an Iris render group", e);
						}
					};
				}
			} catch (ReflectiveOperationException e) {
				TrimsGalore.LOGGER.warn("Could not group an item's draws for Iris; shaders may hide some held trims", e);
			}
		}
		return () -> { };
	}

	/** Whether Iris is drawing its shadow map now (never cached: it flips within a frame). */
	public static boolean renderingShadowPass() {
		resolve();
		if (inUse == null) {
			return false;
		}
		try {
			return (boolean) shadowPass.invoke(api);
		} catch (ReflectiveOperationException | RuntimeException e) {
			return false;
		}
	}
}
