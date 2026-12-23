package io.github.mackle449.trimsgalore.client.tuner;

import io.github.mackle449.trimsgalore.trim.StyleParams.Value;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Settings layouts the Dust Tuner writes for the player (the workbench's). */
public final class TunerPresets {
	private TunerPresets() {
	}

	/**
	 * The timeline switching the palette mode from "slide" to "fade between its colors" lays out (workbench {@code mode}
	 * onchange in {@code tuAdvCtl}): stops [(k+0.5)/8, k, con 0, bri 0], curve points [k/8, -1] and [(k+0.5)/8, 0]
	 * (k = 0..7), color fade smooth, loop 320. Returned as params to merge over the current values.
	 */
	public static Map<String, Value> fadeLayout() {
		Map<String, Value> out = new TreeMap<>();
		List<Value.Pair> stops = new ArrayList<>();
		List<Value.Pair> curve = new ArrayList<>();
		for (int k = 0; k < 8; k++) {
			stops.add(new Value.Pair((k + 0.5) / 8, k, 0, 0));
			curve.add(new Value.Pair(k / 8.0, -1));
			curve.add(new Value.Pair((k + 0.5) / 8, 0));
		}
		out.put("color_fade", new Value.Text("smooth"));
		out.put("period_ticks", new Value.Num(320));
		out.put("stops", new Value.Pairs(stops));
		out.put("curve", new Value.Pairs(curve));
		return out;
	}
}
