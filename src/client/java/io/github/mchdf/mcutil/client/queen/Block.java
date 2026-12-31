package io.github.mchdf.mcutil.client.queen;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.net.QueenActs.Act;
import java.nio.ByteBuffer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;

/** Writes the block {@code Queen} of {@code include/queen.glsl}, in the same order. */
final class Block {
	static final int SIZE = size();

	private Block() {
	}

	private static int size() {
		Std140SizeCalculator size = new Std140SizeCalculator().putMat4f();
		// Who looks, the ramp and the sun; the room; her; the floor; the white void; the last pass.
		int fours = 4 + 10 + 1 + 6 + 5 + 3 + 3 + 15 + 3 + 4 + 27 + 10 + 12 + 6 + 3 + 2;
		for (int i = 0; i < fours; i++) {
			size.putVec4();
		}
		return size.get();
	}

	/**
	 * @param clip from the room to the screen
	 * @param end z of what lies behind everything
	 */
	static void write(ByteBuffer to, Fight fight, Eyes eyes, Matrix4fc clip, double end) {
		Space s = fight.space;
		Queen q = fight.q;
		Floor f = fight.floor;
		Awake aw = fight.aw;
		Fight.Head head = fight.head();
		Std140Builder out = Std140Builder.intoBuffer(to);
		out.putMat4f(clip);
		put(out, eyes.at(), fight.t % 4096);
		put(out, eyes.right().scale(eyes.aspect() / eyes.focal()), aw.t % 4096);
		put(out, eyes.up().scale(1 / eyes.focal()), fight.calm ? 1 : 0);
		put(out, eyes.ahead(), end);
		for (Light c : Void.DEEP) {
			put(out, c, 0);
		}
		put(out, s.hole);

		put(out, s.grow);
		put(out, s.pulse);
		// From outside one's own eyes the edge of the field is not to be seen.
		put(out, s.far[0], eyes.first() ? s.far[1] : 0, s.far[2], s.far[3]);
		put(out, s.key);
		put(out, s.keyTurn[0], s.keyTurn[1], eyes.at().x, eyes.at().z);
		put(out, s.open, s.hall, s.seam, s.flash);

		Vec3 heart = q.heartP == null ? new Vec3(0, -99, 0) : q.heartP;
		put(out, heart, q.heart.u > 0 ? q.light * (1 + q.heart.bare * .9) : 0);
		put(out, q.band, .55, .30 * q.light, 0);
		put(out, Maths.lerp(2.2, 9.6, q.halo.charge) * head.r() / Blades.SIZE, q.halo.charge > 0 ? 1 : 0, 0, 0);
		put(out, q.head.open, q.head.gaze[0], q.head.gaze[1], q.head.narrow);
		put(out, q.head.charge, q.head.hurt, q.head.eclipse, q.head.beam);
		put(out, head.p(), Math.PI / 12 + q.wheel % Maths.TAU);
		put(out, eyes.right().scale(head.r()), .82);
		put(out, eyes.up().scale(head.r()), q.flash);

		put(out, head.p(), q.awake > .5 ? 1 : 0);
		put(out, f.gaze);
		put(out, q.x, q.z, 3.6 + q.spread, .62 * q.light * f.under);
		put(out, f.rings);
		put(out, f.marks);

		put(out, aw.mid, aw.r);
		put(out, aw.sky);
		put(out, head.p(), 0);
		put(out, f.base);
		put(out, f.star);
		put(out, f.rose);
		put(out, f.pit);
		put(out, f.fall);
		put(out, f.clock);

		for (Light c : Void.WHITE) {
			put(out, c, 0);
		}
		ramps(out);
		put(out, aw.lit, aw.dark, .55, aw.on ? 1 : 0);
		double disc = fight.act == Act.AWAKEN ? Maths.ramp(fight.a, 1.2, 1.9) * (1 - Maths.ramp(fight.a, 2.75, 3.0)) : q.hole;
		put(out, head.r() * .92, disc, aw.all, 0);
		boolean flip = aw.flip && !fight.calm;
		put(out, flip ? aw.shell[0] : 0, flip ? aw.shell[1] : 0, flip ? 1 : 0, flip ? .12 + .02 * aw.shell[1] : 1);
		put(out, Void.WHITE[9].times(aw.front * .8), 0);
		put(out, fight.room.towardX(), fight.room.towardZ(), s.warm, s.cold);
	}

	/** The steps of the two ramps: each has one more that leads on beyond its last colour. */
	private static void ramps(Std140Builder out) {
		int last = Void.DEEP.length - 1;
		double[] bright = new double[12];
		double[] steep = new double[12];
		for (int i = 0; i <= last; i++) {
			bright[i] = Void.bright(Void.DEEP[i]);
		}
		for (int i = 0; i < 12; i++) {
			Light c = i > last ? Light.NONE : Void.WHITE[i];
			if (i < last) {
				Light next = Void.WHITE[i + 1];
				put(out, next.r() - c.r(), next.g() - c.g(), next.b() - c.b(), 0);
				steep[i] = 1 / (bright[i + 1] - bright[i]);
			} else {
				put(out, c.times(.25), 0);
			}
		}
		steep[last] = 4 / bright[last];
		put(out, bright);
		put(out, steep);
	}

	private static void put(Std140Builder out, Vec3 v, double w) {
		put(out, v.x, v.y, v.z, w);
	}

	private static void put(Std140Builder out, Light c, double w) {
		put(out, c.r(), c.g(), c.b(), w);
	}

	private static void put(Std140Builder out, double[] fours) {
		for (int i = 0; i < fours.length; i += 4) {
			put(out, fours[i], fours[i + 1], fours[i + 2], fours[i + 3]);
		}
	}

	private static void put(Std140Builder out, double x, double y, double z, double w) {
		out.putVec4((float) x, (float) y, (float) z, (float) w);
	}
}
