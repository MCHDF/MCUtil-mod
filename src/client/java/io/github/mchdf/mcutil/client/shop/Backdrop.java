package io.github.mchdf.mcutil.client.shop;

import io.github.mchdf.mcutil.client.pixel.Image;
import io.github.mchdf.mcutil.client.pixel.Images;
import io.github.mchdf.mcutil.client.pixel.Pixels;
import java.util.Random;

/**
 * The stall itself, one pixel for each of the window's: the wall behind it with shelves and lanterns, the counter
 * with its cloth, and the awning. The wall and the counter are made of the game's own textures, so they are put
 * together here when the shop is opened. Everything is lit by the two lanterns.
 */
final class Backdrop {
	/** The middle of each lantern's flame. */
	static final int[] LAMP_X = {106, 376};
	static final int LAMP_Y = 51;
	/** Rows the awning takes, drips included. */
	static final int AWNING_BOTTOM = 36;
	static final int COUNTER_TOP = 128;
	static final int COUNTER_BOTTOM = 190;

	private static final int COUNTER_EDGE = 156;
	private static final int MIDDLE = Frame.WIDTH / 2;
	/** The light falls off in this many steps, with a little noise where two meet. */
	private static final double STEPS = 22;
	/** Which bricks of the wall are cracked: a row of bricks each, the leftmost brick first. */
	private static final String[] CRACKS = {"...X...X.......", "...X....X......", ".........X..X..", "X.....X........",
			"......X....X...", ".X...X.......X."};
	private static final double[] RED_CLOTH = {.55, .1, .15};
	private static final double[] PALE_CLOTH = {.80, .70, .58};
	private static final double[] TRIM = {.80, .62, .34};

	/** Three channels from 0 to 1 and whether anything is there, for one part of the picture. */
	private static final class Paint {
		final int left;
		final int top;
		final int width;
		final int height;
		final double[] rgb;
		final boolean[] there;

		Paint(int left, int top, int width, int height) {
			this.left = left;
			this.top = top;
			this.width = width;
			this.height = height;
			rgb = new double[width * height * 3];
			there = new boolean[width * height];
		}

		void set(int x, int y, double r, double g, double b) {
			if (inside(x, y)) {
				int at = (y - top) * width + x - left;
				rgb[at * 3] = r;
				rgb[at * 3 + 1] = g;
				rgb[at * 3 + 2] = b;
				there[at] = true;
			}
		}

		void set(int x, int y, double[] color, double light) {
			set(x, y, color[0] * light, color[1] * light, color[2] * light);
		}

		void set(int x, int y, int argb, double light) {
			if (argb >>> 24 >= Surface.SOLID) {
				set(x, y, (argb >> 16 & 0xFF) / 255. * light, (argb >> 8 & 0xFF) / 255. * light, (argb & 0xFF) / 255. * light);
			}
		}

		void shade(int x, int y, int w, int h, double light) {
			for (int j = y; j < y + h; j++) {
				for (int i = x; i < x + w; i++) {
					if (inside(i, j)) {
						int at = ((j - top) * width + i - left) * 3;
						rgb[at] *= light;
						rgb[at + 1] *= light;
						rgb[at + 2] *= light;
					}
				}
			}
		}

		/** Repeats a texture over the rectangle, its pixels {@code size} large, beginning at {@code shiftX shiftY} in it. */
		void tile(int x, int y, int w, int h, Image texture, double light, int size, int shiftX, int shiftY) {
			for (int j = Math.max(y, top); j < Math.min(y + h, top + height); j++) {
				for (int i = Math.max(x, left); i < Math.min(x + w, left + width); i++) {
					set(i, j, texel(texture, (i - x + shiftX) / size, (j - y + shiftY) / size), light);
				}
			}
		}

		private boolean inside(int x, int y) {
			return x >= left && y >= top && x < left + width && y < top + height;
		}

		Picture picture() {
			Picture out = new Picture(width, height);
			for (int i = 0; i < there.length; i++) {
				if (there[i]) {
					out.pixels.argb[i] = 0xFF000000 | channel(rgb[i * 3]) << 16 | channel(rgb[i * 3 + 1]) << 8 | channel(rgb[i * 3 + 2]);
				}
			}
			return out;
		}

		private static int channel(double value) {
			return (int) Math.round(Math.clamp(value, 0, 1) * 255);
		}
	}

	private Backdrop() {
	}

	private static Image block(String name) {
		return Images.get("minecraft:textures/block/" + name + ".png");
	}

	private static Image item(String name) {
		return Images.get("minecraft:textures/item/" + name + ".png");
	}

	/** A pixel of a texture as if it were 16 wide, over and over. */
	private static int texel(Image texture, int u, int v) {
		int fine = Math.max(1, texture.width() / 16);
		return texture.at(Math.floorMod(u, 16) * fine, Math.floorMod(v, 16) * fine);
	}

	/** The part of the wall from {@code left top} on, in the window's pixels; it goes on beyond the window on all sides. */
	static Picture wall(int left, int top, int width, int height) {
		Paint wall = new Paint(left, top, width, height);
		bricks(wall);
		shelf(wall, 16, 58);
		shelf(wall, 16, 88);
		shelf(wall, 392, 108);
		potion(wall, 18, 58, 0x7FD4FF);
		potion(wall, 30, 58, 0xFF8C1A);
		ware(wall, item("goat_horn"), 48, 58);
		potion(wall, 66, 58, 0xFF7EB6);
		for (int i = 0; i < 3; i++) {
			wall.tile(20 + i * 10, 78, 9, 10, block("bookshelf"), .9, 1, 1 + i * 5, 2);
		}
		ware(wall, item("amethyst_shard"), 52, 88);
		ware(wall, item("bell"), 68, 88);
		potion(wall, 394, 108, 0x8A8A8A);
		ware(wall, item("emerald"), 410, 108);
		potion(wall, 424, 108, 0xE0323C);
		potion(wall, 436, 108, 0x9BE08F);
		ware(wall, item("goat_horn"), 448, 108);
		for (int x : new int[] {4, 464}) {
			wall.shade(x - 2, top, 18, height, .6);
			wall.tile(x, top, 12, height, block("spruce_log"), .75, 1, 0, Math.floorMod(top, 16));
		}
		for (int y = 26; y < 46; y++) {
			wall.shade(left, y, width, 1, .45 + .55 * (y - 26) / 20);
		}
		light(wall, Backdrop::wallLight);
		// The shadow the awning throws, three pixels below its edge.
		for (int x = left; x < left + width; x++) {
			wall.shade(x, top, 1, awningEnd(x) + 3 - top, .55);
		}
		lantern(wall, LAMP_X[0]);
		lantern(wall, LAMP_X[1]);
		floor(wall);
		return wall.picture();
	}

	private static void bricks(Paint wall) {
		Image whole = block("deepslate_bricks");
		Image cracked = block("cracked_deepslate_bricks");
		Random random = new Random(4);
		for (int y = Math.floorDiv(wall.top - 8, 32); y * 32 + 8 < 168; y++) {
			for (int x = Math.floorDiv(wall.left, 32); x * 32 < wall.left + wall.width; x++) {
				boolean known = y >= -1 && x >= 0 && x < CRACKS[0].length();
				boolean crack = known ? CRACKS[y + 1].charAt(x) == 'X' : random.nextDouble() < .15;
				wall.tile(x * 32, y * 32 + 8, 32, 32, crack ? cracked : whole, 1.05, 2, 0, 0);
			}
		}
	}

	private static void shelf(Paint wall, int x, int y) {
		int length = 72;
		wall.shade(x + 2, y + 5, length, 5, .55);
		wall.tile(x, y, length, 5, block("spruce_planks"), .8, 1, 0, 1);
		wall.shade(x, y, length, 1, 1.35);
		wall.shade(x, y + 4, length, 1, .6);
		wall.tile(x + 4, y + 5, 3, 6, block("dark_oak_planks"), .8, 1, 0, 0);
		wall.tile(x + length - 7, y + 5, 3, 6, block("dark_oak_planks"), .8, 1, 0, 0);
	}

	private static void potion(Paint wall, int x, int y, int color) {
		Image bottle = item("potion");
		Image liquid = item("potion_overlay");
		int[] both = new int[256];
		for (int i = 0; i < both.length; i++) {
			int inside = texel(liquid, i % 16, i / 16);
			both[i] = inside >>> 24 < Surface.SOLID ? texel(bottle, i % 16, i / 16)
					: Pixels.tint(inside, 0xFF000000 | color);
		}
		ware(wall, new Image(16, 16, both), x, y);
	}

	/** An item standing on the shelf at {@code y}. */
	private static void ware(Paint wall, Image picture, int x, int y) {
		int lowest = 15;
		while (lowest > 0 && !anything(picture, lowest)) {
			lowest--;
		}
		for (int j = 0; j <= lowest; j++) {
			for (int i = 0; i < 16; i++) {
				wall.set(x + i, y - lowest - 1 + j, texel(picture, i, j), .8);
			}
		}
	}

	private static boolean anything(Image picture, int row) {
		for (int i = 0; i < 16; i++) {
			if (texel(picture, i, row) >>> 24 >= Surface.SOLID) {
				return true;
			}
		}
		return false;
	}

	private static void lantern(Paint wall, int x) {
		for (int y = 18; y < LAMP_Y - 13; y++) {
			for (int i = -2; i < 2; i++) {
				if (y % 4 == 1) {
					wall.set(x + i, y, .42, .36, .38);
				} else if (y % 4 != 3 && i > -2 && i < 1) {
					wall.set(x + i, y, .32, .27, .3);
				}
			}
		}
		Image picture = item("lantern");
		for (int j = 0; j < 32; j++) {
			for (int i = 0; i < 32; i++) {
				wall.set(x - 16 + i, LAMP_Y - 16 + j, texel(picture, i / 2, j / 2), 1.25);
			}
		}
	}

	/** Below the counter the wall fades into the dark. */
	private static void floor(Paint wall) {
		for (int y = 150; y < wall.top + wall.height; y++) {
			double dark = Math.min(1, (y - 150) / 30.);
			for (int x = wall.left; x < wall.left + wall.width; x++) {
				int at = ((y - wall.top) * wall.width + x - wall.left) * 3;
				wall.set(x, y, wall.rgb[at] * (1 - dark) + .055 * dark, wall.rgb[at + 1] * (1 - dark) + .03 * dark,
						wall.rgb[at + 2] * (1 - dark) + .045 * dark);
			}
		}
	}

	/** The light at a place, as three channels. */
	private interface Light {
		void at(int x, int y, double[] out);
	}

	private static void wallLight(int x, int y, double[] out) {
		double warm = 0;
		for (int lamp : LAMP_X) {
			double far = square(x - lamp) + square((y - LAMP_Y) * 1.1);
			warm += 1.5 / (1 + far / 1500) + .35 / (1 + far / 9000);
		}
		double cool = .35 * Math.exp(-(square(x - MIDDLE) / 9000 + square(y - 90) / 3000));
		out[0] = .17 + warm + cool * .75;
		out[1] = .13 + warm * .68 + cool * .5;
		out[2] = .2 + warm * .36 + cool * .9;
	}

	private static void counterLight(int x, int y, double[] out) {
		double warm = 0;
		for (int lamp : LAMP_X) {
			warm += 1 / (1 + (square(x - lamp) + square((y - 120) * 1.4)) / 5200);
		}
		double near = .5 * Math.exp(-(square(x - MIDDLE) / 16000. + square(y - 140) / 900.));
		out[0] = .3 + warm + near;
		out[1] = .24 + warm * .7 + near * .8;
		out[2] = .3 + warm * .42 + near * .62;
	}

	private static double square(double value) {
		return value * value;
	}

	private static void light(Paint paint, Light light) {
		Random random = new Random(4);
		double[] at = new double[3];
		for (int i = 0; i < paint.there.length; i++) {
			double noise = random.nextDouble() * .55;
			if (paint.there[i]) {
				light.at(paint.left + i % paint.width, paint.top + i / paint.width, at);
				for (int k = 0; k < 3; k++) {
					paint.rgb[i * 3 + k] *= Math.floor(at[k] * STEPS + noise) / STEPS;
					paint.rgb[i * 3 + k] = Math.min(1, paint.rgb[i * 3 + k]);
				}
			}
		}
	}

	/** Across a fold of the awning, 0 at its seams and 1 in its middle. */
	private static double fold(int x) {
		return Math.sqrt(1 - square((Math.floorMod(x, 16) - 7.5) / 8));
	}

	private static int awningEnd(int x) {
		return 21 + (int) Math.round(6 * fold(x));
	}

	/** The striped awning, from {@code left top} to its rounded and dripping lower edge. */
	static Picture awning(int left, int top, int width) {
		Paint awning = new Paint(left, top, width, AWNING_BOTTOM - top);
		double[] light = new double[3];
		for (int x = left; x < left + width; x++) {
			int stripe = Math.floorDiv(x, 16);
			double[] cloth = Math.floorMod(stripe, 2) == 0 ? RED_CLOTH : PALE_CLOTH;
			int end = awningEnd(x);
			int seam = Math.floorMod(x, 16);
			int drip = seam < 7 || seam > 8 ? 0 : stripe == 8 ? 10 - seam : stripe == 12 ? 13 - seam : 0;
			for (int y = top; y < end + drip; y++) {
				double shade = (.62 + .38 * fold(x)) * (.55 + .45 * Math.clamp(y / 14., 0, 1)) * (y == end - 1 ? .8 : 1);
				// Above the window's edge, on a screen that is higher, the cloth goes up into the dark.
				shade *= Math.max(0, 1 + Math.min(0, y) / 48.);
				wallLight(x, y, light);
				for (int k = 0; k < 3; k++) {
					light[k] = Math.min(1.25, .55 + light[k] * .5) * (y < end ? cloth[k] * shade : k == 0 ? .42 : k == 1 ? .07 : .11);
				}
				awning.set(x, y, light, 1);
			}
		}
		return awning.picture();
	}

	/** The counter in front of the merchant from {@link #COUNTER_TOP} down: the cloth on top, planks below. */
	static Picture counter() {
		Paint counter = new Paint(0, COUNTER_TOP, Frame.WIDTH, COUNTER_BOTTOM - COUNTER_TOP);
		Image planks = block("spruce_planks");
		for (int y = COUNTER_TOP; y < COUNTER_EDGE; y++) {
			counterTop(counter, planks, y);
		}
		for (int y = COUNTER_EDGE; y < COUNTER_BOTTOM; y++) {
			double shade = .62 - .2 * (y - COUNTER_EDGE) / (COUNTER_BOTTOM - COUNTER_EDGE);
			for (int x = 20; x < Frame.WIDTH - 20; x++) {
				counter.set(x, y, texel(planks, (x - 20) / 2, (y - COUNTER_EDGE) / 2), shade);
			}
		}
		counter.shade(34, COUNTER_TOP, Frame.WIDTH - 68, 1, .7);
		// The cloth hangs over the edge in points.
		for (int x = 40; x < Frame.WIDTH - 40; x++) {
			int end = COUNTER_EDGE + 13 - (int) Math.round(7 * Math.abs((x - 40) % 20 - 9.5) / 10);
			for (int y = COUNTER_EDGE; y <= end; y++) {
				if (y >= end - 1) {
					counter.set(x, y, TRIM, 1);
				} else {
					double shade = 1 - .25 * (y - COUNTER_EDGE) / 13;
					counter.set(x, y, .33 * shade, .09 * shade, .21 * shade);
				}
			}
		}
		counter.shade(20, COUNTER_EDGE, Frame.WIDTH - 40, 1, 1.25);
		counter.shade(20, COUNTER_EDGE + 1, Frame.WIDTH - 40, 1, .8);
		light(counter, Backdrop::counterLight);
		for (int y = 168; y < COUNTER_BOTTOM; y++) {
			counter.shade(0, y, Frame.WIDTH, 1, 1 - .8 * (y - 168) / (COUNTER_BOTTOM - 168));
		}
		return counter.picture();
	}

	/** One row of the counter's top, which is narrower at the back. */
	private static void counterTop(Paint counter, Image planks, int y) {
		double near = (double) (y - COUNTER_TOP) / (COUNTER_EDGE - COUNTER_TOP);
		double narrow = 1 - .075 * (1 - near);
		int left = (int) (34 - 14 * near);
		for (int x = left; x < Frame.WIDTH - left; x++) {
			counter.set(x, y, texel(planks, (int) Math.floor((x - MIDDLE) / narrow / 2), (int) (near * near * 8 + near * 8)), 1.05);
		}
		int cloth = (int) (52 - 12 * near);
		for (int x = cloth; x < Frame.WIDTH - cloth && y > COUNTER_TOP; x++) {
			int edge = Math.min(x - cloth, Frame.WIDTH - cloth - 1 - x);
			if (edge == 2 || edge == 3 || y == COUNTER_TOP + 3) {
				counter.set(x, y, TRIM, 1);
			} else {
				boolean light = Math.floorMod(Math.floorDiv((int) ((x - MIDDLE) / narrow), 6) + (int) (near * 6), 2) == 1;
				double shade = light ? 1 : .9;
				counter.set(x, y, .36 * shade, .10 * shade, .24 * shade);
			}
		}
	}
}
