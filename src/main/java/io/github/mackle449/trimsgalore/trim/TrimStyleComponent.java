package io.github.mackle449.trimsgalore.trim;

import com.mojang.serialization.Codec;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipProvider;

/** Value of {@code trimsgalore:style} on dust: its one style. Serialized as the style's plain id. */
public record TrimStyleComponent(Holder<TrimStyle> style) implements TooltipProvider {
	public static final Codec<TrimStyleComponent> CODEC = TrimStyle.CODEC.xmap(TrimStyleComponent::new, TrimStyleComponent::style);
	public static final StreamCodec<RegistryFriendlyByteBuf, TrimStyleComponent> STREAM_CODEC =
		TrimStyle.STREAM_CODEC.map(TrimStyleComponent::new, TrimStyleComponent::style);

	@Override
	public void addToTooltip(Item.TooltipContext context, Consumer<Component> consumer, TooltipFlag flag, DataComponentGetter components) {
		consumer.accept(style.value().tooltipLine());
	}
}
