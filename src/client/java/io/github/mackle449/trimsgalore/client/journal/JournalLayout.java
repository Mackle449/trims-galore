package io.github.mackle449.trimsgalore.client.journal;

import io.github.mackle449.trimsgalore.client.journal.JournalBook.Page;
import io.github.mackle449.trimsgalore.client.journal.JournalBook.Pic;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/**
 * Pure pagination of an entry (the mock's {@code jnPagesOf}): text wraps at {@link #TEXT_WIDTH}, flows onto new pages
 * ({@link #TITLED_LINES} lines on the page that carries the entry title, {@link #PLAIN_LINES} otherwise), and a picture
 * folds under the last text chunk when {@link #FOLD_MIN} px remain, else becomes its own spot page.
 */
public final class JournalLayout {
	public static final int TEXT_WIDTH = 118;
	public static final int LINE = 11;
	public static final int TITLED_LINES = 13;
	public static final int PLAIN_LINES = 15;
	/** Text top on the titled page (below the title and rule) and on the other pages. */
	public static final int TITLED_TOP = 36;
	public static final int PLAIN_TOP = 20;
	/** The bottom of the text area. */
	public static final int BOTTOM = 182;
	public static final int FOLD_MIN = 36;

	private JournalLayout() {
	}

	/** One text line; {@code text} is empty for a blank line. */
	public record Line(String text, boolean flavor) {
	}

	public sealed interface Laid {
		/** A text page; {@code pic} is a picture folded under it. */
		record Lines(List<Line> lines, int top, Optional<Pic> pic) implements Laid {
			public int used() {
				return top + lines.size() * LINE;
			}
		}

		record Spot(Pic pic, Optional<String> caption) implements Laid {
		}

		record Recipe(String recipe) implements Laid {
		}
	}

	/** Size (px) of a picture folded in the space left under {@code used}. */
	public static int foldSize(int used) {
		return BOTTOM - used >= 58 ? 48 : 32;
	}

	/** Top of a folded picture of size {@code size}, centered in the space under {@code used}. */
	public static int foldTop(int used, int size) {
		return Math.round(used + (BOTTOM - used - size) / 2f);
	}

	/**
	 * Lays {@code pages} out. {@code text} resolves a lang key to its string; {@code wrap} splits a string into lines
	 * no wider than {@link #TEXT_WIDTH}.
	 */
	public static List<Laid> layout(List<Page> pages, Function<String, String> text, Function<String, List<String>> wrap) {
		List<Laid> out = new ArrayList<>();
		for (Page page : pages) {
			switch (page) {
				case Page.Recipe r -> out.add(new Laid.Recipe(r.recipe()));
				case Page.Spot s -> out.add(new Laid.Spot(s.pic(), s.caption()));
				case Page.Text t -> {
					List<Line> lines = new ArrayList<>();
					t.flavor().ifPresent(f -> {
						wrap.apply(text.apply(f)).forEach(l -> lines.add(new Line(l, true)));
						lines.add(new Line("", false));
					});
					for (String paragraph : text.apply(t.key()).split("\n", -1)) {
						if (paragraph.isEmpty()) {
							lines.add(new Line("", false));
						} else {
							wrap.apply(paragraph).forEach(l -> lines.add(new Line(l, false)));
						}
					}
					int start = out.size();
					int at = 0;
					while (at < lines.size()) {
						int cap = out.isEmpty() ? TITLED_LINES : PLAIN_LINES;
						List<Line> chunk = new ArrayList<>(lines.subList(at, Math.min(lines.size(), at + cap)));
						at += chunk.size();
						while (!chunk.isEmpty() && chunk.get(0).text().isEmpty()) {
							chunk.remove(0);
						}
						if (!chunk.isEmpty()) {
							out.add(new Laid.Lines(chunk, out.isEmpty() ? TITLED_TOP : PLAIN_TOP, Optional.empty()));
						}
					}
					if (out.size() == start) {
						out.add(new Laid.Lines(List.of(), out.isEmpty() ? TITLED_TOP : PLAIN_TOP, Optional.empty()));
					}
					if (t.pic().isPresent()) {
						Laid.Lines last = (Laid.Lines) out.get(out.size() - 1);
						if (BOTTOM - last.used() >= FOLD_MIN) {
							out.set(out.size() - 1, new Laid.Lines(last.lines(), last.top(), t.pic()));
						} else {
							out.add(new Laid.Spot(t.pic().get(), Optional.empty()));
						}
					}
				}
			}
		}
		return out;
	}
}
