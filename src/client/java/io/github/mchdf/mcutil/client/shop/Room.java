package io.github.mchdf.mcutil.client.shop;

import io.github.mchdf.mcutil.client.pixel.Colors;
import io.github.mchdf.mcutil.client.pixel.Pixels;

/** The stall around the merchant and the goods: wall, awning and counter, and the light and the dark on them. */
final class Room {
	private static final int DARKNESS = 0xFF0D0709;
	/** How far the light of a lantern reaches. */
	private static final int GLOW = 110;
	private static final double GLOW_BEND = .45;
	/** A lantern's flicker: when in its cycle it is how bright. */
	private static final double[] FLICKER_AT = {0, .22, .4, .63, .81, 1};
	private static final double[] FLICKER = {.8, 1, .86, 1, .78, .8};
	private static final double FLICKER_TIME = 2.6;

	private final Frame frame;
	private final int left;
	private final int top;
	private final Picture wall;
	private final Picture awning;
	private final Picture counter = Backdrop.counter();
	private final Picture[] dark = new Picture[2];
	private final Picture glow = glow();

	Room(Frame frame) {
		this.frame = frame;
		left = frame.firstX();
		top = frame.firstY();
		int width = frame.endX() - left;
		wall = Backdrop.wall(left, top, width, frame.endY() - top);
		awning = Backdrop.awning(left, top, width);
		for (int side = 0; side < 2; side++) {
			dark[side] = darkness(left, width, side);
		}
	}

	/** The dark on one side before its lantern burns, a single row to be stretched over the whole height. */
	private static Picture darkness(int left, int width, int side) {
		Picture out = new Picture(width, 1);
		for (int x = 0; x < width; x++) {
			double way = (left + x + .5) / Frame.WIDTH;
			double alpha = Math.clamp((.78 - (side == 0 ? way : 1 - way)) / .42, 0, 1);
			out.pixels.set(x, 0, Colors.alpha(DARKNESS, alpha));
		}
		return out;
	}

	private static Picture glow() {
		Picture out = new Picture(GLOW * 2, GLOW * 2);
		Pixels on = out.pixels;
		for (int y = 0; y < on.height; y++) {
			for (int x = 0; x < on.width; x++) {
				double far = Math.hypot(x + .5 - GLOW, y + .5 - GLOW) / GLOW;
				int color = far < GLOW_BEND ? Colors.mix(0xFFFFB054, 0xFFFF8C3C, far / GLOW_BEND) : 0xFFFF8C3C;
				double alpha = far < GLOW_BEND ? .3 - .2 * far / GLOW_BEND : .1 * (1 - far) / (1 - GLOW_BEND);
				on.set(x, y, Colors.alpha(color, alpha));
			}
		}
		return out;
	}

	private void show(Stage stage, Picture picture, int x, int y, double light) {
		int fromX = frame.x(x);
		int fromY = frame.y(y);
		stage.picture(picture, fromX, fromY, frame.x(x + picture.pixels.width) - fromX, frame.y(y + picture.pixels.height) - fromY, 1, light);
	}

	/** Everything behind the merchant. Until it is dark that is the room the player stands in. */
	void drawBehind(Stage stage, double opened) {
		if (opened < Opening.DARK) {
			stage.fill(0, 0, frame.screenWidth(), frame.screenHeight(), Colors.alpha(DARKNESS, Opening.part(opened, 0, Opening.DARK)));
		} else {
			show(stage, wall, left, top, 1);
			for (int side = 0; side < 2; side++) {
				stage.picture(dark[side], frame.x(left), 0, frame.x(left + wall.pixels.width) - frame.x(left), frame.screenHeight(),
						1 - Opening.flame(opened, side), 1);
			}
		}
		double in = Opening.part(opened, Opening.AWNING, .24);
		if (in > 0) {
			show(stage, awning, left, top + (int) Math.round(-38 * (1 - Opening.rise(in, 1.1))), light(opened));
		}
	}

	/** The counter and the lanterns' light on everything so far. */
	void drawBefore(Stage stage, double time, double opened, boolean calm) {
		double in = Opening.part(opened, Opening.COUNTER, .24);
		if (in > 0) {
			show(stage, counter, 0, Backdrop.COUNTER_TOP + (int) Math.round(146 * (1 - Opening.rise(in, .8))), light(opened));
		}
		for (int lamp = 0; lamp < 2; lamp++) {
			double flame = Opening.flame(opened, lamp);
			if (flame > 0) {
				double size = GLOW * (.6 + flame * .4);
				int x = frame.x(Backdrop.LAMP_X[lamp] - size);
				int y = frame.y(Backdrop.LAMP_Y - size);
				stage.glow(glow, x, y, frame.size(size * 2), frame.size(size * 2), flame * (calm ? .9 : flicker(time + lamp * 1.1)));
			}
		}
	}

	/** Cloth and wood stay in the dark until the lanterns burn. */
	private static double light(double opened) {
		return .4 + .3 * (Opening.flame(opened, 0) + Opening.flame(opened, 1));
	}

	private static double flicker(double time) {
		double at = time / FLICKER_TIME % 1;
		int i = 1;
		while (at > FLICKER_AT[i]) {
			i++;
		}
		return FLICKER[i - 1] + (FLICKER[i] - FLICKER[i - 1]) * (at - FLICKER_AT[i - 1]) / (FLICKER_AT[i] - FLICKER_AT[i - 1]);
	}
}
