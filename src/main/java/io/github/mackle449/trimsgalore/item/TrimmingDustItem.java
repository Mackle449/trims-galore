package io.github.mackle449.trimsgalore.item;

import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** Trimming dust. Vanilla only shows a fixed list of component tooltips, so this lists the composition itself. */
public class TrimmingDustItem extends Item {
	public TrimmingDustItem(Properties properties) {
		super(properties);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
		Consumer<Component> consumer, TooltipFlag flag) {
		super.appendHoverText(stack, context, display, consumer, flag);
		DustComposition dust = stack.get(TrimsGaloreComponents.DUST);
		if (dust != null && display.shows(TrimsGaloreComponents.DUST)) {
			dust.addToTooltip(context, consumer, flag, stack.getComponents());
		}
	}
}
