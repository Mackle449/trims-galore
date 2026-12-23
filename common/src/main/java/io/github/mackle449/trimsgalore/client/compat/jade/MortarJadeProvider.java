package io.github.mackle449.trimsgalore.client.compat.jade;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.mortar.MortarBlockEntity;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.ui.JadeUI;

/** The mortar's contents as an item row, then how far the grind is. Nothing when the bowl is empty. */
final class MortarJadeProvider implements IBlockComponentProvider {
	@Override
	public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
		if (!(accessor.getBlockEntity() instanceof MortarBlockEntity mortar) || mortar.count() == 0) {
			return;
		}
		List<ItemStack> items = mortar.contents();
		tooltip.add(JadeUI.item(items.get(0)));
		for (ItemStack stack : items.subList(1, items.size())) {
			tooltip.append(JadeUI.item(stack));
		}
		tooltip.add(Component.translatable("jade.trimsgalore.mortar.grinding", mortar.progress(), mortar.steps()));
	}

	@Override
	public Identifier getUid() {
		return TrimsGalore.id("mortar");
	}
}
