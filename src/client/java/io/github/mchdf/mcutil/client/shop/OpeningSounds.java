package io.github.mchdf.mcutil.client.shop;

import io.github.mchdf.mcutil.client.gui.Hud;
import io.github.mchdf.mcutil.client.sound.Clip;
import io.github.mchdf.mcutil.client.sound.Sounds;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * What the {@link Opening} sounds like. Under the wood, the flames and the coins lies a little tune in C: a step higher with
 * everything that lands on the counter, and home again on the last chord. Whoever skips the opening hears only that chord.
 */
final class OpeningSounds {
	private static final double CHORD = 1.72;
	private static final double STRUM = .022;
	/** The note for each thing that lands. */
	private static final int[] TUNE = {60, 62, 64, 67, 69, 72, 74};
	/** How the die rolls out. */
	private static final double[] ROLL = {0, .055, .10, .135};
	private static final double LEFT = -.8;

	private record Cue(double at, Runnable play) {
	}

	private final List<Cue> cues = new ArrayList<>();
	private double heard = -1;
	private double before;

	OpeningSounds(ShopWindow window) {
		at(.05, 0, Clip.SHUTTER, .45, 1);
		at(.09, 0, Clip.SAIL, .30, 1.5);
		at(Opening.AWNING + .02, 0, Clip.CLOTH, .7, .8);
		at(.26, 0, Clip.WOOD, .55, .7);
		chord(.293, .30, 36, 60, 64, 67);
		for (int lamp = 0; lamp < 2; lamp++) {
			double side = lamp == 0 ? LEFT : -LEFT;
			at(Opening.LAMPS[lamp], side, Clip.IGNITE, .30, 1.1 + lamp * .15);
			at(Opening.LAMPS[lamp] + .01, side, Clip.LANTERN, .35, 1.3);
			at(Opening.LAMPS[lamp], side, Clip.FLAME, .08, 1.6);
			note(Opening.LAMPS[lamp] + .02, side, Clip.GLOCKENSPIEL, .16, 91 + lamp * 5);
		}
		at(Opening.MERCHANT, 0, Clip.POP, .40, .7);
		at(Opening.MERCHANT, 0, Clip.SAIL, .16, 1.9);
		at(Opening.PURSE + .02, .7, Clip.CHAIN, .35, 1.5);
		at(.62, 0, Clip.VOICE_YES, .45, 1);
		at(.66, .7, Clip.COINS, .45, 1.6);
		chord(.69, .28, 35, 59, 62, 67);
		for (int place = 0; place < Places.COUNT; place++) {
			if (window.stocked(place)) {
				toss(place, (Places.x(place) - 240) / 240.);
			}
		}
		at(Opening.landing(0), 0, Clip.BASS, .35, Clip.BASS.pitch(41));
		at(Opening.landing(4), 0, Clip.BASS, .35, Clip.BASS.pitch(43));
		if (window.sale()) {
			at(Opening.STAMP + .02, -.2, Clip.STAMP, .22, .9);
			at(Opening.STAMP + .03, -.2, Clip.WOOD, .50, .6);
		}
		chord(CHORD, .38, 36, 60, 64, 67, 72, 76);
		note(CHORD, 0, Clip.VIBRAPHONE, .16, 67);
		note(CHORD + .05, LEFT, Clip.GLOCKENSPIEL, .13, 84);
		note(CHORD + .11, -LEFT, Clip.GLOCKENSPIEL, .13, 91);
		cues.sort(Comparator.comparingDouble(Cue::at));
	}

	private void toss(int place, double side) {
		at(Opening.GOODS + place * Opening.GAP, side, Clip.POP, .12, 1.1 + place * .09);
		double landing = Opening.landing(place);
		at(landing + .02, side, Clip.TICK, .05, 2);
		if (place == Places.REROLL) {
			for (int i = 0; i < ROLL.length; i++) {
				at(landing + ROLL[i], side, Clip.DICE, .40 - i * .09, 1.3 + i * .12);
			}
			return;
		}
		at(landing - .01, side, Clip.PUT, .55, 1 + place * .05);
		note(landing, side, Clip.HARP, .34, TUNE[place]);
		note(landing, side, Clip.XYLOPHONE, .26, TUNE[place] + 24);
	}

	private void at(double time, double side, Clip clip, double volume, double pitch) {
		cues.add(new Cue(time, () -> Sounds.window(side, clip, volume, pitch)));
	}

	private void note(double time, double side, Clip clip, double volume, int note) {
		at(time, side, clip, volume, clip.pitch(note));
	}

	private void chord(double time, double volume, int bass, int... notes) {
		note(time, 0, Clip.BASS, volume * 1.4, bass);
		for (int i = 0; i < notes.length; i++) {
			note(time + i * STRUM, (i - (notes.length - 1) / 2.) * .25, Clip.HARP, volume, notes[i]);
		}
	}

	/** Plays on to this moment of the opening, or on from the last chord once everything is there. */
	void step(double opened) {
		double now = Hud.now();
		boolean missed = opened == Opening.DONE && heard < CHORD;
		double time = missed ? CHORD : opened == Opening.DONE ? heard + now - before : opened;
		if (heard < 0 && missed) {
			// Without the opening he still says hello.
			Sounds.window(0, Clip.VOICE_YES, .45, 1);
		}
		for (Cue cue : cues) {
			if (cue.at > heard && cue.at <= time && (missed ? cue.at >= CHORD : time - cue.at < Sounds.LATE)) {
				cue.play.run();
			}
		}
		heard = time;
		before = now;
	}
}
