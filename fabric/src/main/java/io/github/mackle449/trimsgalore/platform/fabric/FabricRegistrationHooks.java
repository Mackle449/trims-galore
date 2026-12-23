package io.github.mackle449.trimsgalore.platform.fabric;

import io.github.mackle449.trimsgalore.platform.Registered;
import io.github.mackle449.trimsgalore.platform.RegistrationHooks;
import java.util.function.Supplier;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;

/** Registers immediately, so ids, order and behaviour match a plain {@code Registry.register}. */
public final class FabricRegistrationHooks implements RegistrationHooks {
	public FabricRegistrationHooks() {
	}

	@Override
	@SuppressWarnings("unchecked")
	public <T, V extends T> Registered<V> register(ResourceKey<? extends Registry<T>> registry, ResourceLocation id, Supplier<V> factory) {
		Registry<?> raw = BuiltInRegistries.REGISTRY.get(registry.location());
		if (raw == null) {
			throw new IllegalStateException("Unknown registry " + registry.location());
		}
		V value = factory.get();
		Registry.register((Registry<T>) raw, id, value);
		return new Entry<>(value, (ResourceKey<? super V>) ResourceKey.create(registry, id));
	}

	private record Entry<V>(V get, ResourceKey<? super V> key) implements Registered<V> {
	}
}
