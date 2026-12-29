package io.github.mchdf.mcutil.client.boss;

import static io.github.mchdf.mcutil.client.boss.Noise.floor;
import static io.github.mchdf.mcutil.client.boss.Noise.rnd;
import static io.github.mchdf.mcutil.client.boss.Noise.round;
import static io.github.mchdf.mcutil.client.boss.Noise.soft;
import static io.github.mchdf.mcutil.client.boss.Sheet.BOTTOM;
import static io.github.mchdf.mcutil.client.boss.Sheet.LEFT;
import static io.github.mchdf.mcutil.client.boss.Sheet.RIGHT;
import static io.github.mchdf.mcutil.client.boss.Sheet.SPAN;
import static io.github.mchdf.mcutil.client.boss.Sheet.TOP;
import static io.github.mchdf.mcutil.client.boss.Tint.pick;

/** 끈적 군주: jelly, nothing about it stays still. */
final class SlimeLord extends Skin {
	private static final int[] JELLY = {0xC9FF8E, 0xB6F97A, 0xA2F067, 0x8CE354};

	/** The awakened one is a magma cube, whose face is made of eight slices. */
	private final Face magma = new Face(8, 8, 3).from("slime/magmacube", 64)
			.part(8, 8, 8, 1, 0, 0).part(8, 17, 8, 1, 0, 1).part(8, 26, 8, 1, 0, 2).part(8, 35, 8, 1, 0, 3)
			.part(40, 8, 8, 1, 0, 4).part(40, 17, 8, 1, 0, 5).part(40, 26, 8, 1, 0, 6).part(40, 35, 8, 1, 0, 7);

	SlimeLord() {
		color = 0xA5F07C;
		pit = 0x16351B;
		ghost = 0xE6FFD2;
		headX = 25;
		headY = 31;
		// The eyes and the mouth lie inside, under the clear shell, whose back wall shows at the rim.
		face = new Face(8, 8, 3).from("slime/slime", 64).mirrored(24, 8, 8, 8, 0, 0).part(6, 22, 6, 6, 1, 1)
				.part(34, 2, 2, 2, 1, 2).part(34, 6, 2, 2, 5, 2).part(33, 9, 1, 1, 4, 5).part(8, 8, 8, 8, 0, 0);
		bits = new Stamp[] {Stamp.of(".g. gLg ggg .g.", 'g', 0x58B948, 'L', 0xD2FFAE), Stamp.of("gL gg", 'g', 0x72CE49, 'L', 0xE9FFD2),
				Stamp.of("g", 'g', 0x86DB62)};
		gravity = 85;
		ending = Ending.MELT;
	}

	@Override
	Face face(boolean awakened) {
		return awakened ? magma : face;
	}

	@Override
	void body(Sheet on, double t, Moment s) {
		double swing = 1 + s.jolt() * 3.2;
		double at = s.wave() * 330 - 20;
		for (int x = LEFT - 16; x < RIGHT + 20; x++) {
			// The end is rounded, and in a surge a bulge runs through.
			double end = Math.max(0, x - RIGHT - 8) / 12.0;
			double bulge = s.wave() > 0 ? 9 * Math.exp(-((x - at) / 13) * ((x - at) / 13)) : 0;
			double up = 4 + Math.sin(x * .11 + t / 380 + s.hit / 45) * 1.4 * swing + Math.sin(x * .043 - t / 620) * 1.2 + bulge
					- end * end * 9 + (x > RIGHT ? 3 : 0);
			int cell = x / 7;
			double drip = rnd(cell, 2) > .45 && x % 7 > 1 && x % 7 < 5 ? (.5 + .5 * Math.sin(t / 700 + cell * 2.1)) * 6 * rnd(cell, 5) : 0;
			double down = 4 + Math.sin(x * .09 - t / 450 - s.hit / 45) * 1.2 * swing + bulge * .6 + drip - end * end * 8 + (x > RIGHT ? 3 : 0);
			int first = round(TOP - up);
			int last = round(BOTTOM + down) - 1;
			for (int y = first; y <= last; y++) {
				boolean seam = (y == TOP - 1 || y == BOTTOM) && x > LEFT - 2 && x <= RIGHT;
				on.dot(x, y, seam ? 0x24642B : y == first ? 0xC6FFA0 : y == first + 1 ? 0x86DB62 : y == last ? 0x2F7A30
						: y == last - 1 ? 0x3F9A3C : 0x58B948);
			}
		}
		int y = TOP + 1 + round(Math.sin(t / 380));
		on.box(RIGHT + 5, y, 3, 3, 0x1F5A27);
		on.box(RIGHT + 12, y, 3, 3, 0x1F5A27);
		on.box(RIGHT + 10, y + 5, 2, 2, 0x1F5A27);
		on.box(RIGHT + 4, y - 4, 4, 1, 0xEAFFDA);
	}

	@Override
	int fill(int x, int y, double t, Moment s) {
		// Little slimes swim in it.
		double way = x - t / 130;
		int nth = floor(way / 34);
		int a = floor(way - nth * 34);
		int b = y - 2 - round(rnd(nth, 9) * 2);
		if (a < 5 && b >= 0 && b < 5) {
			boolean dark = b == 1 && (a == 1 || a == 3) || b == 3 && a == 2;
			return dark ? 0x2F7A30 : b != 0 ? 0x6FDB4E : 0xB9FF92;
		}
		return y < 1 ? 0xE2FFC8 : pick(JELLY, y / 10.0 + soft(x / 14.0 + t / 800, y / 4.0) * .3 - .1);
	}

	@Override
	double edge(int y, double t, Moment s) {
		return 3 - (y - 4.5) * (y - 4.5) * .22 + Math.sin(t / 260) * 1.4 + Math.sin(s.hit / 40) * 5 * s.jolt();
	}

	@Override
	void air(Sheet on, double t, Moment s) {
		Sparks.spray(5, t, 1900, (i, age, u, v) -> {
			double x = LEFT + u * SPAN;
			double y = BOTTOM + 6 + age * age * 18;
			on.dot(x, y, 0x7BE35A, 1 - age * .7);
			on.dot(x, y - 1, 0xC6FFA0, 1 - age * .7);
		});
	}

	/** The bulge in the jelly does the work, see {@link #body}; drops spatter from it. */
	@Override
	int surge(Sheet on, double a, Moment s, double mark) {
		Sparks.toss(on, this, 26, a, s.seed + 7, LEFT, RIGHT, 26, 62);
		return 0;
	}
}
