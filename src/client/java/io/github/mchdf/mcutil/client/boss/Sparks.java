package io.github.mchdf.mcutil.client.boss;

import static io.github.mchdf.mcutil.client.boss.Noise.floor;
import static io.github.mchdf.mcutil.client.boss.Noise.rnd;
import static io.github.mchdf.mcutil.client.boss.Noise.round;

/** Things that fly about: steady sparks, splinters, clouds and cuts. All of them follow from the time alone. */
final class Sparks {
	private Sparks() {
	}

	/** One spark: {@code age} runs from 0 to 1; {@code u} and {@code v} are its own chance, anew in every life. */
	interface Spark {
		void at(int i, double age, double u, double v);
	}

	/** {@code count} sparks living {@code life} milliseconds each, spread evenly over the time. */
	static void spray(int count, double t, double life, Spark spark) {
		for (int i = 0; i < count; i++) {
			double at = t + i * life / count;
			int turn = floor(at / life);
			spark.at(i, at % life / life, rnd(i, turn), rnd(i + 50, turn));
		}
	}

	/** From 0 up to 1 and back again while {@code a} runs from 0 to 1. */
	static double bell(double a) {
		return Math.sin(Math.PI * Math.clamp(a, 0, 1));
	}

	/** A round cloud with a ragged rim, lit from above. */
	static void puff(Sheet on, double x, double y, double r, int rgb, double strength) {
		int reach = (int) Math.ceil(r);
		int shade = Tint.lit(rgb, .72);
		int light = Tint.lit(rgb, 1.3);
		for (int j = -reach; j <= reach; j++) {
			for (int i = -reach; i <= reach; i++) {
				double far = Math.sqrt(i * i + j * j) / r;
				if (far < 1 && rnd(floor(x) + i, floor(y) + j) > Math.pow(far, 7)) {
					on.dot(x + i, y + j, j > r * .35 ? shade : j < -r * .3 && i < r * .3 ? light : rgb, Math.min(1, strength * 1.2));
				}
			}
		}
	}

	/**
	 * Splinters of the bar thrown up from between {@code from} and {@code to}. {@code a} is their age from 0 to 1,
	 * {@code wide} and {@code up} how far they get.
	 */
	static void toss(Sheet on, Skin skin, int count, double a, int seed, double from, double to, double wide, double up) {
		for (int i = 0; i < count; i++) {
			double u = rnd(i, seed);
			double v = rnd(i + 90, seed);
			double w = rnd(i + 180, seed);
			if (a > .6 && w < (a - .6) * 2.5) {
				continue;
			}
			double x = from + (to - from) * u + (v - .5) * 2 * wide * a;
			double y = Sheet.MIDDLE - 2 + (rnd(i + 40, seed) - .5) * 8 - up * (.35 + w * .65) * a + skin.gravity * a * a;
			skin.bits[floor(w * 97) % skin.bits.length].draw(on, round(x), round(y), floor(a * 7 + i) % 2 != 0);
		}
	}

	/** A cut of light from one point to the other. */
	static void slash(Sheet on, double x, double y, double u, double v, double a, int rgb) {
		if (a <= 0 || a >= 1) {
			return;
		}
		int steps = 260;
		double from = a < .35 ? 0 : (a - .35) / .65;
		double to = Math.min(1, a / .3);
		for (int k = floor(from * steps); k < to * steps; k++) {
			double q = (double) k / steps;
			double thick = 4.4 * bell(q) * (1 - a * .5);
			for (int j = (int) -Math.ceil(thick); j <= thick; j++) {
				on.dot(round(x + (u - x) * q), round(y + (v - y) * q) + j, Math.abs(j) < thick * .45 ? 0xFFFFFF : rgb);
			}
		}
	}
}
