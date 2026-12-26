package io.github.mackle449.trimsgalore.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** 1.21.1 layers the GUI by depth (items sit at z 150 and up), not by draw order as 26.3 does. */
public final class GuiLayers {
	private GuiLayers() {
	}

	/** Everything drawn after this call covers everything drawn before it (inside the scissor box, if one is on). */
	public static void above(GuiGraphics g) {
		g.flush();
		RenderSystem.clear(256 /* GL_DEPTH_BUFFER_BIT */, Minecraft.ON_OSX);
	}
}
