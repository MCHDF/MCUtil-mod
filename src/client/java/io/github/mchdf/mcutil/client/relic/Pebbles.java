package io.github.mchdf.mcutil.client.relic;

import static io.github.mchdf.mcutil.client.fx.Maths.TAU;
import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.rnd;

import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Ground;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Shape;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;

/** Small stones that come loose from the floor, fall wherever the mobs fall, drop back with them and crumble away. */
final class Pebbles {
	private static final int MANY = 34;
	private static final Shape STONE = Plumb.painted(Shape.box(0, 0, -.5, -.5, -.5, 1, 1, 1), 3, 3, 8, 8);
	/** Blocks a second, every second, that way and back to the floor. */
	private static final double PULL = 25;
	private static final double WEIGHT = 22;
	/** They lie for so many seconds, and crumble in so many. */
	private static final double LYING = 1.1;
	private static final double CRUMBLING = .7;

	private final Hall hall;
	private final List<Stone> stones = new ArrayList<>();
	/** Seconds since nothing pulls at them any longer. */
	private double loose;

	private static final class Stone {
		private final double size = rnd(.07, .19);
		private final double heavy = rnd(.7, 1.15);
		private double turn = rnd(0, TAU);
		private double tilt = rnd(0, TAU);
		private double spin = rnd(-9, 9);
		private Vec3 at;
		private Vec3 speed = Vec3.ZERO;

		private Stone(Vec3 at) {
			this.at = at.add(0, size / 2, 0);
		}
	}

	/** Loose from the floor around this place, as far as nothing stands in between. */
	Pebbles(Vec3 floor, Hall hall) {
		this.hall = hall;
		Vec3 from = floor.add(0, .4, 0);
		for (int i = 0; i < MANY; i++) {
			double h = rnd(0, TAU);
			Vec3 way = new Vec3(Math.cos(h), 0, Math.sin(h));
			Vec3 at = add(from, way, Ground.free(from, way, rnd(1, 8)));
			stones.add(new Stone(new Vec3(at.x, Ground.below(at), at.z)));
		}
	}

	/** Moves them on, along {@code pull} or back down without one, and says whether they are still there. */
	boolean step(double dt, Vec3 pull) {
		loose = pull.equals(Vec3.ZERO) ? loose + dt : 0;
		for (Stone stone : stones) {
			stone.speed = loose > 0 ? stone.speed.add(0, -WEIGHT * dt, 0) : add(stone.speed, pull, PULL * stone.heavy * dt);
			Vec3 at = add(stone.at, stone.speed, dt);
			double low = stone.size / 2;
			Vec3 kept = new Vec3(Math.clamp(at.x, hall.low().x + low, hall.high().x - low), Math.clamp(at.y, hall.low().y + low, hall.high().y - low),
					Math.clamp(at.z, hall.low().z + low, hall.high().z - low));
			if (!kept.equals(at)) {
				stone.speed = new Vec3(bounce(stone.speed.x, kept.x != at.x), bounce(stone.speed.y, kept.y != at.y), bounce(stone.speed.z, kept.z != at.z));
				stone.spin *= .6;
			}
			stone.at = kept;
			stone.turn += stone.spin * dt;
			stone.tilt += stone.spin * .7 * dt;
		}
		return loose < LYING + CRUMBLING;
	}

	private static double bounce(double speed, boolean met) {
		return speed * (met ? -.28 : .72);
	}

	void draw(Draw d, double there) {
		double gone = Math.max(1 - there, Maths.ramp(loose, LYING, LYING + CRUMBLING));
		for (Stone stone : stones) {
			double lit = light(stone.at);
			Matrix4d m = new Matrix4d().translation(stone.at.x, stone.at.y, stone.at.z).rotateY(stone.turn).rotateX(stone.tilt).scale(stone.size);
			d.solid(ChainHook.STEEL_PICTURE, STONE, m, Light.rgb(lit, lit, lit), Light.NONE, gone);
		}
	}

	/** About as light as the blocks round there. */
	private static double light(Vec3 at) {
		Level level = Minecraft.getInstance().level;
		return level == null ? 0 : Maths.lerp(.10, .95, Math.pow(level.getMaxLocalRawBrightness(BlockPos.containing(at)) / 15.0, 1.6));
	}
}
