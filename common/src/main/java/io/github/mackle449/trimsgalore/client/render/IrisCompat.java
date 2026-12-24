package io.github.mackle449.trimsgalore.client.render;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.platform.Services;
import java.lang.reflect.Method;
import net.minecraft.Util;
import net.minecraft.client.renderer.RenderType;

/**
 * The only door to Iris, without depending on it: its public v0 API ({@code IrisApi.getInstance()}) is looked up by
 * reflection once. Everything answers "no Iris" when Iris is absent or the API can't be reached.
 *
 * <p>Who asks: the lit parts of worn trims add an emissive pass ({@link ShaderGlow}); Voided draws unstyled under a pack (B6b routes it).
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
		if (Services.PLATFORM.isModLoaded("iris")) {
			try {
				Class<?> holder = Class.forName("net.irisshaders.batchedentityrendering.impl.BlendingStateHolder");
				Class<?> kind = Class.forName("net.irisshaders.batchedentityrendering.impl.TransparencyType");
				holder.getMethod("setTransparencyType", kind).invoke(type, kind.getField("OPAQUE_DECAL").get(null));
			} catch (ReflectiveOperationException | RuntimeException e) {
				TrimsGalore.LOGGER.warn("Could not mark a trim render type for Iris; shaders may hide some trims", e);
			}
		}
		return type;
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
