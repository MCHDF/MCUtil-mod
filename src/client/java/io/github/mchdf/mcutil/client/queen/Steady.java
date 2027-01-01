package io.github.mchdf.mcutil.client.queen;

import static io.github.mchdf.mcutil.client.fx.Maths.clamp;

import io.github.mchdf.mcutil.client.sound.Clip;
import io.github.mchdf.mcutil.client.sound.Voice;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/** A noise that goes on for as long as it is asked for: one piece after the other, each fading into the next. It can move. */
final class Steady {
	/** At their own pitch, so many seconds two pieces are heard together. */
	private static final double TOGETHER = .3;
	/** Seconds it takes to die away once nobody asks for it. */
	private static final double GOING = .15;
	/** The game does not even begin what is not to be heard at all. */
	private static final double FAINT = .001;

	private static final class Piece {
		private final Voice voice;
		private double age;

		private Piece(Voice voice) {
			this.voice = voice;
		}
	}

	private final Hall hall;
	private final Clip clip;
	private final double lasts;
	private final List<Piece> pieces = new ArrayList<>();
	private boolean asked;

	/** @param lasts so many seconds of the recording are even enough for it, at its own pitch */
	Steady(Hall hall, Clip clip, double lasts) {
		this.hall = hall;
		this.clip = clip;
		this.lasts = lasts;
	}

	/** To be called in every step in which it is to be heard. The pitch stays the same. */
	void sound(double dt, Vec3 at, double volume, double pitch) {
		asked = true;
		if (pieces.isEmpty() || pieces.getLast().age > (lasts - TOGETHER) / pitch) {
			pieces.add(new Piece(hall.hold(at, clip, FAINT, pitch)));
		}
		pieces.removeIf(piece -> {
			piece.age += dt;
			double left = lasts / pitch - piece.age;
			hall.move(piece.voice, at, left <= 0 ? 0 : Math.max(FAINT, volume * Math.sqrt(clamp(Math.min(piece.age, left) * pitch / TOGETHER))));
			return left <= 0;
		});
	}

	/** To be called at the end of every step. */
	void step() {
		if (!asked) {
			pieces.forEach(piece -> piece.voice.fade(GOING));
			pieces.clear();
		}
		asked = false;
	}
}
