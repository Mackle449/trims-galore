package io.github.mackle449.trimsgalore.trim;

import io.github.mackle449.trimsgalore.TrimsGalore;
import net.minecraft.core.HolderLookup;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * Our stack data's tooltip lines, in order; each loader's tooltip event inserts these. Armor's lines go in at vanilla's trim
 * step instead ({@code ItemStackTooltipMixin}).
 */
public final class TrimTooltips {
	private TrimTooltips() {
	}

	/** {@code registries} may be null ({@link ComponentTooltip}). */
	public static void append(ItemStack stack, HolderLookup.Provider registries, Consumer<Component> consumer, TooltipFlag flag) {
		add(TrimsGaloreComponents.DUST.get(stack), stack, registries, consumer, flag);
		add(TrimsGaloreComponents.TUNED.get(stack), stack, registries, consumer, flag);
		add(TrimsGaloreComponents.STYLE.get(stack), stack, registries, consumer, flag);
		// A written template's name is its title, so the design's own lines are hidden there (26.3's TOOLTIP_DISPLAY).
		if (!BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(TrimsGalore.id("written_trim_template"))) { // C1b's item
			add(TrimsGaloreComponents.DESIGN.get(stack), stack, registries, consumer, flag);
		}
	}

	/**
	 * Puts our lines into a finished 1.20.1 tooltip where 26.3 shows them: after vanilla's component lines and the
	 * advanced durability line, before the advanced item id.
	 */
	public static void insert(ItemStack stack, HolderLookup.Provider registries, List<Component> lines, TooltipFlag flag) {
		List<Component> ours = new ArrayList<>();
		append(stack, registries, ours::add, flag);
		int id = flag.isAdvanced() ? lines.lastIndexOf(Component.literal(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString())
			.withStyle(ChatFormatting.DARK_GRAY)) : -1;
		lines.addAll(id < 0 ? lines.size() : id, ours);
	}

	private static void add(ComponentTooltip component, ItemStack stack, HolderLookup.Provider registries, Consumer<Component> consumer,
			TooltipFlag flag) {
		if (component != null) {
			component.addToTooltip(registries, consumer, flag, stack);
		}
	}
}
