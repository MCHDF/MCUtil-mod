package io.github.mchdf.mcutil.client.info;

import static io.github.mchdf.mcutil.client.info.Motion.hash;
import static io.github.mchdf.mcutil.client.info.Motion.lerp;
import static io.github.mchdf.mcutil.client.info.Motion.out;
import static io.github.mchdf.mcutil.client.info.Motion.span;
import static io.github.mchdf.mcutil.client.info.Motion.spring;

import io.github.mchdf.mcutil.client.pixel.Colors;
import io.github.mchdf.mcutil.client.pixel.Image;
import io.github.mchdf.mcutil.client.pixel.PixelFont;
import io.github.mchdf.mcutil.client.pixel.Pixels;
import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * The card in the upper part of the screen when a floor begins, when its boss is dead and when the run is done: the
 * name of the place on a torn band of ink and the floors of the run as a stair. A light hops down to the new floor,
 * and at the end the stair shrinks into its place under the map. An awakened run opens its eye first.
 *
 * <p>The drawing follows from the time alone. Across, everything counts from the middle of the screen; down, from
 * its top. With {@code calm} nothing moves: the card stands there and fades, only the light in the air stays.
 */
public final class FloorCard {
	/** The part of the screen {@link #paintPanel} needs, around the middle. */
	public static final int PANEL_WIDTH = 336;
	public static final int PANEL_TOP = 20;
	public static final int PANEL_HEIGHT = 190;
	/** What {@link #paintStair} needs around the first step. */
	public static final int STAIR_LEFT = 32;
	public static final int STAIR_TOP = 64;
	public static final int STAIR_WIDTH = 176;
	public static final int STAIR_HEIGHT = 112;

	private static final int BAND_TOP = 35;
	private static final int BAND_BOTTOM = 127;
	private static final int BAND_MIDDLE = (BAND_TOP + BAND_BOTTOM) / 2;
	private static final int BAND_REACH = 164;
	private static final int NAME_ROW = 66;
	private static final int STAIR_ROW = 92;

	private static final int STEP_WIDTH = 22;
	private static final int STEP_DROP = 3;
	private static final int STEP_BASE = 5;

	private static final int BAND = 0xFF12080C;
	private static final int PALE = 0xFFFFF6DC;
	private static final int EMBER = 0xFFE8973A;
	private static final int LIT = 0xFFE8A73A;
	private static final int LIT_EDGE = 0xFFFFF1C2;
	private static final int AHEAD = 0xFF382A30;
	private static final int AHEAD_EDGE = 0xFF5C484E;
	private static final int WHITE = 0xFFFFFFFF;

	private static final String FLAME = "..o.. ..o.. .oyo. .oyo. oywyo oywyo .oyo.";
	private static final Map<Character, Integer> FLAME_COLORS = Map.of('o', 0xFFFF9A3C, 'y', Colors.GOLD, 'w', PALE);
	private static final int[][] CHECK = {{-3, 1}, {-2, 2}, {-1, 3}, {0, 2}, {1, 1}, {2, 0}, {3, -1}};

	private enum Kind { FLOOR, CLEAR, RUN }

	/** A letter with its edge as a picture; {@code width} moves the pen. A blank has no picture. */
	private record Letter(Image picture, int width) {
		/** The edge's width, and where the middle of the letters lies in the picture. */
		private static final int EDGE = 2;
		private static final int MIDDLE = 19;
	}

	private final Wire.Card card;
	private final Kind kind;
	private final boolean calm;
	/** The zone's colour, and that of the zone the party comes from. */
	private final int hue;
	private final boolean newGround;
	/** Seconds the eye takes before the rest begins, and when all of it begins to go away. */
	private final double lead;
	private final double end;
	private final List<Letter> name;
	private final List<Letter> oldName;
	private final Image depth;
	private final Image oldDepth;
	private final int nameWidth;
	private final List<Speck> motes = new ArrayList<>();
	private final List<Speck> sparks = new ArrayList<>();

	/** {@code lastDepth} is the depth the party comes from, 0 if this is their first floor. */
	public FloorCard(Wire.Card card, int lastDepth, boolean calm) {
		this.card = card;
		this.calm = calm;
		kind = card.kind().equals("clear") ? Kind.CLEAR : card.kind().equals("run") ? Kind.RUN : Kind.FLOOR;
		hue = Colors.zone(card.depth());
		int oldHue = kind == Kind.FLOOR && lastDepth > 0 ? Colors.zone(lastDepth) : hue;
		newGround = kind == Kind.FLOOR && (hue != oldHue || card.awakened());
		lead = card.awakened() && !calm ? 1.15 : 0;
		end = lead + (card.awakened() ? 2.75 : kind == Kind.FLOOR ? 2.35 : 2.7);
		String text = switch (kind) {
			case FLOOR -> Colors.zoneName(card.depth());
			case CLEAR -> card.floor() + "층 클리어";
			case RUN -> card.run() + "회차 클리어!";
		};
		name = letters(text, kind == Kind.FLOOR ? hue : kind == Kind.CLEAR ? Colors.TEXT : Colors.GOLD);
		oldName = hue == oldHue ? null : letters(text, oldHue);
		int width = name.stream().mapToInt(Letter::width).sum();
		if (kind == Kind.FLOOR) {
			depth = depth(card.depth());
			oldDepth = lastDepth > 0 && lastDepth < card.depth() ? depth(lastDepth) : depth;
			width += 10 + depth.width() - 2;
		} else {
			depth = oldDepth = null;
		}
		nameWidth = width;
		light();
	}

	private static List<Letter> letters(String text, int color) {
		List<Letter> letters = new ArrayList<>();
		for (String letter : text.split("")) {
			if (letter.equals(" ")) {
				letters.add(new Letter(null, 8));
				continue;
			}
			int width = PixelFont.BOLD.width(letter) * 2;
			Pixels on = new Pixels(width + Letter.EDGE * 2, 40);
			int x = Letter.EDGE;
			int y = Letter.MIDDLE + 9;
			for (int dx = -2; dx <= 2; dx += 2) {
				for (int dy = -2; dy <= 4; dy += 2) {
					on.text(PixelFont.BOLD, letter, x + dx, y + dy, 2, Colors.INK);
				}
			}
			on.text(PixelFont.BOLD, letter, x, y + 2, 2, Colors.mix(Colors.INK, color, .5));
			on.text(PixelFont.BOLD, letter, x, y, 2, color);
			letters.add(new Letter(new Image(on.width, on.height, on.argb), width));
		}
		return letters;
	}

	private static Image depth(int depth) {
		String text = "D" + depth;
		Pixels on = new Pixels(PixelFont.BOLD.width(text) + 2, 18);
		for (int dx = -1; dx <= 1; dx++) {
			for (int dy = -1; dy <= 2; dy++) {
				on.text(PixelFont.BOLD, text, 1 + dx, 13 + dy, Colors.INK);
			}
		}
		on.text(PixelFont.BOLD, text, 1, 13, Colors.TEXT);
		return new Image(on.width, on.height, on.argb);
	}

	// ---- the light in the air -----------------------------------------------------------------------------

	private void light() {
		int here = card.floor() - 1;
		switch (kind) {
			case FLOOR -> {
				burst(lead + .95, here, 0, 12, hue, 34);
				air();
			}
			case CLEAR -> {
				burst(.7, here, -2, 14, Colors.GOLD, 40);
				embers(.5);
			}
			case RUN -> {
				for (int k = 0; k < card.floors(); k++) {
					burst(.6 + k * .11, k, 0, 9, Colors.GOLD, 32);
				}
				embers(.75);
			}
		}
	}

	private void burst(double at, int step, int above, int count, int color, double speed) {
		int x = stepX(step);
		for (int i = 0; i < count; i++) {
			double angle = (double) i / count * Math.TAU + hash(i + x);
			sparks.add(new Speck(at, .35 + hash(i * 3) * .25, x, stepY(step) + above, Math.cos(angle) * speed * (.6 + hash(i) * .6),
					Math.sin(angle) * speed * .7 - 8, 80, i % 2 == 0 ? PALE : color, 2, 2, true));
		}
	}

	/** Gold that rises from the name when something was won. */
	private void embers(double at) {
		int[] colors = {Colors.GOLD, PALE, EMBER};
		for (int i = 0; i < 26; i++) {
			int size = 1 + i % 2;
			motes.add(new Speck(at, 1 + hash(i + 7) * .8, (hash(i) - .5) * 190, NAME_ROW + (hash(i + 9) - .5) * 26, (hash(i + 3) - .5) * 26,
					-16 - hash(i + 5) * 26, 34, colors[i % 3], size, size, false));
		}
	}

	/** The air of the place: spores, drops, motes or embers, many where the zone is new and few otherwise. */
	private void air() {
		Random random = new Random(card.depth());
		int zone = Colors.zoneIndex(card.depth());
		boolean drops = zone == 1;
		int rate = newGround ? 60 : 16;
		for (double t = lead; t < end; t += 1.0 / rate) {
			int size = drops ? 1 : 1 + random.nextInt(2);
			motes.add(new Speck(t + random.nextDouble() / rate, 1 + random.nextDouble(), random.nextDouble() * 290 - 145,
					drops ? BAND_TOP + 4 : BAND_BOTTOM - 4, (random.nextDouble() - .5) * 10,
					drops ? 24 : -14 - random.nextDouble() * (zone == 3 ? 34 : 14), drops ? 60 : 0, random.nextInt(10) < 3 ? PALE : hue,
					size, drops ? 3 : size, false));
		}
	}

	// ---- when ---------------------------------------------------------------------------------------------

	/** Whether this is the card of a new floor, whose stair goes to its place under the map. */
	public boolean arrives() {
		return kind == Kind.FLOOR;
	}

	/** When the stair has arrived under the map and the lines there take over. */
	public double landing() {
		return end + (calm ? .22 : .5);
	}

	/** When nothing is left of the card. */
	public double length() {
		return end + (kind == Kind.FLOOR && !calm ? .5 : .26);
	}

	/** Seconds of the card's own play; it stands still at a moment when everything is there while {@code calm}. */
	private double play(double t) {
		return calm ? 1.6 : t - lead;
	}

	private double fade(double t) {
		return 1 - span(t, end, .22);
	}

	/** The lines above and below the name that this card has. */
	public List<CardLine> lines() {
		List<CardLine> lines = new ArrayList<>();
		if (kind == Kind.FLOOR) {
			String awakened = card.awakened() ? " · 각성의 회차" : "";
			lines.add(new CardLine(card.run() + "회차 · " + card.floor() + "/" + card.floors() + "층" + awakened, 45,
					card.awakened() ? Colors.RED : Colors.SOFT, .3));
		}
		if (card.sub() != null) {
			lines.add(new CardLine(card.sub(), 118, card.awakened() ? Colors.RED : Colors.TEXT, .8));
		}
		return lines;
	}

	/** How much there is to see of the line. */
	public double alpha(CardLine line, double t) {
		return span(play(t), line.from(), .22) * fade(t);
	}

	// ---- the edges of the screen --------------------------------------------------------------------------

	/** How strongly the colour of new ground stands at the edges of the screen: it breathes in once. */
	public double glow(double t) {
		return newGround ? span(t - lead, .1, .35) * (1 - span(t - lead, .9, 1.1)) : 0;
	}

	/** The colour at the edges, on a canvas of any size that is stretched over the screen. */
	public void paintGlow(Pixels on) {
		double middleX = on.width / 2.0;
		double middleY = on.height / 2.0;
		double corner = Math.hypot(middleX, middleY);
		for (int y = 0; y < on.height; y++) {
			for (int x = 0; x < on.width; x++) {
				double far = Math.hypot(x + .5 - middleX, y + .5 - middleY) / corner;
				on.dot(x, y, Colors.alpha(hue, .3 * span(far, .46, .58)));
			}
		}
	}

	// ---- the panel ----------------------------------------------------------------------------------------

	/** The band with its name, on a canvas of the size above whose middle is the middle of the screen. */
	public void paintPanel(Pixels on, double t) {
		on.translate(PANEL_WIDTH / 2, -PANEL_TOP);
		band(on, t);
		if (card.awakened() && !calm) {
			on.translate(0, BAND_MIDDLE);
			AwakenedEye.paint(on, t);
			on.translate(0, -BAND_MIDDLE);
		}
		for (Speck mote : motes) {
			mote.paint(on, t, fade(t));
		}
		name(on, t);
	}

	/** Ink, torn along its edges and dripping, thin towards the sides. */
	private void band(Pixels on, double t) {
		double shut = calm ? 1 : 1 - out(span(t, end + .02, .24));
		double strong = calm ? fade(t) : 1;
		double reach = BAND_REACH * (calm ? 1 : out(span(t, 0, .26)));
		double tall = (BAND_BOTTOM - BAND_TOP) / 2.0 * shut * (calm ? 1 : .35 + .65 * out(span(t, .08, .24)));
		if (tall <= 1) {
			return;
		}
		for (double at = -reach; at < reach; at += 4) {
			double far = Math.abs(at) / BAND_REACH;
			double solid = Math.min(1, (1 - far) * 2.1);
			int i = (int) Math.round((at + 240) / 4);
			int x = (int) Math.round(at);
			int up = (int) Math.round(tall - hash(i) * 2.2);
			int down = (int) Math.round(tall - hash(i + 77) * 2.2);
			double line = .9 * solid * solid * strong;
			on.alpha = .84 * solid * strong;
			on.fill(x, BAND_MIDDLE - up, 4, up + down, BAND);
			on.alpha = line;
			on.fill(x, BAND_MIDDLE - up, 4, 1, Colors.BONE);
			on.fill(x, BAND_MIDDLE + down - 1, 4, 1, Colors.BONE);
			if (hash(i + 31) > .8 && far < .7) {
				double run = calm ? 1 : out(span(t, .3 + hash(i) * .5, .9)) * shut;
				int drip = (int) Math.round((2 + hash(i + 12) * 6) * run);
				on.alpha = .84 * solid * strong;
				on.fill(x + 1, BAND_MIDDLE + down, 2, drip, BAND);
				on.alpha = line;
				on.fill(x + 1, BAND_MIDDLE + down - 1, 2, 1, BAND);
				if (drip > 1) {
					on.fill(x + 1, BAND_MIDDLE + down + drip - 1, 2, 1, Colors.BONE);
				}
			}
		}
		on.alpha = 1;
	}

	private void name(Pixels on, double t) {
		double u = play(t);
		double fade = fade(t);
		int x = Math.round(-nameWidth / 2f);
		for (int i = 0; i < name.size(); i++) {
			Letter letter = name.get(i);
			double fallen = span(u, .14 + i * .07, .26);
			if (letter.picture != null && fallen > 0) {
				int left = x - Letter.EDGE;
				int top = NAME_ROW - Letter.MIDDLE + (int) Math.round(-22 * (1 - spring(fallen, 2.2)));
				Image picture = letter.picture;
				on.alpha = Math.min(1, fallen * 3) * fade;
				// On new ground the old colour runs out of the letter from the top.
				double turned = oldName == null ? 1 : span(u, .62 + i * .06, .3);
				if (turned < 1) {
					on.image(oldName.get(i).picture, left, top);
				}
				int rows = (int) Math.round(picture.height() * turned);
				if (rows > 0) {
					on.image(picture, 0, 0, picture.width(), rows, left, top, picture.width(), rows);
				}
				on.alpha = fade;
				shine(on, picture, left, top, span(u, 1.15, .5));
			}
			x += letter.width;
		}
		if (depth != null) {
			depth(on, u, x + 10, fade);
		}
		on.alpha = 1;
	}

	/** One light passes over the letters after the last has landed. */
	private void shine(Pixels on, Image picture, int left, int top, double u) {
		if (calm || u <= 0 || u >= 1) {
			return;
		}
		int color = Colors.alpha(WHITE, .62);
		for (int y = 0; y < picture.height(); y++) {
			int from = (int) Math.round((-140 + 280 * u - left - y / 2 * 2 * .35) / 2) * 2;
			for (int x = Math.max(0, from); x < Math.min(picture.width(), from + 10); x++) {
				if (picture.at(x, y) >>> 24 != 0) {
					on.dot(left + x, top + y, color);
				}
			}
		}
	}

	/** The depth beside the name, rolling on from the old one like a counter. */
	private void depth(Pixels on, double u, int x, double fade) {
		on.alpha = span(u, .5, .2) * fade;
		int rolled = oldDepth == depth ? 18 : (int) Math.round(18 * out(span(u, .95, .22)));
		int middle = NAME_ROW + 4;
		on.save();
		on.clip(x - 4, middle - 10, 53, 19);
		if (rolled < 18) {
			on.image(oldDepth, x - 1, middle - 9 - rolled);
		}
		on.image(depth, x - 1, middle - 9 + 18 - rolled);
		on.restore();
	}

	// ---- the stair ----------------------------------------------------------------------------------------

	/** The middle of a step while the stair stands on the card. */
	private int stepX(int k) {
		return -card.floors() * STEP_WIDTH / 2 + k * STEP_WIDTH + STEP_WIDTH / 2;
	}

	private static int stepY(int k) {
		return STAIR_ROW + k * STEP_DROP;
	}

	/** How far the stair is on its way under the map, evenly in time. */
	private double flight(double t) {
		return kind == Kind.FLOOR && !calm ? span(t, end, .5) : 0;
	}

	private static double smooth(double u) {
		return u * u * (3 - 2 * u);
	}

	/** Where the first step is at {@code t} when its place under the map is at {@code targetX}. */
	public double stairX(double t, double targetX) {
		return lerp(-card.floors() * STEP_WIDTH / 2.0, targetX, smooth(flight(t)));
	}

	public double stairY(double t, double targetY) {
		double flight = flight(t);
		return lerp(STAIR_ROW, targetY, smooth(flight)) - Math.sin(flight * Math.PI) * 12;
	}

	/** The stair, its light and what bursts from its steps. {@code targetX}, {@code targetY}: see {@link #stairX}. */
	public void paintStair(Pixels on, double t, double targetX, double targetY) {
		double u = play(t);
		double fade = fade(t);
		double flight = flight(t);
		double show = span(u, .38, .22);
		boolean flies = kind == Kind.FLOOR && !calm;
		if (show > 0 && flight < 1) {
			double e = smooth(flight);
			double x = stairX(t, targetX);
			double y = stairY(t, targetY) + Math.round(4 * (1 - out(show)));
			double width = lerp(STEP_WIDTH, Steps.WIDTH, e);
			double drop = lerp(STEP_DROP, Steps.DROP, e);
			on.alpha = flies ? show : show * fade;
			steps(on, u, x, y, width, drop, lerp(STEP_BASE, Steps.BASE, e));
			if (kind == Kind.FLOOR) {
				if (show > .5) {
					flame(on, t, u, x, y, width, drop, flight, flies ? 1 : fade);
				}
			} else {
				for (int k = kind == Kind.RUN ? 0 : card.floor() - 1; k < (kind == Kind.RUN ? card.floors() : card.floor()); k++) {
					check(on, spring(span(u, kind == Kind.RUN ? .6 + k * .11 : .7, .2), 2.4), k, fade);
				}
			}
		}
		for (Speck spark : sparks) {
			spark.paint(on, t, fade);
		}
		on.alpha = 1;
	}

	private void steps(Pixels on, double u, double x, double y, double width, double drop, double base) {
		int count = card.floors();
		int bottom = (int) Math.round(y + (count - 1) * drop + base);
		for (int k = 0; k < count; k++) {
			int left = (int) Math.round(x + k * width);
			int top = (int) Math.round(y + k * drop);
			on.fill(left - 1, top - 1, (int) Math.round(x + (k + 1) * width) - left + 2, bottom - top + 2, Colors.INK);
		}
		for (int k = 0; k < count; k++) {
			int left = (int) Math.round(x + k * width);
			int top = (int) Math.round(y + k * drop);
			int wide = (int) Math.round(x + (k + 1) * width) - left - 1;
			int state = state(k, u);
			on.fill(left, top, wide, bottom - top, switch (state) {
				case 0 -> AHEAD;
				case 1 -> Steps.DONE;
				case 2 -> hue;
				case 3 -> LIT;
				default -> WHITE;
			});
			on.fill(left, top, wide, 1, switch (state) {
				case 0 -> AHEAD_EDGE;
				case 1 -> Steps.DONE_EDGE;
				case 3 -> LIT_EDGE;
				default -> WHITE;
			});
		}
	}

	/** How a step looks: 0 ahead, 1 behind the party, 2 theirs, 3 won, 4 the flash when the light lands on it. */
	private int state(int k, double u) {
		int here = card.floor() - 1;
		if (kind == Kind.RUN && u >= .6 + k * .11) {
			return 3;
		}
		if (k != here) {
			return k < here ? 1 : 0;
		}
		return switch (kind) {
			case RUN -> 1;
			case CLEAR -> u < .7 ? 2 : 3;
			case FLOOR -> u < .95 ? 0 : u < 1.03 ? 4 : 2;
		};
	}

	/** The small light that comes down from the step before, or falls onto the first one. */
	private void flame(Pixels on, double t, double u, double x, double y, double width, double drop, double flight, double fade) {
		int here = card.floor() - 1;
		double way = span(u, .62, .33);
		double step = here == 0 ? 0 : here - 1 + way;
		double hop = here == 0 ? (1 - way) * 34 : Math.sin(way * Math.PI) * 9;
		double fx = x + (step + .5) * width - .5;
		double fy = y + step * drop - 1 - hop;
		boolean small = flight > .55;
		on.alpha = fade * (small ? 1 - span(flight, .55, .4) : here == 0 ? Math.min(1, way * 6) : 1);
		if (!small) {
			on.glow(fx, fy - 4, 22, 22, 0x6BFFAA50, 1);
		}
		int flicker = Math.floorMod((int) Math.floor(t * 11), 3) - 1;
		int left = (int) Math.round(fx - 2);
		int top = (int) Math.round(fy - 7);
		on.save();
		on.clip(left - 1, top, 7, 2);
		on.art(FLAME, FLAME_COLORS, left + flicker, top);
		on.restore();
		on.save();
		on.clip(left, top + 2, 5, 5);
		on.art(FLAME, FLAME_COLORS, left, top);
		on.restore();
	}

	private void check(Pixels on, double grown, int step, double fade) {
		if (grown <= 0) {
			return;
		}
		int x = stepX(step);
		int y = stepY(step) - 8 - (int) Math.round(4 * (1 - grown));
		on.alpha = Math.min(1, grown) * fade;
		for (int[] at : CHECK) {
			on.fill(x + at[0] - 1, y + at[1] - 1, 3, 4, Colors.INK);
		}
		for (int[] at : CHECK) {
			on.fill(x + at[0], y + at[1], 1, 2, LIT_EDGE);
		}
	}
}
