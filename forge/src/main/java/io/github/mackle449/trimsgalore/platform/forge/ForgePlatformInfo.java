package io.github.mackle449.trimsgalore.platform.forge;

import io.github.mackle449.trimsgalore.platform.PlatformInfo;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLPaths;

public final class ForgePlatformInfo implements PlatformInfo {
	public ForgePlatformInfo() {
	}

	@Override
	public Path configDir() {
		return FMLPaths.CONFIGDIR.get();
	}

	@Override
	public boolean isModLoaded(String modId) {
		return ModList.get().isLoaded(modId);
	}

	@Override
	public boolean isDevelopmentEnvironment() {
		return !FMLEnvironment.production;
	}

	@Override
	public Optional<byte[]> readModResource(String path) {
		for (var info : ModList.get().getModFiles()) {
			if (info.getMods().stream().anyMatch(m -> m.getModId().equals("minecraft") || m.getModId().equals("forge"))) {
				continue;
			}
			Path file = info.getFile().findResource(path.split("/"));
			if (Files.isRegularFile(file)) {
				try {
					return Optional.of(Files.readAllBytes(file));
				} catch (java.io.IOException e) {
					return Optional.empty();
				}
			}
		}
		return Optional.empty();
	}
}
