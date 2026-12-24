package io.github.mackle449.trimsgalore.client.compat.wthit;

import io.github.mackle449.trimsgalore.mortar.MortarBlockEntity;
import mcp.mobius.waila.api.IBlockAccessor;
import mcp.mobius.waila.api.IBlockComponentProvider;
import mcp.mobius.waila.api.IClientRegistrar;
import mcp.mobius.waila.api.IPluginConfig;
import mcp.mobius.waila.api.ITooltip;
import mcp.mobius.waila.api.IWailaClientPlugin;
import mcp.mobius.waila.api.component.ItemListComponent;
import net.minecraft.network.chat.Component;

/** WTHIT's entry ({@code waila_plugins.json}), both loaders; the same lines as the Jade tooltip. */
public final class MortarWthitPlugin implements IWailaClientPlugin, IBlockComponentProvider {
	@Override
	public void register(IClientRegistrar registrar) {
		registrar.body(this, MortarBlockEntity.class);
	}

	@Override
	public void appendBody(ITooltip tooltip, IBlockAccessor accessor, IPluginConfig config) {
		if (!(accessor.getBlockEntity() instanceof MortarBlockEntity mortar) || mortar.count() == 0) {
			return;
		}
		tooltip.addLine(new ItemListComponent(mortar.contents()));
		tooltip.addLine(Component.translatable("jade.trimsgalore.mortar.grinding", mortar.progress(), mortar.steps()));
	}
}
