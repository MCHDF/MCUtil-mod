package io.github.mchdf.mcutil.client.queen;

import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.rnd;

import io.github.mchdf.mcutil.client.sound.Clip;
import io.github.mchdf.mcutil.client.sound.Voice;
import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;
import net.minecraft.world.phys.Vec3;

/** All that sounds of the fight at the moment. It plays from places in the room, remembers what it has begun, and can end it. */
final class Hall {
	/** How loud all of the fight is. Above 1 only what is not at its loudest yet grows. */
	private static final double LOUD = 1;
	/** Whatever began so many seconds ago is over: no recording is longer, even played as slowly as can be. */
	private static final double LONGEST = 30;
	/** What is further away than so many blocks, as the black sun is, is heard from there. */
	private static final double FAR = 14;
	/** What is nearer than this would be heard in one ear alone. It comes from above or below instead, the more the nearer it is. */
	private static final double CLOSE = 2.5;
	/** Nothing is heard twice at quite the same pitch. */
	private static final double UNEVEN = .04;
	/** So many seconds what belongs to an act needs to die away when the act is over. */
	private static final double LEAVING = .5;

	private static final class Sounding {
		private final Voice voice;
		private final boolean held;
		private double age;

		private Sounding(Voice voice, boolean held) {
			this.voice = voice;
			this.held = held;
		}
	}

	private final UnaryOperator<Vec3> world;
	private final QueenSounds.Speaker speaker;
	private final List<Sounding> all = new ArrayList<>();
	private Vec3 ear = Vec3.ZERO;

	/** @param world where a place in the room is in the world */
	Hall(UnaryOperator<Vec3> world, QueenSounds.Speaker speaker) {
		this.world = world;
		this.speaker = speaker;
	}

	/** @param ear where whoever listens is */
	void step(double dt, Vec3 ear) {
		this.ear = ear;
		all.removeIf(one -> (one.age += dt) > LONGEST);
	}

	/** Plays a clip that is over soon by itself, {@code volume} from 0 to 1 and {@code pitch} from .5 to 2. */
	Voice play(Vec3 at, Clip clip, double volume, double pitch) {
		return start(at, clip, volume, pitch * rnd(1 - UNEVEN, 1 + UNEVEN), false);
	}

	/** Plays one that belongs to what she does at the moment, at just this pitch. It ends with the act at the latest. */
	Voice hold(Vec3 at, Clip clip, double volume, double pitch) {
		return start(at, clip, volume, pitch, true);
	}

	private Voice start(Vec3 at, Clip clip, double volume, double pitch, boolean held) {
		Voice voice = speaker.sound(place(at), clip, volume * LOUD, pitch);
		all.add(new Sounding(voice, held));
		return voice;
	}

	/** Moves one that is playing and makes it this loud. */
	void move(Voice voice, Vec3 at, double volume) {
		voice.move(place(at));
		voice.loud(volume * LOUD);
	}

	private Vec3 place(Vec3 at) {
		Vec3 way = at.subtract(ear);
		double far = way.length();
		if (far > FAR) {
			return world.apply(add(ear, way, FAR / far));
		}
		if (far < CLOSE) {
			double up = Math.sqrt(CLOSE * CLOSE - way.x * way.x - way.z * way.z);
			return world.apply(new Vec3(at.x, ear.y + Math.copySign(up, way.y), at.z));
		}
		return world.apply(at);
	}

	/** Lets go of what belongs to the act, because it is over. */
	void release() {
		all.stream().filter(one -> one.held).forEach(one -> one.voice.fade(LEAVING));
	}

	/** Nothing is to be heard any more from this very moment on. */
	void silence() {
		all.forEach(one -> one.voice.hush());
		all.clear();
	}

	/** Lets everything die away. */
	void end() {
		all.forEach(one -> one.voice.fade(LEAVING));
		all.clear();
	}
}
