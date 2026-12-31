package io.github.mchdf.mcutil.client.boss;

import io.github.mchdf.mcutil.client.pixel.Pixels;
import io.github.mchdf.mcutil.net.Wire;
import java.util.List;

/**
 * One boss's bar from its entrance to its end. The server says what is the case ({@link #show}); from the difference
 * to what it said before follows what just happened, and that plays out here on the clock of the screen. All times
 * are in milliseconds.
 */
public final class BossBar {
	/** The canvas a bar is painted on. Its first {@link #MARGIN} columns lie left of the bar, for wide heads. */
	public static final int WIDTH = Sheet.WIDTH;
	public static final int HEIGHT = Sheet.HEIGHT;
	public static final int MARGIN = Sheet.MARGIN;

	/** The time of what has not happened, for looking back at it and for waiting for it. */
	private static final double NEVER = Double.NEGATIVE_INFINITY;
	private static final double NOT_YET = Double.POSITIVE_INFINITY;
	/** How long the bar takes to unfold. */
	private static final double ENTRANCE = 900;
	/** Less lost health than this is nothing to see; it counts once more of it has piled up. */
	private static final double SCRATCH = .0005;
	/** How long lost health still glows before it drains away, and what share of the bar drains per millisecond. */
	private static final double GLOW = 420;
	private static final double DRAIN = .0007;
	/** How long a dead boss's bar takes to fall apart. */
	private static final double DEATH = 1500;
	/** A bar that goes without a death fades. */
	private static final double FADE = 300;
	/** The whole bar does not flash again so soon after it did, and it does for so long. */
	private static final double DAZZLE = 600;
	private static final double FLASH = 70;

	private final Look look;
	private final Moment moment = new Moment();
	private Wire.Boss boss;
	private Words words;
	private Look.Brush brush;
	private Pixels canvas;

	private double start;
	private double last;
	private double flow;
	/** The share of health as shown, as the server last said it, and as it still glows. */
	private double hp;
	private double target;
	private double ghost;
	private double hit = NEVER;
	private double flashed = NEVER;
	private double broke = NEVER;
	private double woke = NEVER;
	private double raged = NEVER;
	private double stunned = NEVER;
	/** How long this stagger lasts in all. */
	private double stun;
	private double died = NOT_YET;
	private double left = NOT_YET;

	public BossBar(Wire.Boss boss, double now) {
		this.boss = boss;
		look = Skins.of(boss.id());
		start = last = now;
		hp = target = ghost = health(boss);
		moment.bounds = bounds(boss);
		moment.awake = awake(boss);
		words = look.words(boss, moment);
		if (boss.stunned() > 0) {
			stunned = now;
			stun = boss.stunned() * 1000;
		}
	}

	private static double health(Wire.Boss boss) {
		return boss.max() > 0 ? Math.clamp(boss.hp() / boss.max(), 0, 1) : 0;
	}

	private static double[] bounds(Wire.Boss boss) {
		List<Double> bounds = boss.bounds();
		return bounds == null ? new double[0] : bounds.stream().mapToDouble(Double::doubleValue).toArray();
	}

	/** Whether this is about the boss the bar is already for, and not the next one, which may be of the same kind. */
	boolean isFor(Wire.Boss next) {
		boolean begins = "INTRO".equals(next.state()) && !"INTRO".equals(boss.state());
		return next.id().equals(boss.id()) && !begins && (died == NOT_YET || dead(next)) && left == NOT_YET;
	}

	static boolean dead(Wire.Boss boss) {
		return "DYING".equals(boss.state()) || health(boss) <= 0;
	}

	/** Whether an awakened boss has come to the phase that only it has. */
	static boolean awake(Wire.Boss boss) {
		return boss.awakened() && boss.phase() >= boss.phases();
	}

	/** Takes in what the server says now. */
	public void show(Wire.Boss next, double now) {
		advance(now);
		Wire.Boss before = boss;
		boss = next;
		if (!"INTRO".equals(next.state())) {
			// Whatever it was waiting for, now it is needed.
			start = Math.min(start, now);
		}
		moment.bounds = bounds(next);
		if (dead(next)) {
			died = Math.min(died, now);
		} else if (next.phase() > before.phase()) {
			broke = now;
			if (awake(next) && !moment.awake) {
				moment.awake = true;
				moment.before = moment.stagger;
				woke = now;
			}
		}
		if (next.enraged() && !before.enraged()) {
			raged = now;
		}
		if (next.stunned() > 0 && before.stunned() <= 0) {
			stunned = now;
			stun = next.stunned() * 1000;
		}
		double share = dead(next) ? 0 : health(next);
		if (share < target - SCRATCH) {
			ghost = Math.max(ghost, hp);
			double from = Math.min(hp, share);
			moment.seed++;
			moment.hits.removeIf(old -> now - start - old.at() >= Moment.Hit.LASTS);
			moment.hits.add(new Moment.Hit(now - start, from * Sheet.SPAN, hp * Sheet.SPAN, moment.seed));
			hp = from;
			target = share;
			hit = now;
			if (now > flashed + DAZZLE) {
				flashed = now;
			}
		} else {
			target = Math.max(target, share);
		}
	}

	/** The boss is gone without having died, or the player is. */
	void leave(double now) {
		if (died == NOT_YET) {
			left = Math.min(left, now);
		}
	}

	/** Whether it has begun to unfold. */
	boolean begun(double now) {
		return now >= start;
	}

	/** Whether nothing is left to be seen. */
	public boolean over(double now) {
		return now >= died + look.barStays(moment.awake) + DEATH || now >= left + FADE;
	}

	double alpha(double now) {
		return Math.clamp(1 - (now - left) / FADE, 0, 1);
	}

	/** The words go in five steps before the bar falls apart. */
	public double wordsAlpha(double now) {
		return Math.min(alpha(now), 1 - Math.clamp(Math.floor((now - died - look.wordsStay(moment.awake)) / 100), 0, 5) / 5);
	}

	/** What is written around the bar as it was last painted. */
	public Words words() {
		return words;
	}

	/** Pixels from the bar's left end to the outermost one of the face, which may lie in the margin. */
	int faceLeft() {
		return look.faceLeft(boss.awakened());
	}

	private void advance(double now) {
		double passed = Math.clamp(now - last, 0, 200);
		last = now;
		flow += passed * (boss.stunned() > 0 ? .22 : boss.enraged() ? 1.9 : 1);
		if (target > hp) {
			hp = target - hp < .002 ? target : hp + (target - hp) * Math.min(1, passed / 220);
		}
		if (now > hit + GLOW) {
			ghost = Math.max(hp, ghost - passed * DRAIN);
		}
	}

	private static double since(double then, double now) {
		return Math.min(Moment.LONG_AGO, now - then);
	}

	/** Paints the bar as it looks now on a canvas of {@link #WIDTH} by {@link #HEIGHT}. */
	public void paint(Pixels on, double now, boolean calm) {
		if (on != canvas) {
			canvas = on;
			brush = look.brush(new Sheet(on), boss.awakened());
		}
		advance(now);
		double way = 1 - Math.clamp((now - start) / ENTRANCE, 0, 1);
		Moment s = moment;
		// Counted from the entrance: the clock itself may be large, and the skins multiply it.
		s.now = now - start;
		s.hp = hp * Sheet.SPAN;
		s.ghost = ghost * Sheet.SPAN;
		s.phase = boss.phase();
		s.shield = Math.max(0, boss.shield());
		s.groggy = boss.stunned() > 0;
		s.stagger = s.groggy ? Math.clamp(1 - (now - stunned) / stun, 0, 1) : boss.stagger();
		s.open = 1 - way * way * way;
		s.gone = Math.clamp((now - died - look.barStays(s.awake)) / DEATH, 0, 1);
		s.enraged = boss.enraged();
		s.calm = calm;
		s.entered = now - start;
		s.hit = since(hit, now);
		s.broke = since(broke, now);
		s.raged = since(raged, now);
		s.stunned = since(stunned, now);
		s.woke = since(woke, now);
		s.dead = died == NOT_YET ? -1 : now - died;
		s.flash = now < flashed + FLASH;
		brush.paint(flow, s);
		words = look.words(boss, s);
	}
}
