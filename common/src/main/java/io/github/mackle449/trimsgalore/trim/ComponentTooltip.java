package io.github.mackle449.trimsgalore.trim;

import java.util.function.Consumer;
import net.minecraft.core.component.DataComponentHolder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;

/** 26.3's {@code TooltipProvider} shape: 1.21.1's does not pass the stack's other components. */
public interface ComponentTooltip {
	void addToTooltip(Item.TooltipContext context, Consumer<Component> consumer, TooltipFlag flag, DataComponentHolder components);
}
