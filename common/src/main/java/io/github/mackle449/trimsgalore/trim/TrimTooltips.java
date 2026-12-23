package io.github.mackle449.trimsgalore.trim;

import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** Our component tooltip lines, in order. 1.21.1 has no component tooltip list; each loader's tooltip event inserts these. */
public final class TrimTooltips {
	private TrimTooltips() {
	}

	public static void append(ItemStack stack, Item.TooltipContext context, Consumer<Component> consumer, TooltipFlag flag) {
		add(stack.get(TrimsGaloreComponents.DUST.get()), stack, context, consumer, flag);
		add(stack.get(TrimsGaloreComponents.TUNED.get()), stack, context, consumer, flag);
		add(stack.get(TrimsGaloreComponents.STYLE.get()), stack, context, consumer, flag);
		add(stack.get(TrimsGaloreComponents.TRIM.get()), stack, context, consumer, flag);
		// A written template's name is its title, so the design's own lines are hidden there (26.3's TOOLTIP_DISPLAY).
		if (!stack.is(TrimsGaloreItems.WRITTEN_TRIM_TEMPLATE.get())) {
			add(stack.get(TrimsGaloreComponents.DESIGN.get()), stack, context, consumer, flag);
		}
	}

	private static void add(ComponentTooltip component, ItemStack stack, Item.TooltipContext context, Consumer<Component> consumer, TooltipFlag flag) {
		if (component != null) {
			component.addToTooltip(context, consumer, flag, stack);
		}
	}
}
