package io.github.mackle449.trimsgalore.client.config;

import io.github.mackle449.trimsgalore.config.TrimsGaloreConfig;
import io.github.mackle449.trimsgalore.config.TrimsGaloreConfig.Values;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** The mod list's config screen: the three options as toggles; the two common ones are saved on Done (restart to apply). */
public class ConfigScreen extends Screen {
	private static final int W = 220;
	private final Screen parent;
	private Values values = TrimsGaloreConfig.readFile();

	public ConfigScreen(Screen parent) {
		super(Component.translatable("config.trimsgalore.title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		int x = (width - W) / 2;
		int y = height / 4;
		addRenderableWidget(CycleButton.onOffBuilder(TrimsGaloreClientConfig.reduceEffects())
			.create(x, y, W, 20, Component.translatable("config.trimsgalore.reduce_effects"),
				(b, on) -> TrimsGaloreClientConfig.setAndSave(on)));
		addRenderableWidget(CycleButton.onOffBuilder(values.useObsidian())
			.create(x, y + 28, W, 20, Component.translatable("config.trimsgalore.use_obsidian"),
				(b, on) -> values = new Values(on, values.requireKnowledge())));
		addRenderableWidget(CycleButton.onOffBuilder(values.requireKnowledge())
			.create(x, y + 52, W, 20, Component.translatable("config.trimsgalore.require_knowledge"),
				(b, on) -> values = new Values(values.useObsidian(), on)));
		addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
			.bounds(x, y + 108, W, 20).build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		g.centeredText(font, title, width / 2, height / 4 - 20, 0xFFFFFFFF);
		g.centeredText(font, Component.translatable("config.trimsgalore.restart"), width / 2, height / 4 + 80, 0xFFAAAAAA);
	}

	@Override
	public void onClose() {
		TrimsGaloreConfig.save(values);
		Minecraft.getInstance().gui.setScreen(parent);
	}
}
