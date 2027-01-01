package io.github.mchdf.mcutil.client.boss;

import static io.github.mchdf.mcutil.client.boss.Noise.floor;
import static io.github.mchdf.mcutil.client.boss.Noise.round;
import static io.github.mchdf.mcutil.client.boss.Noise.soft;
import static io.github.mchdf.mcutil.client.boss.Sheet.BOTTOM;
import static io.github.mchdf.mcutil.client.boss.Sheet.HEIGHT;
import static io.github.mchdf.mcutil.client.boss.Sheet.LEFT;
import static io.github.mchdf.mcutil.client.boss.Sheet.MARGIN;
import static io.github.mchdf.mcutil.client.boss.Sheet.MIDDLE;
import static io.github.mchdf.mcutil.client.boss.Sheet.REACH;
import static io.github.mchdf.mcutil.client.boss.Sheet.RIGHT;
import static io.github.mchdf.mcutil.client.boss.Sheet.SPAN;
import static io.github.mchdf.mcutil.client.boss.Sheet.TOP;
import static io.github.mchdf.mcutil.client.boss.Sheet.WIDTH;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * What the bar of the Queen of the Void has in common before and after her awakening: it is the edge of a giant engraved
 * cube with twelve hours along it, her head is the black sun, and one of her hands floats at the far end.
 *
 * <p>Colours are numbers from 0, the dark, to 9, the hottest light. {@link Eclipse} says which colours those are; after the
 * awakening the same numbers run from white to ink.
 */
abstract class QueenBar {
	static final double TAU = Math.PI * 2;

	/** The middle of her head and the radius of the ring around it. */
	static final int HEAD_X = 20;
	static final int HEAD_Y = MIDDLE;
	static final int RING = 13;
	/** How steeply the line of light falls that lies across the black sun: it is her closed eye. */
	static final double TILT = .25;
	/** How high the frame is above and below the trough. */
	static final int FRAME = 5;
	/**
	 * Where the bar comes out from under the ring, and the middle between there and its far end. From here to the trough lies the
	 * plate that holds her head.
	 */
	static final int START = HEAD_X + 8;
	static final int HALF = (REACH - START) / 2;

	/** Where the hours stand along the bar, from the twelfth to the twelfth. */
	static final int[] HOURS = new int[13];
	/** The pixels of the ring, clockwise from the top. */
	static final List<Spot> CIRCLE;

	/** A pixel counted from the middle of her head, and how far round it lies, 0 to 1 clockwise from the top. */
	record Spot(int x, int y, double turn) {
	}

	static {
		for (int i = 0; i < HOURS.length; i++) {
			HOURS[i] = LEFT + round(i * SPAN / 12.0);
		}
		HOURS[12]--;
		List<Spot> circle = new ArrayList<>();
		for (int y = -RING; y <= RING; y++) {
			for (int x = -RING; x <= RING; x++) {
				if (round(Math.hypot(x, y)) == RING) {
					circle.add(new Spot(x, y, wrap(Math.atan2(x, -y) / TAU, 1)));
				}
			}
		}
		circle.sort(Comparator.comparingDouble(Spot::turn));
		CIRCLE = List.copyOf(circle);
	}

	final Dots on = new Dots();
	/** For whatever stands out by itself, see {@link Dots#lay}. */
	final Dots loose = new Dots();
	double t;
	Moment s;
	/** Where the health ends. */
	double front;
	/** How far she has come in, 0 to 1. */
	double come;

	/** Begins a new picture. */
	void begin(double t, Moment s) {
		this.t = t;
		this.s = s;
		on.clear();
		front = LEFT + s.hp;
		come = Math.min(1, s.entered / 1300);
	}

	static double ease(double a) {
		double k = Math.clamp(a, 0, 1);
		return k * k * (3 - 2 * k);
	}

	static double wrap(double v, double n) {
		return (v % n + n) % n;
	}

	/** Clouds that drift through the void, 0 to 1. */
	static double cloud(double x, double y, double t) {
		double u = x / 21 + t / 7000;
		double v = y / 8;
		double w = soft(u * .9 + 7, v + t / 9000);
		return soft(u + w * 1.7, v * 1.2 + w * 1.5 + 3) * .66 + soft(u * 2.6 - w, v * 2.2 + 9 - t / 8000) * .34;
	}

	/** A pixel of the frame above the trough and its mirror image below; {@code row} counts outwards. */
	void frame(double x, int row, int color) {
		on.dot(x, TOP - 1 - row, color);
		on.dot(x, BOTTOM + row, color);
	}

	/** The gauge under the bar, the same small strip as everywhere. Unless she reels it is {@code pale} numbers fainter than her health. */
	void gauge(double stagger, int pale) {
		int full = round(Math.clamp(stagger, 0, 1) * Painter.GAUGE_LENGTH);
		boolean beat = s.groggy && floor(s.now / (pale > 0 ? 270 : 120)) % 2 != 0;
		int back = s.groggy ? 0 : pale;
		on.box(Painter.GAUGE_X, Painter.GAUGE_Y + 1, Painter.GAUGE_WIDTH, Painter.GAUGE_HEIGHT - 2, 7 - back);
		on.box(Painter.GAUGE_X + 1, Painter.GAUGE_Y, Painter.GAUGE_WIDTH - 2, Painter.GAUGE_HEIGHT, 7 - back);
		on.box(Painter.GAUGE_X + 1, Painter.GAUGE_Y + 1, Painter.GAUGE_WIDTH - 2, Painter.GAUGE_HEIGHT - 2, 0);
		for (int x = 0; x < Painter.GAUGE_LENGTH; x++) {
			for (int y = 0; y < 3; y++) {
				on.dot(Painter.GAUGE_X + 4 + x, Painter.GAUGE_Y + 3 + y, x >= full ? 1 : (y > 0 && !beat && x <= full - 3 ? 8 : 9) - back);
			}
		}
	}

	/** Whether a pixel, counted from the middle of the cube, belongs to one of its faces. */
	private interface Plate {
		boolean has(int i, int j);
	}

	private static final Plate LID = (i, j) -> Math.abs(i) <= 7 && j >= Math.abs(i) / 2.0 - 8 && j <= -Math.abs(i) / 2.0;
	private static final Plate NEAR = (i, j) -> i <= 0 && i >= -7 && j >= i / 2.0 && j <= 8 + i / 2.0;
	private static final Plate FAR = (i, j) -> i >= 0 && i <= 7 && j >= -i / 2.0 && j <= 8 - i / 2.0;

	/** One of her hands: a small engraved cube whose lids stand {@code gap} pixels apart. {@code dull} makes the light inside a little weaker. */
	void hand(double gap, boolean dull) {
		int d = round(Math.max(gap, Math.sin(t / 1700) > .93 ? 1 : 0));
		int cx = RIGHT + 14;
		int cy = MIDDLE - 1 + round(Math.sin(t / 900) * .8);
		loose.clear();
		for (int j = -6; d > 0 && j <= 6; j++) {
			for (int i = -6; i <= 6; i++) {
				if (Math.abs(i) / 2.0 + Math.abs(j) < 7) {
					loose.dot(cx + i, cy + j, (Math.abs(i) + Math.abs(j) < 5 ? 9 : 8) - (dull && d < 2 ? 1 : 0));
				}
			}
		}
		plate(LID, cx, cy - d, 3, 0, -4, 0);
		plate(NEAR, cx - d, cy + Math.ceilDiv(d, 2), 1, -3, 3, -.5);
		plate(FAR, cx + d, cy + Math.ceilDiv(d, 2), 2, 4, 2, .5);
		if (d == 0) {
			loose.dot(cx, cy, 9);
		}
		on.lay(loose);
	}

	/** One face of the cube with a bright edge and, around {@code u v}, its sign. */
	private void plate(Plate plate, int x, int y, int color, int u, int v, double slant) {
		for (int j = -9; j <= 9; j++) {
			for (int i = -7; i <= 7; i++) {
				if (plate.has(i, j)) {
					boolean rim = !plate.has(i - 1, j) || !plate.has(i + 1, j) || !plate.has(i, j - 1) || !plate.has(i, j + 1);
					double far = slant == 0 ? Math.abs(i) / 2.0 + Math.abs(j - v) : Math.abs(i - u) + Math.abs(j - v + (i - u) * slant);
					loose.dot(x + i, y + j, rim ? 8 : far < .8 ? 9 : far > 1.4 && far < 2.6 ? 7 : color);
				}
			}
		}
	}

	/**
	 * While she comes in: a tilted line of light runs out from her closed eye, turns level like the hand of a clock, and
	 * opens into the bar.
	 */
	void unfold() {
		double turned = ease((come - .3) / .36);
		double open = ease((come - .36) / .46);
		double end = HEAD_X + 12 + (REACH - HEAD_X - 16) * ease((come - .08) / .26);
		byte[] old = on.lift();
		for (int x = START; x <= end; x++) {
			int far = x - HEAD_X;
			double line = MIDDLE - (TILT * Math.min(far, 14) + .085 * Math.max(0, far - 14)) * (1 - turned);
			double side = (x - START - HALF) / (HALF * (1 + open * 1.3));
			double high = open * 27 * Math.pow(1 - side * side, .8);
			if (high > .6) {
				int off = round(line - MIDDLE);
				for (int y = (int) Math.ceil(line - high); y <= line + high; y++) {
					copy(old, x, y - off, y, 0);
				}
			}
			if (open < .97) {
				double tail = Math.min(1, (end - x) / 30 + .2);
				boolean tip = high <= 1 && x > end - 5;
				for (int way = -1; way <= 1; way += 2) {
					int y = round(high > 1 ? line + way * high : line);
					on.dot(x, y - 1, tip ? 9 : 7, tip ? 1 : .5 * tail);
					on.dot(x, y + 1, tip ? 9 : 7, tip ? 1 : .5 * tail);
					on.dot(x, y, tail >= .5 && open > .7 ? 8 : 9);
				}
			}
		}
	}

	/** Puts back a pixel of what was there before, {@code brighter} numbers brighter, but in another row. */
	void copy(byte[] old, int x, int from, int to, int brighter) {
		int color = from < 0 || from >= HEIGHT ? Dots.EMPTY : old[from * WIDTH + x + MARGIN];
		if (color >= 0) {
			on.dot(x, to, Math.min(9, color + brighter));
		}
	}

	/** Where the middle of her head is drawn: a blow pushes it back a little. */
	int headX(double hit) {
		return HEAD_X + (hit < 260 && !s.calm ? round(-2 * (1 - hit / 260)) : 0);
	}

	/** It floats, or hangs down while she reels, or else is {@code still}. */
	int headY(boolean still) {
		return HEAD_Y + (still ? 0 : s.groggy ? round(2 + Math.sin(s.now / 260) * 1.4) : round(Math.sin(s.now / 900) * .8));
	}

	// ---- her eye ----

	/** The lids of her eye, which open {@code up} and {@code down} pixels away from the tilted line at the widest place. */
	record Lids(double up, double down) {
		/** The eye reaches so many pixels to each side. */
		private static final int WIDE = 11;

		private static double along(int x) {
			return Math.clamp((x + 11.6) / 23.2, 0, 1);
		}

		private int upper(int x) {
			return round(-x * TILT - up * Math.pow(Math.sin(Math.PI * Math.pow(along(x), .9)), .85));
		}

		private int lower(int x) {
			return round(-x * TILT + down * Math.pow(Math.sin(Math.PI * Math.pow(along(x), 1.16)), .9));
		}

		/** The row of the upper lid, without single pixels that stick out. */
		int top(int x) {
			return Math.max(upper(x), Math.min(upper(x - 1), upper(x + 1)));
		}

		int bottom(int x) {
			return Math.min(lower(x), Math.max(lower(x - 1), lower(x + 1)));
		}

		/** Whether a pixel can be seen between them. */
		boolean show(int x, int y) {
			return y > top(x) && y < bottom(x);
		}
	}

	/** What there is between the lids; {@code shade} is the row that lies in the shadow of the upper one. */
	interface Iris {
		int color(int x, int y, boolean shade);
	}

	/** The open eye. The upper lid is drawn with a heavier stroke, and over it lies a fine {@code fold}, unless the eye is nearly shut. */
	void eye(int cx, int cy, Lids lids, boolean wide, int fold, Iris iris) {
		for (int x = -Lids.WIDE; x <= Lids.WIDE; x++) {
			int top = lids.top(x);
			int bottom = lids.bottom(x);
			for (int y = top + 1; y < bottom; y++) {
				on.dot(cx + x, cy + y, iris.color(x, y, y == top + 1));
			}
			stroke(cx + x, cy, bottom, lids.bottom(x - 1), 8);
			stroke(cx + x, cy, top, lids.top(x - 1), 9);
			if (x > -8 && x < 6) {
				on.dot(cx + x, cy + top - 1, x > -6 && x < 4 ? 9 : 8);
				if (wide && Math.hypot(x, top - 3) < RING - 1.5) {
					on.dot(cx + x, cy + top - 3, fold);
				}
			}
		}
	}

	/** One column of a line that stood at the row {@code before} in the last one: no gaps, and no corners. */
	private void stroke(int x, int cy, int row, int before, int color) {
		int next = before + Integer.signum(row - before);
		for (int y = Math.min(row, next); y <= Math.max(row, next); y++) {
			on.dot(x, cy + y, color);
		}
	}

	/** Which way she looks: along her health to where it ends, and a little about, unless she was {@code hit} just now. */
	double look(double hit) {
		return .4 + 2.7 * Math.clamp((front - 60) / 190, 0, 1) + (hit < 340 ? 0 : Math.sin(t / 1500) * .5);
	}

	/** How far her eye is shut because she blinks. */
	double blink() {
		double since = t % 5600;
		return since < 420 ? Math.sqrt(Sparks.bell(since / 420)) : 0;
	}
}
