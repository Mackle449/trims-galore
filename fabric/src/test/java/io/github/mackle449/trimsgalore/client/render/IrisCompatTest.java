package io.github.mackle449.trimsgalore.client.render;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The item-grouping door into Iris's internals, over stand-ins for its {@code Groupable}. */
class IrisCompatTest {
	public static class Fake {
		final List<String> calls = new ArrayList<>();
		boolean grouped;
		boolean broken;

		public void startGroup() {
			calls.add("start");
		}

		public void endGroup() {
			if (broken) {
				throw new IllegalStateException("Iris changed");
			}
			calls.add("end");
		}

		public boolean maybeStartGroup() {
			calls.add("maybe");
			return !grouped;
		}
	}

	public static class NoMethods {
	}

	private static List<String> draw(IrisCompat.Groups groups, Fake buffers) {
		groups.open(buffers, () -> buffers.calls.add("base")).run();
		return buffers.calls;
	}

	@Test
	void givesAnItemItsOwnGroup() {
		IrisCompat.Groups groups = IrisCompat.Groups.find(Fake.class.getName());
		assertEquals(List.of("maybe", "base", "end"), draw(groups, new Fake()));
		Fake grouped = new Fake();
		grouped.grouped = true;
		assertEquals(List.of("maybe", "end", "start", "base", "end", "start"), draw(groups, grouped));
	}

	@Test
	void differentInternalsTurnItOff() {
		assertNull(IrisCompat.Groups.find("no.such.Groupable"));
		assertNull(IrisCompat.Groups.find(NoMethods.class.getName()));
		IrisCompat.Groups groups = IrisCompat.Groups.find(Fake.class.getName());
		Fake broken = new Fake();
		broken.broken = true;
		assertDoesNotThrow(() -> draw(groups, broken));
		assertTrue(groups.off());
		assertEquals(List.of(), draw(groups, new Fake()));
	}
}
