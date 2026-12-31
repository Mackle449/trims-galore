package io.github.mackle449.trimsgalore.trim;

import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.armortrim.ArmorTrim;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * Our component tooltip lines, in order. 1.21.1 has no component tooltip list: each loader's tooltip event inserts these, and
 * armor's lines go in at vanilla's trim step ({@code ItemStackTooltipMixin}).
 */
public final class TrimTooltips {
	private TrimTooltips() {
	}

	public static void append(ItemStack stack, Item.TooltipContext context, Consumer<Component> consumer, TooltipFlag flag) {
		add(stack.get(TrimsGaloreComponents.DUST.get()), stack, context, consumer, flag);
		add(stack.get(TrimsGaloreComponents.TUNED.get()), stack, context, consumer, flag);
		add(stack.get(TrimsGaloreComponents.STYLE.get()), stack, context, consumer, flag);
		// A written template's name is its title, so the design's own lines are hidden there (26.3's TOOLTIP_DISPLAY).
		if (!stack.is(TrimsGaloreItems.WRITTEN_TRIM_TEMPLATE.get())) {
			add(stack.get(TrimsGaloreComponents.DESIGN.get()), stack, context, consumer, flag);
		}
	}

	/** The consumer the stand-in's vanilla lines go to, so {@code ArmorTrimTooltipMixin} can skip vanilla's own. */
	public record VanillaHidden(Consumer<Component> out) implements Consumer<Component> {
		@Override
		public void accept(Component line) {
			out.accept(line);
		}
	}

	/**
	 * Vanilla's {@code minecraft:trim} step for armor with our trim; false leaves vanilla's call alone. The stand-in's own
	 * lines still run, on a copy that shows them (the stored one does not), for what other mods hang on them.
	 */
	public static boolean trim(ItemStack stack, DataComponentType<?> type, Item.TooltipContext context, Consumer<Component> consumer,
			TooltipFlag flag) {
		TrimsGaloreTrim ours = type == DataComponents.TRIM ? stack.get(TrimsGaloreComponents.TRIM.get()) : null;
		if (ours == null) {
			return false;
		}
		ours.addToTooltip(context, consumer, flag, stack);
		ArmorTrim standIn = stack.get(DataComponents.TRIM);
		if (standIn != null) {
			standIn.withTooltip(true).addToTooltip(context, new VanillaHidden(consumer), flag);
		}
		return true;
	}

	/**
	 * Puts our lines into a finished 1.21.1 tooltip where 26.3 shows them: after vanilla's component lines and the
	 * advanced durability line, before the advanced item id.
	 */
	public static void insert(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
		List<Component> ours = new ArrayList<>();
		append(stack, context, ours::add, flag);
		int id = flag.isAdvanced() ? lines.lastIndexOf(Component.literal(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString())
			.withStyle(ChatFormatting.DARK_GRAY)) : -1;
		lines.addAll(id < 0 ? lines.size() : id, ours);
	}

	private static void add(ComponentTooltip component, ItemStack stack, Item.TooltipContext context, Consumer<Component> consumer, TooltipFlag flag) {
		if (component != null) {
			component.addToTooltip(context, consumer, flag, stack);
		}
	}
}
