package io.github.mackle449.trimsgalore.client.render.voided;

import io.github.mackle449.trimsgalore.TrimsGalore;
import java.lang.reflect.Method;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.util.Util;

/**
 * Whether an Iris shader pack is active, without depending on Iris: its public API ({@code IrisApi.getInstance()
 * .isShaderPackInUse()}) is looked up by reflection once. Iris ignores mod core shaders while a pack is in use, so
 * Voided falls back to vanilla's end portal render type then. False when Iris is absent or the API can't be reached.
 *
 * <p>The answer is cached for {@link #RECHECK_NANOS} (about a frame): renderers ask per piece and per item every
 * frame, and a reflective call each time added up with several Voided wearers in view. A pack change reloads shaders
 * anyway, so a few milliseconds of lag never shows. Render thread only.
 */
public final class IrisCompat {
	/** How long an answer is reused (5 ms: at most a frame at 200 fps). */
	static final long RECHECK_NANOS = 5_000_000L;

	private static Object api;
	private static Method inUse;
	private static boolean resolved;
	private static boolean cached;
	private static long checkedAt;
	private static boolean everChecked;

	private IrisCompat() {
	}

	public static boolean shaderPackInUse() {
		if (!resolved) {
			resolved = true;
			if (FabricLoader.getInstance().isModLoaded("iris")) {
				try {
					Class<?> type = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
					api = type.getMethod("getInstance").invoke(null);
					inUse = type.getMethod("isShaderPackInUse");
				} catch (ReflectiveOperationException | RuntimeException e) {
					TrimsGalore.LOGGER.warn("Iris is loaded but its API is unreachable; Voided assumes no shader pack", e);
				}
			}
		}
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
}
