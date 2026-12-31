package io.github.mackle449.trimsgalore.item;

import io.github.mackle449.trimsgalore.trim.TrimDesign;
import io.github.mackle449.trimsgalore.trim.TrimTooltip;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * The written template. A named design is its item name, like a written book's title, read from the design itself so
 * it holds for every route that makes one (station, copy, command, creative) with no component to keep in sync. It is
 * not {@code CUSTOM_NAME}: an anvil rename still wins on top, and the title is not italic.
 */
public class WrittenTrimTemplateItem extends Item {
	public WrittenTrimTemplateItem(Properties properties) {
		super(properties);
	}

	@Override
	public Component getName(ItemStack stack) {
		TrimDesign design = stack.get(TrimsGaloreComponents.DESIGN.get());
		if (design != null && design.name().isPresent()) {
			return Component.literal(design.name().get());
		}
		return super.getName(stack);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		TrimDesign design = stack.get(TrimsGaloreComponents.DESIGN.get());
		if (design != null && design.name().isPresent()) {
			lines.add(Component.translatable(getDescriptionId()).withStyle(ChatFormatting.GRAY));
		}
		if (design != null) {
			if (TrimTooltip.view.shiftDown()) {
				design.addDetails(lines::add, stack);
			} else {
				lines.add(Component.translatable(TrimTooltip.HOLD_SHIFT_KEY).withStyle(ChatFormatting.DARK_GRAY));
			}
		}
		super.appendHoverText(stack, context, lines, flag);
	}
}
