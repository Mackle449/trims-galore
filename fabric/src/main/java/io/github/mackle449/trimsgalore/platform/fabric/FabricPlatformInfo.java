package io.github.mackle449.trimsgalore.platform.fabric;

import io.github.mackle449.trimsgalore.platform.PlatformInfo;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import net.fabricmc.loader.api.FabricLoader;

public final class FabricPlatformInfo implements PlatformInfo {
	public FabricPlatformInfo() {
	}

	@Override
	public Path configDir() {
		return FabricLoader.getInstance().getConfigDir();
	}

	@Override
	public boolean isModLoaded(String modId) {
		return FabricLoader.getInstance().isModLoaded(modId);
	}

	@Override
	public boolean isDevelopmentEnvironment() {
		return FabricLoader.getInstance().isDevelopmentEnvironment();
	}

	@Override
	public Optional<byte[]> readModResource(String path) {
		for (var mod : FabricLoader.getInstance().getAllMods()) {
			String id = mod.getMetadata().getId();
			if (id.equals("minecraft") || id.equals("java")) {
				continue;
			}
			Optional<Path> file = mod.findPath(path);
			if (file.isPresent() && Files.isRegularFile(file.get())) {
				try {
					return Optional.of(Files.readAllBytes(file.get()));
				} catch (java.io.IOException e) {
					return Optional.empty();
				}
			}
		}
		return Optional.empty();
	}
}
