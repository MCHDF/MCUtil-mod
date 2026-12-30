package io.github.mchdf.mcutil.client.hud;

import io.github.mchdf.mcutil.client.pixel.Colors;
import io.github.mchdf.mcutil.client.pixel.Pixels;

/** The HP: a square vessel of blood with rolling waves and bubbles, and around it the outline that beats when little is left. */
public final class Vessel {
	/** The vessel in the HUD: its corner and size, without the frame. */
	public static final int X = 104;
	public static final int Y = 10;
	public static final int SIZE = 44;
	/** The liquid's canvas, one pixel inside the vessel. */
	public static final int INSIDE = SIZE - 2;

	/** The outline's canvas starts this far from the vessel's corner, to leave room for the rings. */
	public static final int MARGIN = 16;
	public static final int AROUND_WIDTH = SIZE + 2 * MARGIN;
	public static final int AROUND_HEIGHT = AROUND_WIDTH + 3;

	private static final int RED = 0xFFFF4A4F;
	private static final int HOT = 0xFFFFD0C8;
	private static final int LOST = 0xFFE9B9A6;
	/** What drips from the frame: place, width and length. */
	private static final int[][] DRIPS = {{5, 2, 2}, {12, 1, 1}, {22, 1, 3}, {31, 2, 1}, {38, 1, 2}};

	/** The heartbeat, in seconds: two beats, each sending a wave out one ring per step. */
	private static final double STEP = .04;
	static final double SECOND = .28;
	private static final Beat[] BEATS = {new Beat(0, 12, 1), new Beat(SECOND, 8, .6)};

	private record Beat(double at, int reach, double power) {
	}

	/** Height of each pixel column over one wave. */
	private static final int[] SWELL = {0, 1, 1, 2, 2, 3, 3, 3, 2, 2, 1, 0, 0, -1, -1, -2, -2, -2, -1, -1, 0};
	private static final int[] CHOP = {0, 1, 1, 2, 2, 1, 1, 0, -1, -1, -2, -2, -1, -1};
	/** The swell right after a hit. */
	private static final int[] SURGE = {0, 2, 2, 4, 4, 5, 5, 5, 4, 4, 2, 0, 0, -2, -2, -4, -4, -4, -2, -2, 0};
	/** Everything in the vessel repeats after this many milliseconds. */
	private static final int LOOP = 3360;

	/** Column, size, pixels a second and start. Big ones keep to the sides, clear of the numbers. */
	private record Bubble(int x, int size, int speed, double start) {
	}

	private static final Bubble[] BUBBLES = {new Bubble(4, 6, 26, .1), new Bubble(33, 4, 22, .5), new Bubble(11, 2, 17, .75),
			new Bubble(27, 2, 19, .25), new Bubble(19, 1, 13, .4), new Bubble(36, 3, 20, .95), new Bubble(8, 3, 23, .62),
			new Bubble(23, 1, 15, .05)};
	private static final String[] BUBBLE = {"", "X", "XX XX", ".X. X.X .X.", ".XX. XX.X X..X .XX.", "",
			"..XX.. .XX.X. XX...X X....X .X..X. ..XX.."};
	/** How the drops of a burst bubble fly up. */
	private static final int[] DROP = {2, 1, -1};

	/** For each pixel of the outline's canvas: 0 nothing, -1 the frame, 1 the outline, 2 and up the rings, near to far. */
	private static final int[] AROUND = around();

	private Vessel() {
	}

	private static int[] around() {
		Pixels frame = new Pixels(AROUND_WIDTH, AROUND_HEIGHT);
		frame.cut(MARGIN - 2, MARGIN - 2, SIZE + 4, SIZE + 4, Colors.INK);
		for (int[] drip : DRIPS) {
			frame.fill(MARGIN + drip[0], MARGIN + SIZE + 2, drip[1], drip[2], Colors.INK);
		}
		int[] rings = new int[frame.argb.length];
		for (int i = 0; i < rings.length; i++) {
			rings[i] = frame.argb[i] == 0 ? 0 : -1;
		}
		frame.outline(2, Colors.BONE);
		mark(frame, rings, 1);
		for (int ring = 0; ring < BEATS[0].reach; ring++) {
			// Every other ring also grows around corners, which keeps them round.
			grow(frame, ring % 2 == 0);
			mark(frame, rings, ring + 2);
		}
		return rings;
	}

	private static void mark(Pixels frame, int[] rings, int as) {
		for (int i = 0; i < rings.length; i++) {
			if (rings[i] == 0 && frame.argb[i] != 0) {
				rings[i] = as;
			}
		}
	}

	private static void grow(Pixels frame, boolean corners) {
		int[] before = frame.argb.clone();
		for (int y = 0; y < frame.height; y++) {
			for (int x = 0; x < frame.width; x++) {
				if (before[y * frame.width + x] != 0) {
					frame.dot(x + 1, y, Colors.BONE);
					frame.dot(x - 1, y, Colors.BONE);
					frame.dot(x, y + 1, Colors.BONE);
					frame.dot(x, y - 1, Colors.BONE);
					if (corners) {
						frame.dot(x + 1, y + 1, Colors.BONE);
						frame.dot(x - 1, y + 1, Colors.BONE);
						frame.dot(x + 1, y - 1, Colors.BONE);
						frame.dot(x - 1, y - 1, Colors.BONE);
					}
				}
			}
		}
	}

	/** The frame and its outline, which goes red and beats like a heart while {@code low}. */
	public static void paintAround(Pixels on, boolean low, double now) {
		for (int i = 0; i < AROUND.length; i++) {
			int ring = AROUND[i];
			int x = i % AROUND_WIDTH;
			int y = i / AROUND_WIDTH;
			if (ring == -1) {
				on.dot(x, y, Colors.INK);
			} else if (ring == 1) {
				on.dot(x, y, low ? RED : Colors.BONE);
			}
			if (ring > 0 && low) {
				for (Beat beat : BEATS) {
					if (ring == 1) {
						on.dot(x, y, Colors.alpha(HOT, beat.power * glow(now - beat.at)));
					} else if (ring - 2 < beat.reach) {
						int out = ring - 2;
						on.dot(x, y, Colors.alpha(RED, beat.power * (1 - (double) out / beat.reach) * glow(now - beat.at - out * STEP)));
					}
				}
			}
		}
	}

	/** How bright something is that lights up once a second and fades quickly. */
	private static double glow(double time) {
		double t = time - Math.floor(time);
		return t < .04 ? 1 : Math.max(0, 1 - (t - .04) / .14);
	}

	/** What is inside: {@code strip} is the width of the dark strip behind the maximum. */
	public static void paintInside(Pixels on, HudModel model, int strip, double now) {
		int n = INSIDE;
		long time = (long) (now * 1000);
		int blood = (int) Math.round(n * model.share());
		int before = (int) Math.round(n * model.ghostShare(now));
		int extra = (int) Math.round(n * model.absorptionShare());
		int[] swell = before > blood ? SURGE : SWELL;
		on.fill(0, 0, n, n, 0xFF2B0D12);
		if (before > blood) {
			water(on, before, swell, 80, true, 0, LOST, 0, time);
		}
		if (extra > 0) {
			water(on, blood + extra, CHOP, 120, false, 1, 0xFF9C6A1C, 0xFFC08A2C, time);
			water(on, blood + extra, swell, 80, true, 0, 0xFFE0A02C, Colors.GOLD, time);
		} else if (before <= blood) {
			water(on, blood, CHOP, 120, false, 1, 0xFF7C141C, 0xFFA8242D, time);
		}
		water(on, blood, swell, 80, true, 0, 0xFFB81F28, 0xFFFF7A7F, time);
		if (blood > 12) {
			water(on, 6, CHOP, 240, false, 0, 0xFF9E1922, 0, time);
		}
		if (blood > 2) {
			for (Bubble bubble : BUBBLES) {
				bubble(on, bubble, Math.min(n - 1, blood + extra), extra > 0 ? 0xFFFFE9A8 : 0xFFFF9C98, time);
			}
		}
		int shine = 0x73FFF0E6;
		on.fill(2, 4, 1, 13, shine);
		on.fill(3, 3, 1, 5, shine);
		on.fill(2, 19, 1, 3, shine);
		on.dot(0, 0, Colors.INK);
		on.dot(n - 1, 0, Colors.INK);
		on.dot(0, n - 1, Colors.INK);
		on.dot(n - 1, n - 1, Colors.INK);
		on.cut((n - strip) / 2, 26, strip, 11, 0xC7150B0F);
	}

	/** A body of liquid whose surface slides sideways, one column every {@code pace} milliseconds, while all of it heaves. */
	private static void water(Pixels on, int high, int[] wave, int pace, boolean left, int lift, int color, int light, long time) {
		if (high <= 0) {
			return;
		}
		int step = (int) (time / pace % wave.length);
		int shift = left ? step : wave.length - 1 - step;
		int quarter = (int) (time % (LOOP / 2) / (LOOP / 8));
		int heave = quarter == 1 ? -1 : quarter == 3 ? 1 : 0;
		for (int x = 0; x < INSIDE; x++) {
			// The lowest trough still leaves a pixel of liquid, the highest crest stays inside.
			int top = Math.clamp(INSIDE - high - lift - wave[(x + shift) % wave.length], 0, INSIDE - 1) + heave;
			on.fill(x, top, 1, INSIDE - top, color);
			if (light != 0) {
				on.dot(x, top, light);
			}
		}
	}

	/** A bubble rises from the floor to the surface at {@code top} and bursts there, throwing up a few drops. */
	private static void bubble(Pixels on, Bubble bubble, int top, int drops, long time) {
		if (bubble.size * 3 > top) {
			return;
		}
		int turns = Math.clamp(Math.round(LOOP / 1000f * bubble.speed * .86f / top), 1, 6);
		double t = ((double) time / LOOP * turns + bubble.start) % 1;
		int surface = INSIDE - top;
		if (t < .86) {
			int quarter = (int) ((time + Math.round(bubble.start * LOOP / turns)) % (LOOP / 4) / (LOOP / 16));
			int sway = quarter == 1 ? 1 : quarter == 3 ? -1 : 0;
			on.stamp(BUBBLE[bubble.size], 0xCCFFC8BE, bubble.x + sway, INSIDE - (int) (t / .86 * top));
		} else if (bubble.size > 1) {
			int step = Math.min(2, (int) ((t - .86) / .14 * 3));
			int color = Colors.alpha(drops, 1 - step * .2);
			on.dot(bubble.x - 1, surface - 1 + DROP[step], color);
			on.dot(bubble.x + bubble.size / 2, surface - 3 + DROP[step], color);
			on.dot(bubble.x + bubble.size, surface - 2 + DROP[step], color);
		}
	}
}
