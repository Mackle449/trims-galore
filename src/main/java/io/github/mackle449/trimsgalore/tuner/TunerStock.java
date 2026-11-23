package io.github.mackle449.trimsgalore.tuner;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.entity.player.Player;
import net.minecraft.tags.TagKey;
import io.github.mackle449.trimsgalore.TrimsGalore;

/**
 * What the containers next to a Dust Tuner hold, all 6 sides combined: item counts (components ignored for the
 * screen's preview; the server consumes real stacks) and whether any container is there at all ("No chest nearby").
 */
public record TunerStock(boolean anyContainer, Map<Item, Integer> counts) {
	public static final TunerStock NONE = new TunerStock(false, Map.of());

	public static final StreamCodec<RegistryFriendlyByteBuf, TunerStock> STREAM_CODEC = StreamCodec.composite(
		ByteBufCodecs.BOOL, TunerStock::anyContainer,
		ByteBufCodecs.map(LinkedHashMap::new, ByteBufCodecs.registry(Registries.ITEM), ByteBufCodecs.VAR_INT, 4096), TunerStock::counts,
		TunerStock::new);

	public TunerStock {
		counts = Collections.unmodifiableMap(new LinkedHashMap<>(counts));
	}

	/** How many items of {@code row} the stock holds. */
	public int have(TunerBill.Row row) {
		int n = 0;
		for (Map.Entry<Item, Integer> e : counts.entrySet()) {
			if (row.matches().test(new ItemStack(e.getKey()))) {
				n += e.getValue();
			}
		}
		return n;
	}

	/**
	 * Plain storage the tuner may take from (data: {@code #trimsgalore:tuner_storage}: chests, barrels, shulker boxes,
	 * hoppers, droppers, dispensers); never furnaces, brewing stands, crafters, lecterns or jukeboxes.
	 */
	public static final TagKey<Block> STORAGE = TagKey.create(Registries.BLOCK, TrimsGalore.id("tuner_storage"));

	/**
	 * The distinct storage containers on the 6 sides of {@code pos} that {@code player} could open (a locked container
	 * stays closed to the tuner too), each counted once. The screen's ready / missing comes from this same list.
	 */
	public static List<Container> adjacent(Level level, BlockPos pos, Player player) {
		Set<BlockEntity> seen = Collections.newSetFromMap(new IdentityHashMap<>());
		List<Container> out = new ArrayList<>();
		for (Direction d : Direction.values()) {
			BlockPos at = pos.relative(d);
			if (!level.getBlockState(at).is(STORAGE)) {
				continue;
			}
			BlockEntity be = level.getBlockEntity(at);
			if (be instanceof BaseContainerBlockEntity container && container.canOpen(player) && seen.add(be)) {
				out.add(container);
			}
		}
		return out;
	}

	/** The stock of {@code containers}. */
	public static TunerStock of(List<Container> containers) {
		Map<Item, Integer> counts = new LinkedHashMap<>();
		for (Container c : containers) {
			for (int i = 0; i < c.getContainerSize(); i++) {
				ItemStack s = c.getItem(i);
				if (!s.isEmpty()) {
					counts.merge(s.getItem(), s.getCount(), Integer::sum);
				}
			}
		}
		return new TunerStock(!containers.isEmpty(), counts);
	}

	/**
	 * Server: takes exactly {@code rows} from {@code containers} (in container then slot order) if every row is there;
	 * false and nothing taken otherwise. Rows never share items (an additive is never a trim material).
	 */
	public static boolean consume(List<Container> containers, List<TunerBill.Row> rows) {
		for (TunerBill.Row row : rows) {
			int have = 0;
			for (Container c : containers) {
				for (int i = 0; i < c.getContainerSize(); i++) {
					ItemStack s = c.getItem(i);
					if (!s.isEmpty() && row.matches().test(s)) {
						have += s.getCount();
					}
				}
			}
			if (have < row.count()) {
				return false;
			}
		}
		for (TunerBill.Row row : rows) {
			int left = row.count();
			for (Container c : containers) {
				for (int i = 0; i < c.getContainerSize() && left > 0; i++) {
					ItemStack s = c.getItem(i);
					if (!s.isEmpty() && row.matches().test(s)) {
						int take = Math.min(left, s.getCount());
						c.removeItem(i, take);
						left -= take;
					}
				}
				c.setChanged();
			}
		}
		return true;
	}
}
