package io.github.mackle449.trimsgalore.knowledge;

import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/** The trim patterns a player has recorded (their ids); the size is their knowledge level. Immutable. */
public record KnowledgeData(Set<ResourceLocation> patterns) {
	public KnowledgeData {
		patterns = Collections.unmodifiableSet(new LinkedHashSet<>(patterns));
	}

	public static final KnowledgeData EMPTY = new KnowledgeData(Set.of());

	public static final Codec<KnowledgeData> CODEC = ResourceLocation.CODEC.listOf().xmap(KnowledgeData::of, data -> new ArrayList<>(data.patterns()));

	private static KnowledgeData of(java.util.Collection<ResourceLocation> ids) {
		return new KnowledgeData(Collections.unmodifiableSet(new LinkedHashSet<>(ids)));
	}

	public int level() {
		return patterns.size();
	}

	public boolean has(ResourceLocation pattern) {
		return patterns.contains(pattern);
	}

	/** This plus {@code pattern}. */
	public KnowledgeData with(ResourceLocation pattern) {
		Set<ResourceLocation> next = new LinkedHashSet<>(patterns);
		next.add(pattern);
		return of(next);
	}
}
