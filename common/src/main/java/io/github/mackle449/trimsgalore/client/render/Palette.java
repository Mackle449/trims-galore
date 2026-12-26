package io.github.mackle449.trimsgalore.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import net.minecraft.server.packs.resources.Resource;

/** A palette image's colors, row-major ARGB (26.3 has this class in vanilla; 1.21.11 keeps palettes as bare arrays). */
public final class Palette {
	private final int[] colors;

	private Palette(int[] colors) {
		this.colors = colors;
	}

	public static Palette load(Resource resource) throws IOException {
		try (InputStream in = resource.open(); NativeImage image = NativeImage.read(in)) {
			return new Palette(image.getPixels());
		}
	}

	public static Palette of(int... colors) {
		return new Palette(colors.clone());
	}

	public int get(int index) {
		return colors[index];
	}

	public int size() {
		return colors.length;
	}
}
