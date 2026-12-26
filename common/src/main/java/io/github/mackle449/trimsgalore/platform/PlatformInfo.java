package io.github.mackle449.trimsgalore.platform;

import java.nio.file.Path;
import java.util.Optional;

/** Facts about the running mod loader. */
public interface PlatformInfo {
	/** The loader's config directory. */
	Path configDir();

	/** Whether a mod with this id is loaded. */
	boolean isModLoaded(String modId);

	/** Whether the game runs from a development environment. */
	boolean isDevelopmentEnvironment();

	/**
	 * The bytes of a file inside any non-vanilla mod's jar (path like {@code assets/ns/items/x.json}), first hit;
	 * empty if none has it or reading fails.
	 */
	Optional<byte[]> readModResource(String path);
}
