package io.github.mackle449.trimsgalore.trim;

import io.github.mackle449.trimsgalore.TrimsGalore;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;

public final class TrimsGaloreComponents {
	public static final DataComponentType<TrimsGaloreTrim> TRIM = Registry.register(
		BuiltInRegistries.DATA_COMPONENT_TYPE,
		TrimsGalore.id("trim"),
		DataComponentType.<TrimsGaloreTrim>builder()
			.persistent(TrimsGaloreTrim.CODEC)
			.networkSynchronized(TrimsGaloreTrim.STREAM_CODEC)
			.build());

	private TrimsGaloreComponents() {
	}

	/** Forces class initialization, which registers the component. */
	public static void register() {
	}
}
