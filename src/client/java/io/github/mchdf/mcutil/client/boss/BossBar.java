package io.github.mchdf.mcutil.client.boss;

import io.github.mchdf.mcutil.client.pixel.Image;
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
	/** A dead boss's bar stays for a moment and then falls apart. */
	private static final double DEATH_WAIT = 500;
	private static final double DEATH = 1500;
	/** A bar that goes without a death fades. */
	private static final double FADE = 300;

	private final Skin skin;
	private final Image face;
	private final Moment moment = new Moment();
	private Wire.Boss boss;
	private Words words;
	private Painter painter;
	private Pixels canvas;

	private double start;
	private double last;
	private double flow;
	/** The share of health as shown, as the server last said it, and as it still glows. */
	private double hp;
	private double target;
	private double ghost;
	private double hit = NEVER;
	private double broke = NEVER;
	private double raged = NEVER;
	private double stunned = NEVER;
	/** How long this stagger lasts in all. */
	private double stun;
	private double died = NOT_YET;
	private double left = NOT_YET;

	public BossBar(Wire.Boss boss, double now) {
		this.boss = boss;
		skin = Skins.of(boss.id());
		face = skin.face(boss.awakened()).image();
		words = Words.of(boss, skin.color);
		start = last = now;
		hp = target = ghost = health(boss);
		moment.bounds = bounds(boss);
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

	/** Takes in what the server says now. */
	public void show(Wire.Boss next, double now) {
		advance(now);
		Wire.Boss before = boss;
		boss = next;
		if (!"INTRO".equals(next.state())) {
			// Whatever it was waiting for, now it is needed.
			start = Math.min(start, now);
		}
		words = Words.of(next, skin.color);
		moment.bounds = bounds(next);
		if (dead(next)) {
			died = Math.min(died, now);
		} else if (next.phase() > before.phase()) {
			broke = now;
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
			hp = Math.min(hp, share);
			hit = now;
			moment.seed++;
			target = share;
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
		return now >= died + DEATH_WAIT + DEATH || now >= left + FADE;
	}

	double alpha(double now) {
		return Math.clamp(1 - (now - left) / FADE, 0, 1);
	}

	/** The words go in five steps before the bar falls apart. */
	public double wordsAlpha(double now) {
		return Math.min(alpha(now), 1 - Math.clamp(Math.floor((now - died - 300) / 100), 0, 5) / 5);
	}

	public Words words() {
		return words;
	}

	/** Pixels from the bar's left end to the outermost one of the face, which may lie in the margin. */
	int faceLeft() {
		return skin.headX - face.width() / 2 - 3;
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
			painter = new Painter(new Sheet(on), skin, face);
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
		s.gone = Math.clamp((now - died - DEATH_WAIT) / DEATH, 0, 1);
		s.enraged = boss.enraged();
		s.calm = calm;
		s.entered = now - start;
		s.hit = since(hit, now);
		s.broke = since(broke, now);
		s.raged = since(raged, now);
		s.stunned = since(stunned, now);
		painter.paint(flow, s);
	}
}
