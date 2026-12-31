package io.github.mchdf.mcutil.client.queen;

import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Maths;

/**
 * The colours of the void: one ramp of ten, darkest first, those of the Warden's face on its health bar and one more for the
 * hottest texels. Everything in the void is a place on this ramp, 0 to 1. When she awakens the last pass puts another ramp in
 * its place, {@link #WHITE}, and nothing before it needs to know.
 */
final class Void {
	static final Light[] DEEP = ramp(0x050412, 0x0D1217, 0x0B212A, 0x062E37, 0x034150, 0x074857, 0x05625D, 0x009295, 0x29DFEB, 0xE2FFFB);
	/** What each of them turns into. */
	static final Light[] WHITE = ramp(0xF4FFFD, 0xE3F6F4, 0xC9E6E6, 0xB2D8DB, 0x96C4CB, 0x7FB4BE, 0x5A97A6, 0x2B6E80, 0x0B2F3C, 0x020A12);
	/** The three brightest, for sparks and light. */
	static final Light C7 = DEEP[7];
	static final Light C8 = DEEP[8];
	static final Light C9 = DEEP[9];

	private Void() {
	}

	private static Light[] ramp(int... colors) {
		Light[] ramp = new Light[colors.length];
		for (int i = 0; i < ramp.length; i++) {
			Light c = Light.of(colors[i], 1);
			ramp[i] = Light.rgb(shown(c.r()), shown(c.g()), shown(c.b()));
		}
		return ramp;
	}

	/** The light that leaves the curve of {@code tone.glsl} as just this colour. */
	private static double shown(double y) {
		double a = 2.3 - 2.1 * y;
		double b = .05 - .62 * y;
		return (-b + Math.sqrt(b * b + .4 * y * a)) / (2 * a);
	}

	/** The colour at a place of the ramp, 0 to 1. */
	static Light at(double place) {
		double x = Maths.clamp(place) * 9;
		int i = (int) Math.min(8, Math.floor(x));
		return DEEP[i].mix(DEEP[i + 1], x - i);
	}

	/** How bright a colour is; the last pass finds its place on the ramp by this. */
	static double bright(Light c) {
		return c.r() * .25 + c.g() * .6 + c.b() * .15;
	}

	/**
	 * A colour of the ramp that stays as it is when everything else has turned, for what is on the players' side. Pure red says
	 * so to the last pass; nothing else in the void is red.
	 */
	static Light calm(double place, double a) {
		return new Light((float) bright(at(place)), 0, 0, (float) a);
	}
}
