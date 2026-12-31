package io.github.mackle449.trimsgalore.client.mixin;

import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Why: {@code getHoveredSlot} is protected, and widening it breaks the recipe book screen's override; Ctrl+C reads it. */
@Mixin(AbstractContainerScreen.class)
public interface HoveredSlotAccessor {
	@Invoker("getHoveredSlot")
	SlotWidget trimsgalore$hoveredSlot();
}
