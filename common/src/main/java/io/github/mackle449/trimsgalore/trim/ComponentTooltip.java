package io.github.mackle449.trimsgalore.trim;

import java.util.function.Consumer;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * 26.3's {@code TooltipProvider} shape for a value in a stack's data. {@code registries} may be null (a recipe viewer
 * building tooltips off the main thread); {@code components} is the stack, for the other values on it.
 */
public interface ComponentTooltip {
	void addToTooltip(HolderLookup.Provider registries, Consumer<Component> consumer, TooltipFlag flag, ItemStack components);
}
