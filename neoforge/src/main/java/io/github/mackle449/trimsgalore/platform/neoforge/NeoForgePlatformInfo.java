package io.github.mackle449.trimsgalore.platform.neoforge;

import io.github.mackle449.trimsgalore.platform.PlatformInfo;
import java.nio.file.Path;
import java.util.Optional;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;

public final class NeoForgePlatformInfo implements PlatformInfo {
	public NeoForgePlatformInfo() {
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
		return !FMLEnvironment.isProduction();
	}

	@Override
	public Optional<byte[]> readModResource(String path) {
		for (var info : ModList.get().getModFiles()) {
			if (info.getMods().stream().anyMatch(m -> m.getModId().equals("minecraft") || m.getModId().equals("neoforge"))) {
				continue;
			}
			var contents = info.getFile().getContents();
			if (contents.findFile(path).isPresent()) {
				try {
					return Optional.of(contents.readFile(path));
				} catch (java.io.IOException e) {
					return Optional.empty();
				}
			}
		}
		return Optional.empty();
	}
}
