package io.github.mackle449.trimsgalore.client.render.voided;

import io.github.mackle449.trimsgalore.TrimsGalore;
import java.lang.reflect.Method;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Whether an Iris shader pack is active, without depending on Iris: its public API ({@code IrisApi.getInstance()
 * .isShaderPackInUse()}) is looked up by reflection once. Iris ignores mod core shaders while a pack is in use, so
 * Voided falls back to vanilla's end portal render type then. False when Iris is absent or the API can't be reached.
 */
public final class IrisCompat {
	private static Object api;
	private static Method inUse;
	private static boolean resolved;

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
		try {
			return (boolean) inUse.invoke(api);
		} catch (ReflectiveOperationException | RuntimeException e) {
			return false;
		}
	}
}
