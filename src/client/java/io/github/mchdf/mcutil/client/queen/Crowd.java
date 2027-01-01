package io.github.mchdf.mcutil.client.queen;

import static io.github.mchdf.mcutil.client.fx.Maths.rnd;

import java.util.function.ObjDoubleConsumer;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Many small sounds that would come close together. Only some of them are heard, the strongest first, and never in an even row. */
final class Crowd {
	private final double least;
	private final double most;
	private final ObjDoubleConsumer<Vec3> sound;
	private @Nullable Vec3 next;
	private double strength;
	private double wait;

	/**
	 * @param least so many seconds pass at least between two of them, and {@code most} at most
	 * @param sound plays one of them at a place, with this strength
	 */
	Crowd(double least, double most, ObjDoubleConsumer<Vec3> sound) {
		this.least = least;
		this.most = most;
		this.sound = sound;
	}

	/** One more happens there. */
	void add(Vec3 at, double strength) {
		if (next == null || strength > this.strength) {
			next = at;
			this.strength = strength;
		}
	}

	void step(double dt) {
		wait -= dt;
		if (next != null && wait <= 0) {
			sound.accept(next, strength);
			next = null;
			wait = rnd(least, most);
		}
	}

	/** What has not been heard yet no longer will be. */
	void clear() {
		next = null;
	}
}
