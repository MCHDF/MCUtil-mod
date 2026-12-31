package io.github.mchdf.mcutil.client.queen;

import static io.github.mchdf.mcutil.client.fx.Maths.rnd;

import io.github.mchdf.mcutil.client.sound.Clip;
import net.minecraft.world.phys.Vec3;

/** Small noises that come by the dozen: light that cuts lines into glass, blocks of stone that move, petals. */
final class Grains {
	private final Hall hall;
	private final Crowd cuts = new Crowd(.05, .13, this::playCut);
	private final Crowd stones = new Crowd(.12, .28, this::playStone);
	private final Crowd petals = new Crowd(.06, .15, this::playPetal);

	Grains(Hall hall) {
		this.hall = hall;
	}

	/** Light cuts a piece of a line into glass there. */
	void cut(Vec3 at, double strength) {
		cuts.add(at, strength);
	}

	/** A block of stone moves there, or strikes another one. */
	void stone(Vec3 at, double strength) {
		stones.add(at, strength);
	}

	/** A petal of glass brushes past there. */
	void petal(Vec3 at, double strength) {
		petals.add(at, strength);
	}

	void step(double dt) {
		cuts.step(dt);
		stones.step(dt);
		petals.step(dt);
	}

	void clear() {
		cuts.clear();
		stones.clear();
		petals.clear();
	}

	private void playCut(Vec3 at, double strength) {
		switch ((int) rnd(0, 5)) {
			case 0 -> hall.play(at, Clip.STRIP, strength * rnd(.5, .9), rnd(.7, 1.2));
			case 1 -> hall.play(at, Clip.CREAKING_FREEZE, strength * rnd(.7, 1), rnd(.8, 1.4));
			case 2 -> hall.play(at, Clip.CUT, strength * rnd(.3, .6), rnd(.7, 1)).fade(.4);
			case 3 -> hall.play(at, Clip.BRUSHING, strength, rnd(.8, 1.1));
			default -> hall.play(at, Clip.FREEZE, strength * rnd(.4, .7), rnd(.9, 1.4));
		}
	}

	private void playStone(Vec3 at, double strength) {
		switch ((int) rnd(0, 3)) {
			case 0 -> hall.play(at, Clip.BASALT, strength * rnd(.7, 1), rnd(.5, .7));
			case 1 -> hall.play(at, Clip.DRIPSTONE, strength * rnd(.7, 1), rnd(.5, .7));
			default -> hall.play(at, Clip.SPIKE, strength * rnd(.6, .9), rnd(.5, .7));
		}
	}

	private void playPetal(Vec3 at, double strength) {
		switch ((int) rnd(0, 3)) {
			case 0 -> hall.play(at, Clip.WEB, strength * rnd(.6, 1), rnd(.8, 1.2));
			case 1 -> hall.play(at, Clip.LEAF_LITTER, strength * rnd(.6, 1), rnd(1, 1.5));
			default -> hall.play(at, Clip.CREAKING_FREEZE, strength * rnd(.4, .8), rnd(1.3, 1.8));
		}
	}
}
