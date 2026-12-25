package io.github.mackle449.trimsgalore.platform.forge;

import io.github.mackle449.trimsgalore.platform.Registered;
import io.github.mackle449.trimsgalore.platform.RegistrationHooks;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** One {@link DeferredRegister} per registry, made on first use and registered on the mod bus then. */
public final class ForgeRegistrationHooks implements RegistrationHooks {
	private final Map<ResourceKey<?>, DeferredRegister<?>> registers = new HashMap<>();

	public ForgeRegistrationHooks() {
	}

	@Override
	@SuppressWarnings("unchecked")
	public <T, V extends T> Registered<V> register(ResourceKey<? extends Registry<T>> registry, ResourceLocation id, Supplier<V> factory) {
		var bus = ForgeBus.mod();
		DeferredRegister<T> register = (DeferredRegister<T>) registers.computeIfAbsent(registry, key -> {
			DeferredRegister<T> created = DeferredRegister.create(registry, id.getNamespace());
			created.register(bus);
			return created;
		});
		// Every id of ours is in our namespace; DeferredRegister takes only the path.
		if (!id.getNamespace().equals("trimsgalore")) {
			throw new IllegalArgumentException("Not our namespace: " + id);
		}
		return new Entry<>(register.register(id.getPath(), factory));
	}

	private record Entry<V>(RegistryObject<V> holder) implements Registered<V> {
		@Override
		@SuppressWarnings("unchecked")
		public ResourceKey<? super V> key() {
			return holder.getKey();
		}

		@Override
		public V get() {
			if (!holder.isPresent()) {
				throw new IllegalStateException(holder.getId() + " is not registered yet");
			}
			return holder.get();
		}
	}
}
