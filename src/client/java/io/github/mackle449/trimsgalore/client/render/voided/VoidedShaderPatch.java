package io.github.mackle449.trimsgalore.client.render.voided;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Turns vanilla's {@code rendertype_end_portal} fragment shader, read from the client's resources at runtime (this
 * repo never contains it), into Voided's: the {@code COLORS} constant becomes a lookup into a color texture bound as
 * {@code Sampler2} ({@link VoidedColors#encode}), everything else is vanilla's. Pure; the patch fails (empty) if the
 * source no longer has the shape it expects, and the caller then draws the trim unstyled.
 */
public final class VoidedShaderPatch {
	/** The sampler holding the 16 layer colors (2 texels each, see {@link VoidedColors#encode}). */
	public static final String COLORS_SAMPLER = "Sampler2";

	private static final Pattern COLORS_CONSTANT =
		Pattern.compile("const\\s+vec3\\s*\\[\\s*\\]\\s+COLORS\\s*=\\s*vec3\\s*\\[\\s*\\]\\s*\\(([^;]*)\\)\\s*;");
	private static final Pattern COLORS_USE = Pattern.compile("\\bCOLORS\\s*\\[");
	private static final Pattern LAST_SAMPLER = Pattern.compile("uniform\\s+sampler2D\\s+Sampler1\\s*;");
	private static final Pattern NUMBER = Pattern.compile("[-+]?(?:\\d+\\.?\\d*|\\.\\d+)(?:[eE][-+]?\\d+)?");

	/** Decodes one layer color: hi and lo bytes per channel, scaled by {@link VoidedColors#RANGE}. */
	private static final String LOOKUP = """
		uniform sampler2D %1$s;

		vec3 trimsgalore_layerColor(int i) {
		    vec3 hi = texelFetch(%1$s, ivec2(i * 2, 0), 0).rgb;
		    vec3 lo = texelFetch(%1$s, ivec2(i * 2 + 1, 0), 0).rgb;
		    return (hi * 65280.0 + lo * 255.0) / 65535.0 * %2$s;
		}
		""".formatted(COLORS_SAMPLER, VoidedColors.RANGE + ".0");

	private VoidedShaderPatch() {
	}

	/** The patched source, or empty if {@code vanilla} lacks the {@code COLORS} constant or the {@code Sampler1} uniform. */
	public static Optional<String> patch(String vanilla) {
		Matcher constant = COLORS_CONSTANT.matcher(vanilla);
		if (!constant.find() || !LAST_SAMPLER.matcher(vanilla).find()) {
			return Optional.empty();
		}
		String out = vanilla.substring(0, constant.start()) + vanilla.substring(constant.end());
		if (!COLORS_USE.matcher(out).find()) {
			return Optional.empty();
		}
		out = COLORS_USE.matcher(out).replaceAll("trimsgalore_layerColor(");
		// COLORS[x] -> trimsgalore_layerColor(x]: close the call where the subscript closed.
		out = out.replaceAll("trimsgalore_layerColor\\(([^\\]]*)\\]", "trimsgalore_layerColor(int($1))");
		Matcher sampler = LAST_SAMPLER.matcher(out);
		sampler.find();
		return Optional.of(out.substring(0, sampler.end()) + "\n" + LOOKUP + out.substring(sampler.end()));
	}

	/** Vanilla's 16 layer colors (linear RGB, 48 floats) from the same source; empty if it can't be read. */
	public static Optional<float[]> vanillaColors(String vanilla) {
		Matcher constant = COLORS_CONSTANT.matcher(vanilla);
		if (!constant.find()) {
			return Optional.empty();
		}
		String body = constant.group(1).replace("vec3", " ");
		Matcher number = NUMBER.matcher(body);
		float[] out = new float[VoidedColors.LAYERS * 3];
		int n = 0;
		while (number.find()) {
			if (n == out.length) {
				return Optional.empty();
			}
			out[n++] = Float.parseFloat(number.group());
		}
		return n == out.length ? Optional.of(out) : Optional.empty();
	}
}
