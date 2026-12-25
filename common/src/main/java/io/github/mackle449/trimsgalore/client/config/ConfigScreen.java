package io.github.mackle449.trimsgalore.client.config;

import io.github.mackle449.trimsgalore.client.config.TrimsGaloreClientConfig.Options;
import io.github.mackle449.trimsgalore.config.TrimsGaloreConfig;
import io.github.mackle449.trimsgalore.config.TrimsGaloreConfig.Values;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;

/**
 * The mod list's config screen: server options (left; saved on Done, apply after a restart) and client options (right;
 * apply at once, saved on Done).
 */
public class ConfigScreen extends Screen {
	private static final int ROW = 22;
	private static final int TOP = 40;
	private static final int GAP = 6;
	private final Screen parent;
	private Values values = TrimsGaloreConfig.readFile();
	private int columnWidth;
	private int left;
	private int right;

	public ConfigScreen(Screen parent) {
		super(Component.translatable("config.trimsgalore.title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		columnWidth = Math.min(200, (width - 3 * GAP) / 2);
		left = width / 2 - GAP / 2 - columnWidth;
		right = width / 2 + GAP / 2;
		toggle(left, 0, "use_obsidian", values.useObsidian(), on -> values = new Values(on, values.requireKnowledge(),
			values.allowGlow(), values.grindstoneStripsTrims(), values.moddedPatternsTakeDust(), values.moddedMaterialsInDust(), values.allowDrawnTrims()));
		toggle(left, 1, "require_knowledge", values.requireKnowledge(), on -> values = new Values(values.useObsidian(), on,
			values.allowGlow(), values.grindstoneStripsTrims(), values.moddedPatternsTakeDust(), values.moddedMaterialsInDust(), values.allowDrawnTrims()));
		toggle(left, 2, "allow_glow", values.allowGlow(), on -> values = new Values(values.useObsidian(), values.requireKnowledge(),
			on, values.grindstoneStripsTrims(), values.moddedPatternsTakeDust(), values.moddedMaterialsInDust(), values.allowDrawnTrims()));
		toggle(left, 3, "grindstone_strips_trims", values.grindstoneStripsTrims(), on -> values = new Values(values.useObsidian(),
			values.requireKnowledge(), values.allowGlow(), on, values.moddedPatternsTakeDust(), values.moddedMaterialsInDust(), values.allowDrawnTrims()));
		toggle(left, 4, "modded_patterns_take_dust", values.moddedPatternsTakeDust(), on -> values = new Values(values.useObsidian(),
			values.requireKnowledge(), values.allowGlow(), values.grindstoneStripsTrims(), on, values.moddedMaterialsInDust(), values.allowDrawnTrims()));
		toggle(left, 5, "modded_materials_in_dust", values.moddedMaterialsInDust(), on -> values = new Values(values.useObsidian(),
			values.requireKnowledge(), values.allowGlow(), values.grindstoneStripsTrims(), values.moddedPatternsTakeDust(), on, values.allowDrawnTrims()));

		Options now = TrimsGaloreClientConfig.options();
		client(0, "animate_styles", now.animateStyles(), (o, on) -> new Options(on, o.twinklingSparkles(), o.echoingBlooms(),
			o.voidedEffect(), o.shaderGlowStrength(), o.trimItemIcons(), o.showDrawnTrims()));
		client(1, "twinkling_sparkles", now.twinklingSparkles(), (o, on) -> new Options(o.animateStyles(), on, o.echoingBlooms(),
			o.voidedEffect(), o.shaderGlowStrength(), o.trimItemIcons(), o.showDrawnTrims()));
		client(2, "echoing_blooms", now.echoingBlooms(), (o, on) -> new Options(o.animateStyles(), o.twinklingSparkles(), on,
			o.voidedEffect(), o.shaderGlowStrength(), o.trimItemIcons(), o.showDrawnTrims()));
		client(3, "voided_effect", now.voidedEffect(), (o, on) -> new Options(o.animateStyles(), o.twinklingSparkles(),
			o.echoingBlooms(), on, o.shaderGlowStrength(), o.trimItemIcons(), o.showDrawnTrims()));
		addRenderableWidget(new StrengthSlider(right, TOP + 4 * ROW, columnWidth, now.shaderGlowStrength()));
		client(5, "trim_item_icons", now.trimItemIcons(), (o, on) -> new Options(o.animateStyles(), o.twinklingSparkles(),
			o.echoingBlooms(), o.voidedEffect(), o.shaderGlowStrength(), on, o.showDrawnTrims()));
		toggle(left, 6, "allow_drawn_trims", values.allowDrawnTrims(), on -> values = new Values(values.useObsidian(),
			values.requireKnowledge(), values.allowGlow(), values.grindstoneStripsTrims(), values.moddedPatternsTakeDust(),
			values.moddedMaterialsInDust(), on));
		client(6, "show_drawn_trims", now.showDrawnTrims(), (o, on) -> new Options(o.animateStyles(), o.twinklingSparkles(),
			o.echoingBlooms(), o.voidedEffect(), o.shaderGlowStrength(), o.trimItemIcons(), on));

		addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
			.bounds(width / 2 - 100, TOP + 7 * ROW + 20, 200, 20).build());
	}

	private void toggle(int x, int row, String key, boolean value, Consumer<Boolean> changed) {
		String name = "config.trimsgalore." + key;
		CycleButton.Builder<Boolean> builder = CycleButton.onOffBuilder(value);
		if (Language.getInstance().has(name + ".tooltip")) {
			builder.withTooltip(on -> Tooltip.create(Component.translatable(name + ".tooltip")));
		}
		addRenderableWidget(builder.create(x, TOP + row * ROW, columnWidth, 20, Component.translatable(name), (b, on) -> changed.accept(on)));
	}

	private void client(int row, String key, boolean value, BiFunction<Options, Boolean, Options> with) {
		toggle(right, row, key, value, on -> TrimsGaloreClientConfig.set(with.apply(TrimsGaloreClientConfig.options(), on)));
	}

	/** Shader glow strength, 0-100% in steps of 5. */
	private static final class StrengthSlider extends AbstractSliderButton {
		private StrengthSlider(int x, int y, int width, float strength) {
			super(x, y, width, 20, Component.empty(), strength);
			updateMessage();
		}

		private int percent() {
			return (int) Math.round(value * 20) * 5;
		}

		@Override
		protected void updateMessage() {
			setMessage(Component.translatable("config.trimsgalore.shader_glow_strength", percent()));
		}

		@Override
		protected void applyValue() {
			Options o = TrimsGaloreClientConfig.options();
			TrimsGaloreClientConfig.set(new Options(o.animateStyles(), o.twinklingSparkles(), o.echoingBlooms(), o.voidedEffect(),
				percent() / 100f, o.trimItemIcons(), o.showDrawnTrims()));
		}
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		renderBackground(g);
		super.render(g, mouseX, mouseY, partialTick);
		g.drawCenteredString(font, title, width / 2, 10, 0xFFFFFFFF);
		g.drawCenteredString(font, Component.translatable("config.trimsgalore.server"), left + columnWidth / 2, TOP - 12, 0xFFFFFFFF);
		g.drawCenteredString(font, Component.translatable("config.trimsgalore.client"), right + columnWidth / 2, TOP - 12, 0xFFFFFFFF);
		g.drawCenteredString(font, Component.translatable("config.trimsgalore.restart"), width / 2, TOP + 7 * ROW + 6, 0xFFAAAAAA);
	}

	@Override
	public void onClose() {
		TrimsGaloreConfig.save(values);
		TrimsGaloreClientConfig.save();
		Minecraft.getInstance().setScreen(parent);
	}
}
