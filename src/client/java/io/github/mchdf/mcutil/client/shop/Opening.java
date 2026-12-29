package io.github.mchdf.mcutil.client.shop;

/**
 * What appears when, in seconds from the right click on the merchant: it gets dark, the awning and the counter come
 * in, the lanterns light up one after the other, the merchant rises from behind the counter and tosses the goods
 * into place, and last their price tags drop.
 */
final class Opening {
	static final double DARK = .16;
	static final double AWNING = .12;
	static final double COUNTER = .16;
	static final double SIGN = .2;
	static final double[] LAMPS = {.32, .46};
	static final double MERCHANT = .52;
	static final double PURSE = .55;
	static final double PANEL = .6;
	static final double GOODS = .8;
	static final double BUBBLE = .84;
	/** Between one thing tossed and the next, and how long each flies. */
	static final double GAP = .06;
	static final double FLIGHT = .34;
	static final double STAMP = 1.62;
	static final double END = 1.95;
	/** The time of a stall where everything stands. */
	static final double DONE = 99;

	private Opening() {
	}

	/** When the thing at this place lands. */
	static double landing(int place) {
		return GOODS + place * GAP + FLIGHT;
	}

	/** How much of the stretch that begins at {@code from} and takes {@code length} is over, 0 to 1. */
	static double part(double time, double from, double length) {
		return Math.clamp((time - from) / length, 0, 1);
	}

	/** From 0 to 1, going a little beyond ({@code over}) before it settles. */
	static double rise(double part, double over) {
		if (part <= 0 || part >= 1) {
			return part <= 0 ? 0 : 1;
		}
		double left = part - 1;
		return 1 + (over + 1) * left * left * left + over * left * left;
	}

	/** How bright a lantern burns: it catches, dips once and then burns. */
	static double flame(double time, int lamp) {
		double u = part(time, LAMPS[lamp], .26);
		return u <= 0 ? 0 : u < .2 ? .75 : u < .42 ? .3 : .3 + .7 * (u - .42) / .58;
	}
}
