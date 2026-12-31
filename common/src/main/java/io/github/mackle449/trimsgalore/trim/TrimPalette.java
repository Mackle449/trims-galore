package io.github.mackle449.trimsgalore.trim;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Exactly {@link #SIZE} ARGB colors (the 8x1 palette layout vanilla trims use). Alpha is honored: vanilla's
 * {@code PaletteMapping} multiplies it into the mapped pixels, so a raw int without alpha ({@code 0x00RRGGBB})
 * renders invisible. Hex {@code #RRGGBB} strings are decoded as opaque; use {@code 0xFFRRGGBB} for raw ints.
 */
public record TrimPalette(List<Integer> colors) {
	public static final int SIZE = 8;
	private static final Pattern HEX = Pattern.compile("#(?:[0-9a-fA-F]{6}|[0-9a-fA-F]{8})");

	/** Each color is an int (ARGB) or a {@code "#AARRGGBB"} / {@code "#RRGGBB"} string; always encoded as ints. */
	private static final Codec<Integer> COLOR_CODEC =
		Codec.withAlternative(Codec.INT, Codec.STRING.comapFlatMap(TrimPalette::parseHex, c -> String.format("#%08X", c)));

	public static final Codec<TrimPalette> CODEC = COLOR_CODEC.listOf().comapFlatMap(TrimPalette::create, TrimPalette::colors);

	public static final StreamCodec<ByteBuf, TrimPalette> STREAM_CODEC =
		ByteBufCodecs.INT.apply(ByteBufCodecs.list(SIZE)).map(
			list -> create(list).getOrThrow(DecoderException::new), TrimPalette::colors);

	public TrimPalette {
		if (colors.size() != SIZE) {
			throw new IllegalArgumentException("A trim palette needs exactly " + SIZE + " colors, got " + colors.size());
		}
		colors = List.copyOf(colors);
	}

	public static TrimPalette of(int... argb) {
		return new TrimPalette(Arrays.stream(argb).boxed().toList());
	}

	public static DataResult<TrimPalette> create(List<Integer> colors) {
		if (colors.size() != SIZE) {
			return DataResult.error(() -> "A trim palette needs exactly " + SIZE + " colors, got " + colors.size());
		}
		return DataResult.success(new TrimPalette(colors));
	}

	public int color(int index) {
		return colors.get(index);
	}

	/** One tooltip line of {@link #SIZE} swatches ("■", each colored with its shade, in order), indented like the lines above it. */
	public Component swatchLine() {
		net.minecraft.network.chat.MutableComponent line = Component.literal(" ");
		for (int color : colors) {
			line.append(Component.literal("■").withStyle(Style.EMPTY.withColor(TextColor.fromRgb(color & 0xFFFFFF))));
		}
		return line;
	}

	/** The shades from {@code from} on as {@code #RRGGBB}, at most three (26.4 wraps lines over 170 pixels), space separated (advanced tooltips). */
	public Component hexLine(int from) {
		StringBuilder hex = new StringBuilder(" ");
		for (int i = from; i < Math.min(from + 3, SIZE); i++) {
			hex.append(i == from ? "" : " ").append(String.format("#%06X", colors.get(i) & 0xFFFFFF));
		}
		return Component.literal(hex.toString()).withStyle(net.minecraft.ChatFormatting.DARK_GRAY);
	}

	/** Swatches, plus the hex codes, 3 per line, with advanced tooltips (F3+H). */
	public void addToTooltip(java.util.function.Consumer<Component> consumer, net.minecraft.world.item.TooltipFlag flag) {
		consumer.accept(swatchLine());
		if (flag.isAdvanced()) {
			for (int from = 0; from < SIZE; from += 3) {
				consumer.accept(hexLine(from));
			}
		}
	}

	private static DataResult<Integer> parseHex(String s) {
		if (!HEX.matcher(s).matches()) {
			return DataResult.error(() -> "Expected #RRGGBB or #AARRGGBB, got '" + s + "'");
		}
		try {
			long v = Long.parseLong(s.substring(1), 16);
			return DataResult.success((int) (s.length() == 7 ? v | 0xFF000000L : v));
		} catch (NumberFormatException e) {
			return DataResult.error(() -> "Invalid hex color '" + s + "'");
		}
	}
}
