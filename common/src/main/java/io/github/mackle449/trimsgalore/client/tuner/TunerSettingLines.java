package io.github.mackle449.trimsgalore.client.tuner;

import io.github.mackle449.trimsgalore.trim.StyleEffect;
import io.github.mackle449.trimsgalore.trim.StyleParamSpec;
import io.github.mackle449.trimsgalore.trim.StyleParams;
import io.github.mackle449.trimsgalore.trim.StyleParams.Value;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;

/** A tooltip's "label: value" lines for the settings that differ from the style's defaults, worded as the tuner's rows. */
public final class TunerSettingLines {
	private TunerSettingLines() {
	}

	public static List<Component> of(StyleEffect effect, Map<String, StyleParamSpec> specs, Optional<StyleParams> params) {
		Map<String, Value> stored = params.map(StyleParams::values).orElse(Map.of());
		List<Component> lines = new ArrayList<>();
		if (stored.isEmpty()) {
			return lines;
		}
		// Stops and curve have no control, so they are never listed.
		for (TunerControls.Ctl ctl : TunerControls.of(effect, specs)) {
			if (ctl.params().stream().noneMatch(p -> stored.containsKey(p)
					&& !stored.get(p).equals(TunerControls.defaultValue(specs.get(p))))) {
				continue;
			}
			if (ctl instanceof TunerControls.Slider s) {
				lines.add(line(s.label(),
					Component.literal(TunerControls.format(number(s.param(), stored, specs) / s.scale()))));
			} else if (ctl instanceof TunerControls.Cycle c) {
				Value v = value(c.param(), stored, specs);
				String word = c.choices().stream().filter(ch -> ch.value().equals(v)).map(TunerControls.Choice::word)
					.findFirst().orElse(c.choices().get(0).word());
				lines.add(line(c.label(), TunerControls.label(c.label() + "." + word)));
			} else if (ctl instanceof TunerControls.ShadeRow r) {
				if (value(r.whenParam(), stored, specs).equals(new Value.Text(r.whenWord()))) {
					lines.add(line(r.label(), TunerControls.label("background.shade_" + (int) number(r.param(), stored, specs))));
				}
			} else if (ctl instanceof TunerControls.ShadePair p) {
				lines.add(line(p.label(),
					Component.literal((int) number(p.a(), stored, specs) + "-" + (int) number(p.b(), stored, specs))));
			} else if (ctl instanceof TunerControls.Swatches s) {
				if (value(s.param(), stored, specs) instanceof Value.Text t) {
					lines.add(line(s.label(), TunerControls.label(s.label() + "." + t.value())));
				}
			} else if (ctl instanceof TunerControls.Toggles t) {
				List<Component> on = t.switches().stream().filter(p -> number(p, stored, specs) != 0)
					.map(TunerControls::label).toList();
				lines.add(line(t.label(), on.isEmpty() ? Component.translatable("item.trimsgalore.tooltip.none")
					: ComponentUtils.formatList(on, Component.literal(", "))));
			}
		}
		return lines;
	}

	private static Value value(String param, Map<String, Value> stored, Map<String, StyleParamSpec> specs) {
		Value v = stored.get(param);
		return v != null ? v : TunerControls.defaultValue(specs.get(param));
	}

	private static double number(String param, Map<String, Value> stored, Map<String, StyleParamSpec> specs) {
		return value(param, stored, specs) instanceof Value.Num n ? n.value() : 0;
	}

	private static Component line(String label, Component value) {
		return Component.translatable("screen.trimsgalore.tuner.value", TunerControls.label(label), value);
	}
}
