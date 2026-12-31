package io.github.mchdf.mcutil.client.queen;

import static io.github.mchdf.mcutil.client.fx.Maths.rnd;

import io.github.mchdf.mcutil.client.sound.Clip;
import io.github.mchdf.mcutil.client.sound.Sounds;
import io.github.mchdf.mcutil.client.sound.Voice;
import io.github.mchdf.mcutil.net.QueenActs;
import io.github.mchdf.mcutil.net.QueenActs.Act;
import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;
import net.minecraft.world.phys.Vec3;

/**
 * What one hears of the fight: deep air, stone that moves far away, glass that settles and breaks, a pull inwards, and
 * silence; once she has awakened the same, but thin and sharp. Like all sounds of the mod these are noises put together from
 * the game's own recordings, never a tune, and what comes again and again comes neither in an even row nor twice the same.
 *
 * <p>What belongs to a moment of an act goes by the fight's clock, and what does not follow from it comes as a {@link Cue}.
 * What is over when it is told of is not played. How loud all of it is says {@link Hall}.
 */
public final class QueenSounds {
	/** Plays a clip out of the world, as {@link Sounds#at} does. */
	@FunctionalInterface
	public interface Speaker {
		Voice sound(Vec3 at, Clip clip, double volume, double pitch);
	}

	/** Something that has happened, {@code t} being how long everything had been moving then. */
	private record Happened(Cue cue, Vec3 at, double strength, double t) {
	}

	private final Fight fight;
	private final Hall hall;
	private final Air air;
	private final Grains grains;
	private final RoomSounds room;
	private final EntranceSounds entrance;
	private final CrystalSounds crystals;
	private final DressedSounds dressed;
	private final AwakeSounds awake;
	private final Crowd blows = new Crowd(.09, .17, this::playBlow);
	private final List<Happened> happened = new ArrayList<>();

	/** The act that is heard at the moment. */
	private Act act = Act.OPEN;
	private int count = -1;
	private boolean leaving;
	private boolean silent;
	/** Seconds until her open heart beats again. */
	private double beat;

	/** @param world where a place in the room is in the world */
	public QueenSounds(Fight fight, UnaryOperator<Vec3> world, Speaker speaker) {
		this.fight = fight;
		hall = new Hall(world, speaker);
		air = new Air(hall);
		grains = new Grains(hall);
		room = new RoomSounds(fight, hall, grains);
		entrance = new EntranceSounds(fight, hall, grains);
		crystals = new CrystalSounds(fight, hall);
		dressed = new DressedSounds(fight, hall, grains);
		awake = new AwakeSounds(fight, hall, grains);
	}

	/** To be called after every step of the fight. */
	public void step(double dt) {
		hall.step(dt, fight.eye);
		if (fight.act != act || fight.count != count) {
			act = fight.act;
			count = fight.count;
			hall.release();
		}
		silence();
		if (!silent) {
			// If the game has stood still for a moment, everything in it has happened at once.
			happened.stream().filter(one -> fight.t - one.t < Sounds.LATE).forEach(this::play);
		}
		happened.clear();
		if (leaving) {
			room.close(dt);
		} else {
			play(dt);
			beat(dt);
		}
		air.step(dt, fight.eye, breath(), act.awake() && (act != Act.AWAKEN || fight.a > AwakeSounds.HUSHED));
		grains.step(dt);
		blows.step(dt);
		crystals.step(dt);
		room.step();
		dressed.step();
		awake.step(dt);
	}

	private void play(double dt) {
		dressed.rings(dt);
		switch (act) {
			case OPEN -> room.open(dt);
			case WAKE -> entrance.wake();
			case DRESS -> entrance.dress(dt);
			case GREET -> entrance.greet(dt);
			case BELLS -> dressed.bells();
			case RING -> dressed.ring();
			case FOLD -> dressed.fold(dt);
			case GAZE -> dressed.gaze(dt);
			case HEART -> dressed.heart(dt);
			case AWAKEN -> awake.awaken(dt);
			case STAR -> awake.star(dt);
			case PETALS -> awake.petals(dt);
			case RAIN -> awake.rain();
			case HORIZON -> awake.horizon(dt);
			case HANDS -> awake.hands(dt);
			case SLEEP -> awake.sleep(dt);
		}
	}

	/** Something happens now that does not follow from the clock. The next step makes it heard. */
	public void cue(Cue cue, Vec3 at, double strength) {
		happened.add(new Happened(cue, at, strength, fight.t));
	}

	private void play(Happened one) {
		Vec3 at = one.at;
		double strength = one.strength;
		switch (one.cue) {
			case PLATE -> crystals.plate(at, strength);
			case CROWN, POST -> crystals.arrive(at, strength);
			case BREAK -> crystals.shatter(at, strength);
			case DROP -> crystals.drop(at);
			case STRIKE -> crystals.strike(at);
			case CRUMBLE -> crystals.crumble(at, strength);
			case BACK -> crystals.back(at);
			case HURT -> crystals.hurt(at, strength);
			case BOX -> dressed.burst(at, strength);
			case HEART -> blows.add(at, 1 / (1 + at.distanceTo(fight.eye)));
			case BLADE -> awake.blade(at, strength);
			case BEAT -> awake.drawBack(at, strength);
			case PETAL_BACK -> awake.petalBack(at);
			case PETAL -> awake.petalHit(at);
			case STAR -> awake.starStrikes(at);
		}
	}

	/** The fight is over: what belongs to it dies away, and the room is heard closing for as long as {@link Fight} lets it. */
	public void leave() {
		leaving = true;
		hall.release();
	}

	/** Lets everything die away, because nothing is left of the fight or whoever listens is no longer there. */
	public void end() {
		hall.end();
		air.stop();
	}

	/** Breaks off all that sounds when nothing is to be heard at all. */
	private void silence() {
		boolean now = !leaving && switch (act) {
			case AWAKEN -> fight.a >= AwakeSounds.HUSHED && fight.a < AwakeSounds.BREAKS_OUT;
			case HORIZON -> fight.a >= AwakeSounds.SWALLOWED && fight.a < QueenActs.BANG;
			case SLEEP -> fight.a >= AwakeSounds.GONE;
			default -> false;
		};
		if (now && !silent) {
			hall.silence();
			air.stop();
			grains.clear();
			crystals.clear();
			awake.clear();
			blows.clear();
		}
		silent = now;
	}

	/** How much of the air of the void there is. The room is still an ordinary one at first, and the void holds its breath before the sun is there. */
	private double breath() {
		if (silent || leaving) {
			return 0;
		}
		return switch (act) {
			case OPEN -> fight.a < 4 ? 0 : 1;
			case WAKE -> fight.a < 1 ? 0 : 1;
			case FOLD -> dressed.boxed() ? .25 : 1;
			case SLEEP -> fight.a < 3 ? 1 : 0;
			default -> 1;
		};
	}

	/** As long as her heart can be struck it is heard, so that one knows where it is and how long there is time. */
	private void beat(double dt) {
		if (!fight.open || fight.q.heartP == null) {
			beat = 0;
			return;
		}
		beat -= dt;
		if (beat <= 0) {
			beat = rnd(.82, .94);
			hall.play(fight.q.heartP, Clip.LUB, 1, .55);
		}
	}

	/** Blows on her open heart. All of the party may strike it at the same time. */
	private void playBlow(Vec3 at, double strength) {
		hall.play(at, Clip.HEART_HIT, .7, rnd(.85, 1.05));
		hall.play(at, Clip.SPIKE, .7, rnd(.7, .9));
		hall.play(at, Clip.PANE, .4, rnd(.9, 1.2));
	}
}
