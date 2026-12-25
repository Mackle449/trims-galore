package io.github.mackle449.trimsgalore.platform;

import io.github.mackle449.trimsgalore.TrimsGalore;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/**
 * Moves our player attachments between the two loaders' save layouts, so a world keeps each player's journal and
 * knowledge after moving from Fabric to Forge or back. Pure NBT; the player-data mixin calls it before either
 * loader reads the tag. Never throws: a malformed entry is left as it is.
 */
public final class SaveCarryOver {
	/** Where a loader keeps our values in the player tag: the compounds on the way down. Both store the bare value. */
	public record SaveLayout(List<String> path) {
	}

	public static final SaveLayout FABRIC = new SaveLayout(List.of("fabric:attachments"));
	/** {@code getPersistentData()}, in the part Forge copies on death. */
	public static final SaveLayout FORGE = new SaveLayout(List.of("ForgeData", "PlayerPersisted"));

	/** Our two attachment ids (static: the mixin may run before {@code Journal} and {@code Knowledge} load). */
	public static final List<String> IDS = List.of("trimsgalore:journal", "trimsgalore:knowledge");

	private static final AtomicBoolean WARNED = new AtomicBoolean();

	private SaveCarryOver() {
	}

	public static SaveLayout other(SaveLayout own) {
		return own == FABRIC ? FORGE : FABRIC;
	}

	/** Moves our ids from the other loader's compound into {@code own}'s, in place; own's value wins when both exist. */
	public static void migrate(CompoundTag player, SaveLayout own) {
		SaveLayout other = other(own);
		if (malformed(player, other)) {
			warn();
			return;
		}
		List<CompoundTag> from = walk(player, other);
		if (from.size() <= other.path().size()) {
			return; // the other loader never saved here
		}
		if (malformed(player, own)) {
			warn();
			return;
		}
		CompoundTag source = from.get(from.size() - 1);
		for (String id : IDS) {
			Tag value = source.get(id);
			if (value == null) {
				continue;
			}
			CompoundTag target = player;
			for (String key : own.path()) {
				if (!target.contains(key)) {
					target.put(key, new CompoundTag());
				}
				target = target.getCompound(key);
			}
			if (!target.contains(id)) {
				target.put(id, value);
			}
			source.remove(id);
		}
		for (int i = other.path().size(); i > 0 && from.get(i).isEmpty(); i--) {
			from.get(i - 1).remove(other.path().get(i - 1));
		}
	}

	/** The player tag and each compound of the layout that exists under it. */
	private static List<CompoundTag> walk(CompoundTag player, SaveLayout layout) {
		List<CompoundTag> out = new ArrayList<>();
		out.add(player);
		for (String key : layout.path()) {
			if (!(out.get(out.size() - 1).get(key) instanceof CompoundTag next)) {
				break;
			}
			out.add(next);
		}
		return out;
	}

	/** True if something other than a compound sits on the layout's path. */
	private static boolean malformed(CompoundTag player, SaveLayout layout) {
		List<CompoundTag> found = walk(player, layout);
		return found.size() <= layout.path().size() && found.get(found.size() - 1).contains(layout.path().get(found.size() - 1));
	}

	private static void warn() {
		if (WARNED.compareAndSet(false, true)) {
			TrimsGalore.LOGGER.warn("A player save has malformed attachments; left as they are");
		}
	}
}
