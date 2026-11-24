package io.github.mackle449.trimsgalore.client.tuner;

import io.github.mackle449.trimsgalore.client.render.RainbowPulse;
import io.github.mackle449.trimsgalore.client.render.SpecialPresets;
import io.github.mackle449.trimsgalore.trim.StyleEffect;
import io.github.mackle449.trimsgalore.trim.StyleParamSpec;
import io.github.mackle449.trimsgalore.trim.StyleParams;
import io.github.mackle449.trimsgalore.trim.StyleParams.Value;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * A special dust loaded into the tuner shows its preset (user, 2026-11-22: "special dusts load the same way, their
 * preset settings shown"): the preset palette ({@link SpecialPresets}) plus the preset effect written back as params
 * ({@link #params}). The rainbow pulse becomes its timeline (workbench {@code ADV_PRESETS.rainbow}): loop 280, fade,
 * a stop on each brightness peak, curve points (k/7, -1) and ((k+0.5)/7, 0), smooth.
 */
public final class TunerPresets {
	private TunerPresets() {
	}

	/** The rainbow pulse's timeline as Pulsing params. */
	public static Map<String, Value> rainbowPulse() {
		Map<String, Value> out = new TreeMap<>();
		List<Value.Pair> stops = new ArrayList<>();
		List<Value.Pair> curve = new ArrayList<>();
		for (int k = 0; k < 7; k++) {
			stops.add(new Value.Pair((k + 0.5) / 7, k));
			curve.add(new Value.Pair(k / 7.0, -1));
			curve.add(new Value.Pair((k + 0.5) / 7, 0));
		}
		out.put("mode", new Value.Text("fade"));
		out.put("period_ticks", new Value.Num(RainbowPulse.LOOP_TICKS));
		out.put("past_darkest", new Value.Text("hold"));
		out.put("smooth", new Value.Num(1));
		out.put("color_fade", new Value.Text("smooth"));
		out.put("stops", new Value.Pairs(stops));
		out.put("curve", new Value.Pairs(curve));
		return out;
	}

	/** {@code effect}'s fields as params (the inverse of {@code StyleSettings.apply}), only those {@code specs} declares. */
	public static Map<String, Value> params(StyleEffect effect, Map<String, StyleParamSpec> specs) {
		Map<String, Value> out = new TreeMap<>();
		switch (effect) {
			case StyleEffect.Pulsing p -> {
				num(out, "period_ticks", p.periodTicks());
				text(out, "past_darkest", p.loop() ? "loop" : "hold");
				num(out, "smooth", p.smooth() ? 1 : 0);
				text(out, "mode", p.fade() ? "fade" : "slide");
				text(out, "color_fade", p.colorFade().getSerializedName());
				out.put("stops", new Value.Pairs(p.stops().stream().map(s -> new Value.Pair(s.u(), s.shade(), s.con(), s.bri())).toList()));
				out.put("curve", new Value.Pairs(p.curve().stream().map(c -> new Value.Pair(c.u(), c.value())).toList()));
			}
			case StyleEffect.Twinkling t -> {
				num(out, "sparkles_per_tick", t.sparklesPerTick());
				num(out, "sparkle_ticks", t.sparkleTicks());
				num(out, "peak", t.peak());
				text(out, "shape", t.shape().getSerializedName());
				text(out, "size", t.size().getSerializedName());
				text(out, "color", t.color().getSerializedName());
				num(out, "color_shade", t.colorShade());
				num(out, "glow", t.glow() ? 1 : 0);
			}
			case StyleEffect.Magmatic m -> {
				text(out, "source", m.source().getSerializedName());
				num(out, "speed", m.speed());
				num(out, "lightest_shade", m.lightestShade());
				num(out, "darkest_shade", m.darkestShade());
			}
			case StyleEffect.AnimatedTexture a -> {
				num(out, "speed", a.speed());
				num(out, "light", a.light());
				num(out, "lightest_shade", a.lightestShade());
				num(out, "darkest_shade", a.darkestShade());
				num(out, "smoothing", a.smoothing() ? 1 : 0);
			}
			case StyleEffect.EndPortal v -> {
				num(out, "brightness", v.brightness());
				num(out, "nearest_shade", v.nearestShade());
				num(out, "farthest_shade", v.farthestShade());
				num(out, "star_speed", v.starSpeed());
				num(out, "star_scale", v.starScale());
				num(out, "layer_min", v.layerMin());
				num(out, "layer_max", v.layerMax());
				text(out, "anchor", v.anchor().getSerializedName());
			}
			case StyleEffect.Echoing e -> {
				num(out, "breathing_speed", e.breathingSpeed());
				num(out, "bloom_speed", e.bloomSpeed());
				num(out, "bloom_life", e.bloomLife());
				boolean palette = e.bloomShade() >= 0;
				text(out, "bloom_color", palette ? "palette" : "lightest");
				num(out, "bloom_shade", Math.max(0, e.bloomShade()));
				num(out, "idle_pulse_ticks", e.idlePulseTicks());
				num(out, "bloom_footsteps", e.triggers(StyleEffect.Echoing.FOOTSTEPS) ? 1 : 0);
				num(out, "bloom_sounds", e.triggers(StyleEffect.Echoing.SOUNDS) ? 1 : 0);
				num(out, "bloom_attacks", e.triggers(StyleEffect.Echoing.ATTACKS) ? 1 : 0);
				num(out, "bloom_hurt", e.triggers(StyleEffect.Echoing.HURT) ? 1 : 0);
			}
			case StyleEffect.Slime s -> {
				num(out, "period_ticks", s.periodTicks());
				num(out, "band_px", s.bandPx());
				num(out, "mix", s.mix());
				text(out, "shape", s.shape().getSerializedName());
				num(out, "trim_brightness", s.trimBrightness());
				text(out, "direction", s.direction().getSerializedName());
			}
		}
		out.keySet().retainAll(specs.keySet());
		return StyleParams.sanitize(java.util.Optional.of(new StyleParams(out)), specs).map(p -> (Map<String, Value>) new TreeMap<>(p.values()))
			.orElseGet(TreeMap::new);
	}

	private static void num(Map<String, Value> out, String name, double v) {
		out.put(name, new Value.Num(v));
	}

	private static void text(Map<String, Value> out, String name, String v) {
		out.put(name, new Value.Text(v));
	}
}
