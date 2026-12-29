package io.github.mchdf.mcutil.client.boss;

import static io.github.mchdf.mcutil.client.boss.Noise.floor;
import static io.github.mchdf.mcutil.client.boss.Noise.rnd;
import static io.github.mchdf.mcutil.client.boss.Noise.round;
import static io.github.mchdf.mcutil.client.boss.Noise.soft;
import static io.github.mchdf.mcutil.client.boss.Sheet.HEIGHT;
import static io.github.mchdf.mcutil.client.boss.Sheet.MARGIN;
import static io.github.mchdf.mcutil.client.boss.Sheet.MIDDLE;
import static io.github.mchdf.mcutil.client.boss.Sheet.REACH;
import static io.github.mchdf.mcutil.client.boss.Sheet.WIDTH;
import static io.github.mchdf.mcutil.client.boss.Tint.lit;
import static io.github.mchdf.mcutil.client.boss.Tint.mix;

/** The ways a bar falls apart when its boss dies. Each takes the painted bar to pieces while {@code k} runs from 0 to 1. */
enum Ending {
	/** Pours away from the right end, grain by grain. */
	CRUMBLE {
		@Override
		void play(Sheet on, double k) {
			on.scatter((x, y, rgb) -> {
				double go = (k * 1.5 - rnd(x >> 1, y >> 1) * .5 - (1 - (double) x / REACH) * .45) * 1.7;
				if (go <= 0) {
					on.dot(x, y, rgb);
				} else if (go <= .95) {
					on.dot(x + (rnd(x, y) - .5) * go * 14, y + go * go * 60, rgb);
				}
			});
		}
	},
	/** The shaft breaks in the middle and both halves drop. */
	SNAP {
		private static final int BREAK = 150;

		@Override
		void play(Sheet on, double k) {
			on.scatter((x, y, rgb) -> {
				if (k > .62 && rnd(x, y) < (k - .62) * 2.7) {
					return;
				}
				if (x < BREAK + y % 5) {
					on.dot(x - k * 8, y + k * k * 46 + (x - BREAK) * -.22 * k * x / BREAK, rgb);
				} else {
					on.dot(x + k * 10, y + k * k * 54 + (BREAK - x) * .2 * k, rgb);
				}
			});
			for (int i = 0; i < 16 && k < .5; i++) {
				on.dot(BREAK + (rnd(i, 1) - .5) * 80 * k, MIDDLE + (rnd(i, 2) - .7) * 50 * k + 70 * k * k, i % 2 != 0 ? 0xD9AE7C : 0x74552F);
			}
		}
	},
	/** Runs down in thick drops. */
	MELT {
		@Override
		void play(Sheet on, double k) {
			int[] old = on.lift();
			for (int column = 0; column < WIDTH; column++) {
				int x = column - MARGIN;
				double off = k * k * 78 * (.35 + soft(x / 5.0, 4) * 1.1);
				for (int y = HEIGHT - 1; y >= 0; y--) {
					int rgb = old[y * WIDTH + column] & 0xFFFFFF;
					if (old[y * WIDTH + column] == 0) {
						continue;
					}
					double to = y + k * 14 + off;
					on.dot(x, to, rgb);
					for (int j = 1; off > 2 && j < Math.min(off * .3, 5); j++) {
						on.dot(x, to - j, lit(rgb, .9));
					}
				}
			}
			if (k > .7) {
				on.scatter((x, y, rgb) -> {
					if (rnd(x >> 1, y >> 1) >= (k - .7) * 3.4) {
						on.dot(x, y, rgb);
					}
				});
			}
		}
	},
	/** Carried off by the wind. */
	BLOW {
		@Override
		void play(Sheet on, double k) {
			on.scatter((x, y, rgb) -> {
				double go = (k * 1.9 - (1 - (double) x / REACH) * .75 - soft(x / 9.0, y / 4.0) * .3) * 1.3;
				if (go <= 0) {
					on.dot(x, y, rgb);
				} else if (go <= 1) {
					on.dot(x + go * go * 130, y + Math.sin(x * .06 + go * 7) * 12 * go - go * 10, go > .3 ? 0xDCE8FF : rgb, 1 - go);
				}
			});
		}
	},
	/** Splits along cracks and falls in pieces. */
	SHATTER {
		@Override
		void play(Sheet on, double k) {
			on.scatter((x, y, rgb) -> {
				int i = floor((x + soft(y / 7.0, 3) * 9) / 12);
				int j = floor((y + soft(x / 8.0, 5) * 9) / 9);
				double v = rnd(i, j + 300);
				double go = Math.max(0, k * 1.35 - .1 - v * .12);
				if (go <= .96) {
					on.dot(x + (v - .5) * 46 * go, y + (rnd(i + 70, j) - .75) * 40 * go + 84 * go * go, k < .1 ? mix(rgb, 0xFFFFFF, .7) : rgb);
				}
			});
		}
	},
	/** A glowing edge eats it from the right. */
	BURN {
		@Override
		void play(Sheet on, double k) {
			on.scatter((x, y, rgb) -> {
				double go = k * 1.15 - (1 - (double) x / REACH) * .8 - soft(x / 7.0, y / 5.0) * .22;
				if (go <= .035) {
					on.dot(x, y, go > .012 ? 0xFFFBD2 : go > -.01 ? 0xFFAE2A : go > -.04 ? 0xB03A0C : go > -.09 ? lit(rgb, .35) : rgb);
				}
			});
			double at = REACH * (1 - (k * 1.15 - .11) / .8);
			for (int i = 0; i < 24; i++) {
				double q = (k * 5 + rnd(i, 21)) % 1;
				on.dot(at + (rnd(i, 22) - .3) * 34, MIDDLE + 8 - q * 40, q < .5 ? 0xFFAE2A : 0x5A4A46, 1 - q);
			}
		}
	},
	/** Turns black and drifts up as smoke. */
	SMOKE {
		@Override
		void play(Sheet on, double k) {
			on.scatter((x, y, rgb) -> {
				double go = (k * 1.6 - soft(x / 13.0, y / 6.0) * .7) * 1.25;
				if (go <= 0) {
					on.dot(x, y, mix(rgb, 0x0B090D, Math.min(1, k * 1.4)));
				} else if (go <= 1) {
					on.dot(x + Math.sin(y * .3 + go * 5 + x * .05) * 7 * go, y - go * go * 34, rnd(x, y) > .94 ? 0xFF5A6E : 0x15101A, 1 - go);
				}
			});
		}
	},
	/** Huge jaws close on it. */
	BITE {
		@Override
		void play(Sheet on, double k) {
			double near = Math.min(1, k / .35);
			double away = Math.max(0, (k - .55) / .45);
			if (k >= .33) {
				on.clear();
			}
			double gap = 32 * (1 - near * near);
			for (int x = 14; x < REACH - 4; x++) {
				for (int side = -1; side <= 1; side += 2) {
					int u = (x + (side < 0 ? 0 : 9)) % 18;
					double high = 16 + 13 * (1 - Math.abs(u - 8.5) / 9);
					for (int j = 0; j < high; j++) {
						if (rnd(x, j) >= away * 1.1) {
							on.dot(x, MIDDLE + side * (16 + gap - j + away * 40), j < 3 ? 0x4A1024 : j < 10 ? 0x8A2340 : j < 12 ? 0xC23657
									: u < 7 ? 0xFFF7E6 : u < 12 ? 0xE0CFB0 : 0xA98F6C);
						}
					}
				}
			}
		}
	},
	/** The heartbeat stops: a flat line, then nothing. */
	COLLAPSE {
		private static final int[] BEAT = {0, -3, -9, 7, 3, -2, 0};

		@Override
		void play(Sheet on, double k) {
			if (k < .45) {
				double q = 1 - (k / .45) * (k / .45);
				on.scatter((x, y, rgb) -> on.dot(x, MIDDLE + (y - MIDDLE) * q, mix(rgb, 0xE8FFFC, (1 - q) * .8)));
				return;
			}
			on.clear();
			double q = (k - .45) / .55;
			double end = 250 * (1 - q * q);
			for (int x = 14; x < 14 + end; x++) {
				double off = Math.abs(x - 60 - q * 300);
				int beat = q < .5 && off < 6.5 ? BEAT[round(off)] : 0;
				on.box(x, MIDDLE + beat, 1, 2, x > 8 + end ? 0xFFFFFF : 0x5CF7EE);
			}
			double r = 4 + q * 40;
			for (int i = 0; i < 60; i++) {
				on.dot(14 + end + Math.cos(i * .105) * r * .5, MIDDLE + Math.sin(i * .105) * r * .5, 0x5CF7EE, 1 - q);
			}
		}
	};

	abstract void play(Sheet on, double k);
}
