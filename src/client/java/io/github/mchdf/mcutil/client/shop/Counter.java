package io.github.mchdf.mcutil.client.shop;

import io.github.mchdf.mcutil.client.pixel.Colors;
import java.util.Arrays;
import org.jspecify.annotations.Nullable;

/** The goods on the cloth: how they fly in, stand, rise when they are picked, are handed over and come anew. */
final class Counter {
	private static final double LONG_AGO = -9;
	private static final double ITEM_SIZE = 1.95;
	private static final double CARD_SIZE = 1.7;
	private static final double DIE_SIZE = 2.15;
	private static final double DIE_TILT = -.5;
	private static final double DIE_TURN = .7;
	/** How things stand turned a little away while they are not picked. */
	private static final double AT_REST = -.32;
	/** Weapons shine from this tier on. */
	private static final int SHINING_TIER = 3;
	private static final double HANDED_OVER = .5;
	private static final double NEW_AFTER = .3;
	private static final double ROLLING = .7;
	private static final int SHADOW = 0x0A0306;

	private final Ware[] wares = new Ware[Places.COUNT];
	private final @Nullable Thing[] things = new Thing[Places.COUNT];
	private final Offer[] offers = new Offer[Places.COUNT];
	/** How far each thing has risen, 0 to 1. */
	private final double[] lift = new double[Places.COUNT];
	/** When a thing that was drawn anew appears. */
	private final double[] born = new double[Places.COUNT];
	private double rolled = LONG_AGO;

	private final Ware sold;
	private @Nullable Thing soldThing;
	private int soldPlace;
	private double soldAt = LONG_AGO;

	Counter(double scale) {
		for (int i = 0; i < wares.length; i++) {
			wares[i] = new Ware(scale);
		}
		sold = new Ware(scale);
		Arrays.fill(offers, Offer.NOTHING);
		Arrays.fill(born, LONG_AGO);
	}

	/** Takes over the motion of the counter before the window changed its size. */
	void continueFrom(Counter before) {
		System.arraycopy(before.things, 0, things, 0, things.length);
		System.arraycopy(before.offers, 0, offers, 0, offers.length);
		System.arraycopy(before.lift, 0, lift, 0, lift.length);
		System.arraycopy(before.born, 0, born, 0, born.length);
		rolled = before.rolled;
	}

	void put(int place, Offer offer, @Nullable Thing thing) {
		offers[place] = offer;
		things[place] = thing;
	}

	@Nullable Thing thing(int place) {
		return things[place];
	}

	/** A thing goes from its place to the merchant and then to the player. */
	void handOver(int place, double time) {
		soldThing = things[place];
		soldPlace = place;
		soldAt = time;
	}

	/** The die rolls, and these places get something new after it. */
	void renew(int[] places, double time) {
		rolled = time;
		for (int i = 0; i < places.length; i++) {
			born[places[i]] = time + NEW_AFTER + i * .09;
		}
	}

	void step(double delta, int picked, double opened, boolean calm) {
		for (int i = 0; i < lift.length; i++) {
			double goal = i == picked && opened > Opening.landing(i) + .1 ? 1 : 0;
			lift[i] += (goal - lift[i]) * (calm ? 1 : Math.min(1, delta * 12));
			if (Math.abs(goal - lift[i]) < .002) {
				lift[i] = goal;
			}
		}
	}

	void draw(Stage stage, Frame frame, double time, double opened, int silver, boolean calm) {
		for (int i = 0; i < wares.length; i++) {
			double sent = opened - Opening.GOODS - i * Opening.GAP;
			if (sent > 0) {
				shadow(stage, frame, i, size(i, time), Opening.part(sent, 0, Opening.FLIGHT));
			}
		}
		for (int i = 0; i < wares.length; i++) {
			if (things[i] != null && opened >= Opening.landing(i) && size(i, time) > 0) {
				stand(stage, frame, i, time, opened - Opening.landing(i), offers[i].cost() > silver, calm);
			}
		}
		for (int i = 0; i < wares.length; i++) {
			double sent = opened - Opening.GOODS - i * Opening.GAP;
			if (things[i] != null && sent > 0 && sent < Opening.FLIGHT) {
				fly(stage, frame, i, sent / Opening.FLIGHT);
			}
		}
		double u = (time - soldAt) / HANDED_OVER;
		if (soldThing != null && u >= 0 && u < 1) {
			handOver(stage, frame, soldThing, u);
		}
	}

	/** A new thing grows out of the smoke and goes a little beyond its size. */
	private double size(int place, double time) {
		double age = (time - born[place]) / .35;
		if (age < 0) {
			return 0;
		}
		double left = age - 1;
		return age >= 1 ? 1 : 1 + 2.7 * left * left * left + 1.7 * left * left;
	}

	private void shadow(Stage stage, Frame frame, int place, double size, double arrived) {
		int x = Places.x(place);
		if (offers[place].left() == 0) {
			disc(stage, frame, x, 9, 2, Colors.alpha(0xFF000000 | SHADOW, .28));
			return;
		}
		if (offers[place].left() < 0) {
			return;
		}
		double up = lift[place];
		if (up > .05) {
			disc(stage, frame, x, 20, 5, Colors.alpha(offers[place].color(), .16 * up));
			disc(stage, frame, x, 15, 4, Colors.alpha(offers[place].color(), .22 * up));
		}
		disc(stage, frame, x, Math.max(1, (int) Math.round((12 - 3 * up) * size * arrived)), 3, Colors.alpha(0xFF000000 | SHADOW, .5 * arrived * arrived));
	}

	private static void disc(Stage stage, Frame frame, int x, int rx, int ry, int color) {
		for (int y = -ry; y < ry; y++) {
			double row = (y + .5) / ry;
			int half = (int) Math.round(rx * Math.sqrt(1 - row * row));
			int left = frame.x(x - half);
			int top = frame.y(Places.BASE + y);
			stage.fill(left, top, frame.x(x + half) - left, frame.y(Places.BASE + y + 1) - top, color);
		}
	}

	private static double size(Thing thing) {
		return switch (thing.kind()) {
			case ITEM -> ITEM_SIZE;
			case CARD -> CARD_SIZE;
			case DIE -> DIE_SIZE;
		};
	}

	private void stand(Stage stage, Frame frame, int place, double time, double landed, boolean tooDear, boolean calm) {
		Thing thing = things[place];
		double up = lift[place];
		double sway = calm ? 0 : up;
		double rest = Math.min(1, landed / .24);
		double squash = 1 - .24 * Math.pow(1 - rest, 3);
		double y = Places.BASE - 1 - Math.sin(rest * Math.PI) * 4 - up * 7 - sway * Math.sin(time * 2.4) * 1.5;
		double dim = tooDear && up < .5 ? .62 : 1;
		if (thing.kind() == Thing.Kind.DIE) {
			double roll = (time - rolled) / ROLLING;
			boolean rolling = roll > 0 && roll < 1;
			double turn = rolling ? roll * Math.PI * 4 : 0;
			double hop = rolling ? Math.sin(roll * Math.PI) * 16 : 0;
			wares[place].paint(thing, new Ware.Hold(DIE_SIZE, squash, 11, DIE_TILT - turn, DIE_TURN + sway * Math.sin(time * 1.4) * .5 + turn * .5, 0, 0),
					new Surface.Light(1.1, dim, 0, 0));
			wares[place].draw(stage, frame, Places.x(place), y - hop);
			return;
		}
		double size = size(thing) * (1 + .12 * up) * size(place, time);
		wares[place].paint(thing, new Ware.Hold(size, squash, 0, 0, AT_REST * (1 - up) + sway * Math.sin(time * 1.5) * .62, 0, 0),
				light(offers[place], dim, (time * .42 + place * .37) % 2.1 - .2));
		wares[place].draw(stage, frame, Places.x(place), y);
	}

	/** The light of the tier passes over the weapon and stays away for a while. */
	private static Surface.Light light(Offer offer, double dim, double at) {
		boolean passing = offer.tier() >= SHINING_TIER && at < 1.14;
		return new Surface.Light(1.12, dim, passing ? offer.color() : 0, passing ? at : 0);
	}

	/** On its way from his hands to its place, turning over in the air. */
	private void fly(Stage stage, Frame frame, int place, double way) {
		Thing thing = things[place];
		int goal = Places.x(place);
		double x = Merchant.HANDS_X + (goal - Merchant.HANDS_X) * way;
		double y = Merchant.HANDS_Y + 10 + (Places.BASE - 12 - Merchant.HANDS_Y) * way * way - Math.sin(way * Math.PI) * 24;
		double size = size(thing) * (.45 + .55 * way);
		double left = 1 - way;
		wares[place].paint(thing, thing.kind() == Thing.Kind.DIE
				? new Ware.Hold(size, 1, 12, DIE_TILT - left * 9, DIE_TURN + left * 4, 0, 0)
				: new Ware.Hold(size, 1, 14, 0, AT_REST, left * (goal < Merchant.HANDS_X ? 5.5 : -5.5), .5),
				new Surface.Light(thing.kind() == Thing.Kind.DIE ? 1.1 : 1.2, 1, 0, 0));
		wares[place].draw(stage, frame, x, y);
	}

	private void handOver(Stage stage, Frame frame, Thing thing, double u) {
		double way = u * u;
		double from = Places.x(soldPlace);
		sold.paint(thing, new Ware.Hold(2 * (1 - way * .75), 1, 0, 0, u * 7, 0, .25), new Surface.Light(1.2, 1, 0, 0));
		sold.draw(stage, frame, from + (Merchant.HANDS_X - from) * way * .6, Places.BASE - 16 - Math.sin(u * Math.PI) * 26 + way * 30);
	}
}
