package io.github.mchdf.mcutil.client.queen;

import io.github.mchdf.mcutil.net.QueenActs;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/** The white void: how far it has come, and what of her new powers is in the air. */
final class Awake {
	/** A petal of hers in the air. */
	static final class Petal {
		final QueenActs.Petal is;
		double age;
		/** Struck back: from 0 to 1 on its way to her, from {@link #at}; less than 0 while it is not. */
		double back = -1;
		Vec3 at = Vec3.ZERO;
		Vec3 p = Vec3.ZERO;
		/** The way it flies. */
		Vec3 d = new Vec3(0, 0, 1);
		double fade = 1;
		boolean dead;

		Petal(QueenActs.Petal is, double age) {
			this.is = is;
			this.age = age;
		}
	}

	/** A star that comes down. */
	static final class Star {
		final int slot;
		final double x;
		final double z;
		final double seed;
		double left = QueenActs.STAR_FALLS;
		double age;

		Star(int slot, double x, double z, double seed) {
			this.slot = slot;
			this.x = x;
			this.z = z;
			this.seed = seed;
		}
	}

	/** Lines between the crystals that burn: which step, turned by. */
	static final class Burn {
		final int step;
		final double turn;
		double age;

		Burn(int step, double turn) {
			this.step = step;
			this.turn = turn;
		}
	}

	/** Whether there is anything of it. */
	boolean on;
	/** The seconds of the new sky and floor. */
	double t;
	/** The wave that turns the colours: where it comes from and how far it has run. */
	Vec3 mid = new Vec3(9.5, 7.6, -1.5);
	double r = -1;
	/** When the lights go out: how far from {@link #mid} there still is light, and how dark it is beyond. */
	double lit = 99;
	double dark;
	/** How bright the front of the wave is. */
	double front;
	/** How much of the new sky, how far it has turned, how strongly it is drawn in, how bright it beats. */
	final double[] sky = new double[4];
	double rate = .05;
	/** The diamond on the rim of the eclipse. */
	double bead;
	/** Seconds since she last struck; the blades are drawn back until .62 and thrust out then. */
	double sing = 9;
	/** How many petals drift by, and how much of the rain far behind the room there is. */
	double deco;
	double rain;
	/** While a wave runs, light and dark change places once between these two distances. */
	boolean flip;
	final double[] shell = new double[2];
	/** Whether the light goes out for her too. */
	double all;
	/** How far the far cubes have turned round the room. */
	double cubes;
	final List<Petal> petals = new ArrayList<>();
	final List<Star> stars = new ArrayList<>();
	final List<Burn> burns = new ArrayList<>();
	/** How far the great flower in the middle of the floor is open, and for how many seconds it has been turning. */
	double flower;
	double turned;
	/** Seconds since the black hole burst, or less than 0. */
	double blast = -1;
}
