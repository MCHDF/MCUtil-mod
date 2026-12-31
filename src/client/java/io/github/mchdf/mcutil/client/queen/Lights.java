package io.github.mchdf.mcutil.client.queen;

import static io.github.mchdf.mcutil.client.fx.Maths.TAU;
import static io.github.mchdf.mcutil.client.fx.Maths.UP;
import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.hash;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
import static io.github.mchdf.mcutil.client.fx.Maths.mix;

import io.github.mchdf.mcutil.client.fx.Light;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/**
 * The light in her room, anew for every picture. Here is that of the queen herself and of what she does until she awakens;
 * {@link SpaceLights} has that of the place, and {@link AwakeLights} what comes with the white void.
 */
final class Lights {
	/** Her gaze is drawn as so many rays; the first and the last are the brightest. */
	private static final int RAYS = 9;
	/** Only a gaze wider than this stands in the air; before that it is a line on the floor that warns. */
	private static final double GAZE_WARNS = .05;

	private final Fight fight;
	private final Queen q;
	private final Floor floor;
	private final Fight.Head head;
	private final Pen pen;
	private final Eyes eyes;

	private Lights(Fight fight, Pen pen) {
		this.fight = fight;
		q = fight.q;
		floor = fight.floor;
		head = fight.head();
		this.pen = pen;
		eyes = pen.eyes();
	}

	static void draw(Fight fight, Pen pen) {
		SpaceLights.draw(fight, pen);
		Lights lights = new Lights(fight, pen);
		lights.heart();
		lights.drawnIn();
		lights.rings();
		lights.gaze();
		lights.crack();
		AwakeLights.draw(fight, pen);
	}

	private void heart() {
		Queen.Heart heart = q.heart;
		if (heart.u <= 0 || heart.gone > .5 || q.heartP == null) {
			return;
		}
		if (heart.calm) {
			pen.glow(q.heartP, 1.4 + heart.hurt, Void.calm(.78, .6), .1);
		} else {
			pen.glow(q.heartP, .9 + heart.bare * .9 + heart.hurt, Void.C7.fade(.55 + heart.bare * .35), .1);
		}
	}

	/** Dust that falls into her eye, for it is still a black sun. */
	private void drawnIn() {
		if (q.head.sky >= .3 || fight.headless) {
			return;
		}
		double s = .045 * Math.sqrt(head.r() / Shape.EYE_R);
		for (int i = 0; i < 26; i++) {
			double u = (fight.t * (.25 + hash(i) * .25) + hash(i * 3)) % 1;
			double angle = hash(i * 7) * TAU + u * u * 5;
			double out = head.r() * lerp(3.4, 1.02, u);
			Vec3 p = add(add(head.p(), eyes.right(), Math.cos(angle) * out), eyes.up(), Math.sin(angle) * out * .9);
			pen.facing(p, s, (i % 3 == 0 ? Void.C8 : Void.C7).fade(Math.sin(u * Math.PI) * .9), Pen.MOTE, 1, .5, 0);
		}
	}

	/** The rings that run outwards over the floor: each a low wall of light, and a bright line in it. */
	private void rings() {
		for (int i = 0; i < floor.rings.length; i += 4) {
			double left = floor.rings[i + 3];
			if (left > 0) {
				List<Vec3> round = Pen.circle(new Vec3(floor.rings[i], .34, floor.rings[i + 1]), floor.rings[i + 2], 72);
				pen.ribbon(round, .34, Void.C7.fade(left * .9), Pen.ENERGY, 40, .6, i / 4 * 3, UP);
				pen.ribbon(round, .05, Void.C9.fade(left * 1.1), Pen.STREAK, 0, 0, 0, UP);
			}
		}
	}

	/** Her gaze as a blade of light in the air: rays from her eye down to the floor, and a wall on either side, so that one sees where it ends. */
	private void gaze() {
		double middle = floor.gaze[0];
		double wide = floor.gaze[1];
		double burns = floor.gaze[2];
		if (burns <= 0 || wide <= GAZE_WARNS) {
			return;
		}
		Vec3 eye = head.p();
		for (int i = 0; i < RAYS; i++) {
			double angle = middle + (i / (RAYS - 1.0) - .5) * 2 * wide * .96;
			Vec3 foot = new Vec3(eye.x + Math.sin(angle) * 17, .05, eye.z + Math.cos(angle) * 17);
			Light c = (i % 2 == 0 ? Void.C8 : Void.C7).fade(burns * (i == 0 || i == RAYS - 1 ? .55 : .30));
			pen.ribbon(List.of(eye, mix(eye, foot, .5), foot), u -> .10 + u * .55, u -> c, Pen.CURTAIN, 1, 0, i * 1.7, null);
		}
		Light c = Void.C7.fade(burns * .42);
		for (int side = -1; side < 2; side += 2) {
			double angle = middle + side * wide;
			List<Vec3> wall = new ArrayList<>();
			for (int i = 0; i <= 8; i++) {
				double u = i / 8.0;
				double far = 1 + u * 15;
				wall.add(new Vec3(eye.x + Math.sin(angle) * far, (eye.y * (1 - u) + .05) / 2, eye.z + Math.cos(angle) * far));
			}
			pen.ribbon(wall, u -> (eye.y * (1 - u) + .05) / 2, u -> c, Pen.BAND, 1, 0, 0, UP);
		}
	}

	/** The crack in the wall of the box that is towards her. It goes through the wall, so whoever stands outside sees it too. */
	private void crack() {
		Queen.Box box = q.box;
		if (box == null || box.crack <= 0) {
			return;
		}
		double wall = box.z - box.size / 2;
		double side = eyes.at().z < wall ? -1 : 1;
		List<Vec3> line = new ArrayList<>();
		for (int i = 0; i <= 9; i++) {
			line.add(new Vec3(box.x + (hash(i * 3.1) - .5) * .7, 1.62 + lerp(-1.5, 1.7, i / 9.0) * box.crack, wall + side * .02));
		}
		pen.ribbon(line, .05 + .02 * Math.sin(fight.t * 20), Void.C9.fade(box.crack), Pen.STREAK, 0, 0, 0, null);
		for (Vec3 p : line) {
			pen.glow(p.add(0, 0, side * .06), .42, Void.C8.fade(box.crack * .30), .05);
		}
	}
}
