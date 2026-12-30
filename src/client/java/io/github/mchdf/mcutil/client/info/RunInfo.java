package io.github.mchdf.mcutil.client.info;

import io.github.mchdf.mcutil.client.pixel.Colors;
import io.github.mchdf.mcutil.client.pixel.PixelFont;
import io.github.mchdf.mcutil.client.pixel.Pixels;
import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayList;
import java.util.List;

/**
 * The lines under the map: a small stair with one step for each floor of the run, floor, run and depth, and one more
 * line each for a boon, a curse, discount tokens and being down, only while there is something to say.
 *
 * <p>Its letters are smaller than a GUI pixel allows, so everything here is measured in pixels of the screen.
 */
public final class RunInfo {
	private static final PixelFont FONT = PixelFont.SMALL;
	private static final String BOON = "..X.. .XXX. XXXXX ..X.. ..X..";
	private static final String CURSE = ".XXX. X.X.X XXXXX .XXX. .X.X.";
	private static final String TOKEN = "XXXXX X.X.X XXXXX";
	private static final String DOWN = "X...X .X.X. ..X.. .X.X. X...X";

	private record Line(String icon, String text, int color) {
	}

	private final Wire.Info info;
	/** Screen pixels to a GUI pixel, and to a pixel of the letters. */
	private final int scale;
	private final int letter;
	private final List<Line> lines = new ArrayList<>();
	private final int width;
	private final int column;

	/** {@code scale} is the GUI scale, {@code column} how wide the map above is, in screen pixels. */
	public RunInfo(Wire.Info info, int scale, int column) {
		this.info = info;
		this.scale = scale;
		letter = Fine.letter(scale);
		if (info.down()) {
			lines.add(new Line(DOWN, "쓰러짐 · 관전 중", Colors.RED));
		}
		if (info.boon() != null) {
			lines.add(new Line(BOON, info.boon(), Colors.GREEN));
		}
		if (info.curse() != null) {
			lines.add(new Line(CURSE, info.curse(), Colors.RED));
		}
		if (info.tokens() > 0) {
			lines.add(new Line(TOKEN, "할인 증표 " + info.tokens() + "장", Colors.GOLD));
		}
		this.column = Math.max(column, headWidth(info, scale));
		width = lines.stream().mapToInt(this::width).reduce(this.column, Math::max);
	}

	/** How wide the stair and the two lines beside it are. */
	static int headWidth(Wire.Info info, int scale) {
		return (stairWidth(info) + 4) * scale + Math.max(FONT.width(floor(info) + run(info)), FONT.width(place(info))) * Fine.letter(scale);
	}

	private static int stairWidth(Wire.Info info) {
		return info.floors() * Steps.WIDTH + 2;
	}

	private static int stairHeight(Wire.Info info) {
		return (info.floors() - 1) * Steps.DROP + Steps.BASE + 7;
	}

	private static String floor(Wire.Info info) {
		return info.floor() + "/" + info.floors() + "층";
	}

	private static String run(Wire.Info info) {
		return " · " + info.run() + "회차";
	}

	private static String place(Wire.Info info) {
		return "D" + info.depth() + " " + Colors.zoneName(info.depth());
	}

	private int width(Line line) {
		return (7 + 3 + FONT.width(line.text)) * letter;
	}

	private int lineHeight() {
		return 12 * letter;
	}

	private int headHeight() {
		return Math.max(stairHeight(info) * scale, lineHeight() * 2);
	}

	/** Everything reaches to the right edge; wider lines than the column go out to the left. */
	public int width() {
		return width;
	}

	public int height() {
		return headHeight() + lines.size() * lineHeight();
	}

	/** Where the first step begins, from the top left. */
	int stairX() {
		return width - column + (column - headWidth(info, scale)) / 2 + scale;
	}

	int stairY() {
		return (headHeight() - stairHeight(info) * scale) / 2 + 6 * scale;
	}

	/** Paints it at {@code bright} times its brightness. */
	public void paint(Pixels on, double bright) {
		stair(on, stairX(), stairY());
		int x = stairX() + (stairWidth(info) - 1 + 4) * scale;
		int y = (headHeight() - lineHeight() * 2) / 2;
		int end = Fine.text(on, FONT, floor(info), x, baseline(y), letter, Colors.TEXT);
		Fine.text(on, FONT, run(info), end, baseline(y), letter, Colors.SOFT);
		Fine.text(on, FONT, place(info), x, baseline(y + lineHeight()), letter, Colors.zone(info.depth()));
		y = headHeight();
		for (Line line : lines) {
			x = Math.min(width - width(line), width - column + (column - width(line)) / 2);
			icon(on, line, x + letter, y + (lineHeight() - 7 * letter) / 2 + letter);
			Fine.text(on, FONT, line.text, x + 10 * letter, baseline(y), letter, line.color);
			y += lineHeight();
		}
		if (bright > 1) {
			Fine.brighten(on, bright);
		}
	}

	private int baseline(int top) {
		return top + 21 * letter / 2;
	}

	/** One step for each floor: behind the party in stone, theirs in the colour of the depth with a mark above it. */
	private void stair(Pixels on, int left, int top) {
		int base = (info.floors() - 1) * Steps.DROP + Steps.BASE;
		for (int k = 0; k < info.floors(); k++) {
			fill(on, left, top, k * Steps.WIDTH - 1, k * Steps.DROP - 1, Steps.WIDTH + 2, base - k * Steps.DROP + 2, Colors.INK);
		}
		for (int k = 0; k < info.floors(); k++) {
			boolean here = k == info.floor() - 1;
			boolean done = k < info.floor() - 1;
			int x = k * Steps.WIDTH;
			int y = k * Steps.DROP;
			fill(on, left, top, x, y, Steps.WIDTH - 1, base - y, here ? Colors.zone(info.depth()) : done ? Steps.DONE : Steps.AHEAD);
			fill(on, left, top, x, y, Steps.WIDTH - 1, 1, here ? 0xFFFFFFFF : done ? Steps.DONE_EDGE : Steps.AHEAD_EDGE);
		}
		int x = (info.floor() - 1) * Steps.WIDTH + 1;
		int y = (info.floor() - 1) * Steps.DROP - 5;
		fill(on, left, top, x - 1, y, 5, 3, Colors.INK);
		fill(on, left, top, x, y - 1, 3, 5, Colors.INK);
		fill(on, left, top, x, y, 3, 2, Colors.BONE);
		fill(on, left, top, x + 1, y + 2, 1, 1, Colors.BONE);
	}

	private void fill(Pixels on, int left, int top, int x, int y, int w, int h, int color) {
		on.fill(left + x * scale, top + y * scale, w * scale, h * scale, color);
	}

	private void icon(Pixels on, Line line, int x, int y) {
		String[] rows = line.icon.split(" ");
		for (int grown = 1; grown >= 0; grown--) {
			for (int j = 0; j < rows.length; j++) {
				for (int i = 0; i < rows[j].length(); i++) {
					if (rows[j].charAt(i) == 'X') {
						on.fill(x + (i - grown) * letter, y + (j - grown) * letter, (1 + grown * 2) * letter, (1 + grown * 2) * letter,
								grown == 1 ? Colors.INK : line.color);
					}
				}
			}
		}
	}
}
