package io.github.mchdf.mcutil.client.shop;

import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.gui.Hud;
import io.github.mchdf.mcutil.client.sound.Clip;
import io.github.mchdf.mcutil.client.sound.Sounds;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * What the {@link Opening} sounds like: a wooden stall is opened close by. A bolt, the awning, lanterns, the merchant with his
 * purse, and then every ware is set down with a sound of its own. Whoever skips the opening hears only his word and
 * {@link #READY}.
 */
final class OpeningSounds {
	/** His hand comes down on the counter and a few coins roll: everything is there. */
	private static final double READY = 1.84;
	/** How the die tumbles out after it has landed, and how loud. */
	private static final double[] TUMBLES = {0, .05, .125, .165, .24};
	private static final double[] TUMBLING = {.7, .45, .55, .6, .35};
	private static final double LEFT = -.8;
	/** Nothing lands quite on time, or a row of things would beat like a drum. */
	private static final double UNEVEN = .014;

	private record Cue(double at, Runnable play) {
	}

	private final List<Cue> cues = new ArrayList<>();
	private double heard = -1;
	private double before;

	OpeningSounds(ShopWindow window) {
		// The bolt,
		at(0, 0, Clip.IRON_TRAPDOOR, 1, .85);
		at(.06, 0, Clip.LOCK, .7, .8);
		// the awning and the counter, whose wood knocks when it has arrived,
		at(Opening.AWNING, 0, Clip.SAIL, .35, 1.3);
		at(Opening.COUNTER - .02, 0, Clip.CHEST, .14, .9);
		at(Opening.COUNTER - .03, 0, Clip.SHUTTER, .5, .85);
		// the lanterns, struck and hung up,
		for (int lamp = 0; lamp < 2; lamp++) {
			double side = lamp == 0 ? LEFT : -LEFT;
			at(Opening.LAMPS[lamp], side, Clip.IGNITE, .8, 1.1);
			at(Opening.LAMPS[lamp], side, Clip.FLAME, .12, 1.6);
			at(Opening.LAMPS[lamp] + .03 + lamp * .02, side, Clip.LANTERN, .5, 1.1);
		}
		// the merchant and his purse.
		at(Opening.MERCHANT, 0, Clip.LEATHER, .9, .9);
		at(.62, 0, Clip.VOICE_YES, .4, .95);
		at(Opening.PURSE + .08, .7, Clip.COINS, 1, 1.05);
		at(Opening.PURSE + .21, .7, Clip.COINS, .6, 1.2);
		at(Opening.GOODS, 0, Clip.CLOTH_EQUIP, .8, 1.1);
		at(Opening.GOODS + .19, 0, Clip.CLOTH_EQUIP, .6, 1);
		for (int place = 0; place < Places.COUNT; place++) {
			if (window.stocked(place)) {
				land(place, (Places.x(place) - 240) / 240., Opening.landing(place) + Maths.rnd(-UNEVEN, UNEVEN));
			}
		}
		// The price tags drop on their strings.
		at(Opening.landing(4) + .03, 0, Clip.LEAF_LITTER, .8, 1.3);
		if (window.sale()) {
			// The seal is pressed onto the price.
			at(Opening.STAMP + .04, -.2, Clip.PUT, 1, .7);
			at(Opening.STAMP + .03, -.2, Clip.WOOD, .45, .7);
		}
		at(READY, 0, Clip.WOOD, .65, .75);
		at(READY + .07, .15, Clip.COINS, .9, .95);
		cues.sort(Comparator.comparingDouble(Cue::at));
	}

	/** The plugin puts weapons on the first three places, then a potion, something to use up, armour, a card and the die. */
	private void land(int place, double side, double time) {
		switch (place) {
			case 0 -> {
				// A blade,
				at(time, side, Clip.SPAWNER, .4, 1.2);
				at(time, side, Clip.WOOD, .45, .9);
			}
			// a heavy head of iron,
			case 1 -> {
				at(time, side, Clip.HEAVY_CORE, .9, .8);
				at(time, side, Clip.WOOD, .6, .7);
			}
			// light wood with a string,
			case 2 -> {
				at(time, side, Clip.BAMBOO, 1, .9);
				at(time - .01, side, Clip.LEASH, .45, 1.3);
			}
			// glass with something in it,
			case 3 -> {
				at(time, side, Clip.BOTTLE, .9, 1.1);
				at(time, side, Clip.LANTERN, .35, 1.5);
			}
			// a pot,
			case 4 -> at(time, side, Clip.POT, 1, .8);
			// rings of iron that fall together before the weight of them arrives,
			case 5 -> {
				at(time - .08, side, Clip.CHAINMAIL, 1, .95);
				at(time, side, Clip.WOOD, .5, .65);
			}
			// pasteboard,
			case 6 -> at(time, side, Clip.PUT, .7, 1.3);
			// and a cube of bone.
			default -> {
				for (int i = 0; i < TUMBLES.length; i++) {
					at(time + TUMBLES[i] * Maths.rnd(.9, 1.1), side + i * .02, i < 2 ? Clip.BONE : Clip.BONE_STEP, TUMBLING[i], 1.2);
				}
			}
		}
	}

	/** Every opening is a little different: the pitch is only about this one. */
	private void at(double time, double side, Clip clip, double volume, double pitch) {
		double about = pitch * Maths.rnd(.94, 1.06);
		cues.add(new Cue(time, () -> Sounds.window(side, clip, volume, about)));
	}

	/** Plays on to this moment of the opening, or on from {@link #READY} once everything is there. */
	void step(double opened) {
		double now = Hud.now();
		boolean missed = opened == Opening.DONE && heard < READY;
		double time = missed ? READY : opened == Opening.DONE ? heard + now - before : opened;
		if (heard < 0 && missed) {
			// Without the opening he still says hello.
			Sounds.window(0, Clip.VOICE_YES, .4, .95);
		}
		for (Cue cue : cues) {
			if (cue.at > heard && cue.at <= time && (missed ? cue.at >= READY : time - cue.at < Sounds.LATE)) {
				cue.play.run();
			}
		}
		heard = time;
		before = now;
	}
}
