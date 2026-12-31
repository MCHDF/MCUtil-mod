package io.github.mchdf.mcutil.client.entrance;

import io.github.mchdf.mcutil.client.Session;
import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Effect;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Limbs;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.gui.Hud;
import io.github.mchdf.mcutil.net.Wire;
import java.util.Arrays;
import java.util.function.Consumer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * How one boss makes its appearance: what the room turns into, and how the boss gets to where the fight begins. Everything is
 * told by {@link #t}, in seconds of the scene as it was written; if the server gives it more or less time it runs slower or
 * faster. Players walk about freely meanwhile, so a scene is to be seen from everywhere, and nothing in it may take hold of
 * the view.
 *
 * <p>The boss itself stands at the {@link Place}'s spot on the server all the while and cannot be hurt. Only its picture
 * is somewhere else, and has to be back at the end.
 */
abstract class Entrance implements Effect {
	private static final Quaternionf UPRIGHT = new Quaternionf();
	/** So many seconds the picture may lag behind the server before it jumps after it. */
	private static final double LAG = .3;
	/** From one footfall of somebody of ordinary size to the next, in blocks. */
	static final double STEP = 1.0;

	/** How many seconds the scene takes until the boss stands ready. */
	final double length;
	/** How long its light needs to burn out after that. */
	final double after;
	Place place;
	Terrain terrain;
	private int[] bodies;
	private ClientLevel level;
	private double pace;
	private double began;
	/** The time in the scene, and what it was in the step before. */
	double t;
	private double before;

	Entrance(double length, double after) {
		this.length = length;
		this.after = after;
	}

	/** Gets it ready to be played from {@code age} seconds on, out of {@code seconds} the server gives it. */
	final void prepare(ClientLevel level, Place place, int[] bodies, double age, double seconds) {
		this.level = level;
		this.place = place;
		this.bodies = bodies;
		pace = length / Math.max(.5, seconds);
		t = before = age * pace;
		began = Hud.now() - age;
		terrain = new Terrain(level, place);
		terrain();
		terrain.step(t, false);
	}

	// ---- what a boss's own scene says ----

	/** Says what the room turns into, with {@link Terrain#turn}. */
	abstract void terrain();

	/** Moves the scene and the boss on. Until {@link #length} it has to say in every step where the boss is and how it moves. */
	abstract void play(Scene scene, double dt);

	/** The light of the scene. */
	@Override
	public abstract void draw(Scene scene, Draw d, Post post);

	/**
	 * What is built up in the room. It stays for the whole fight: {@code t} goes on, and {@code there} falls from 1 to 0 when
	 * the room becomes itself again.
	 */
	void build(Things things, double t, double there) {
	}

	// ---- what it can use ----

	/** True in the one step in which this moment comes. */
	final boolean at(double moment) {
		return before < moment && t >= moment;
	}

	/** Between two moments. */
	final boolean during(double from, double to) {
		return t >= from && t < to;
	}

	/** How far between two moments it is, slow at both ends. */
	final double way(double from, double to) {
		return Maths.ease(Maths.ramp(t, from, to));
	}

	/** How far between two moments something is that sets itself going, keeps its pace and comes to a stop: for walking. */
	final double glide(double from, double to) {
		double soft = .16;
		double u = Maths.ramp(t, from, to);
		double v = 1 / (1 - soft);
		if (u < soft) {
			return u * u / (2 * soft) * v;
		}
		return u > 1 - soft ? 1 - (1 - u) * (1 - u) / (2 * soft) * v : (u - soft / 2) * v;
	}

	final int boss() {
		return bodies[0];
	}

	/**
	 * Puts the boss somewhere: on the floor at x and z, {@code y} above it or under it, turned by {@code turn} to the left out
	 * of the direction to the doorway, in radians.
	 */
	final void stand(Scene scene, double x, double y, double z, double turn) {
		put(place.at(x, 0, z), (float) (place.yaw - turn / Maths.RAD));
		if (y != 0) {
			for (int id : bodies) {
				Body one = scene.body(id);
				if (one != null) {
					scene.tumble(one, new Vec3(0, y, 0), UPRIGHT, 1);
				}
			}
		}
	}

	private void put(Vec3 at, float yaw) {
		for (int id : bodies) {
			if (level.getEntity(id) instanceof Entity entity) {
				if (entity.getVehicle() == null) {
					entity.setPos(at);
				}
				entity.setYRot(yaw);
				entity.setXRot(0);
				entity.setYHeadRot(yaw);
				entity.setYBodyRot(yaw);
				if (entity.getVehicle() != null) {
					entity.getVehicle().positionRider(entity);
				}
				entity.setOldPosAndRot();
				if (entity instanceof LivingEntity living) {
					living.yHeadRotO = living.yBodyRotO = yaw;
				}
			}
		}
	}

	/** Whoever came along with the boss: a rider, for one. */
	final int[] others() {
		return Arrays.copyOfRange(bodies, 1, bodies.length);
	}

	/** Not a trace of the boss, until the next step. */
	final void gone(Scene scene) {
		for (int id : bodies) {
			scene.hide(id);
		}
	}

	/** How the boss moves until the next step. {@code walked} is how far it has come in blocks, {@code stride} how far it steps out, 0 for standing. */
	final void move(Scene scene, double walked, double stride, Consumer<Limbs> limbs) {
		move(scene, walked, stride, state -> {
		}, limbs);
	}

	final void move(Scene scene, double walked, double stride, Consumer<LivingEntityRenderState> more, Consumer<Limbs> limbs) {
		move(scene, boss(), walked, stride, more, limbs);
	}

	/** The same for one of the {@link #others}. */
	final void move(Scene scene, int id, double walked, double stride, Consumer<LivingEntityRenderState> more, Consumer<Limbs> limbs) {
		scene.pose(id, state -> {
			state.walkAnimationPos = (float) (walked / STEP * Math.PI / .6662 / Math.max(.5, state.scale));
			state.walkAnimationSpeed = (float) stride;
			state.yRot = state.xRot = 0;
			// Inside a wall or the ground it would be black.
			state.lightCoords = LightCoordsUtil.max(state.lightCoords, LightCoordsUtil.getLightCoords(level, place.inside(state.x, state.y, state.z)));
			more.accept(state);
		}, limbs);
	}

	/**
	 * Lets one see the boss however dark the room is: a light before it that falls on nothing much but the boss, and its
	 * outline in the same colour.
	 */
	final void shine(Scene scene, Draw d, Light c, double lamp, double rim) {
		Body body = scene.body(boss());
		if (body == null || t >= length + after) {
			return;
		}
		if (lamp > 0) {
			d.lamp(body.feet().add(place.way(0, body.height() * .8, 1.9)), 3.6, c.times(lamp));
		}
		if (rim > 0) {
			d.aura(boss(), c.fade(rim), 0, .15);
		}
	}

	/** Crumbs of a block, flying {@code spread} blocks a second into all directions and {@code drift} on top of that. */
	final void crumbs(BlockState block, Vec3 at, int n, double around, double spread, Vec3 drift) {
		for (int i = 0; i < n; i++) {
			level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, block), at.x + Maths.rnd(-around, around), at.y + Maths.rnd(0, .2),
					at.z + Maths.rnd(-around, around), drift.x + Maths.rnd(-spread, spread), drift.y + Maths.rnd(0, spread), drift.z + Maths.rnd(-spread, spread));
		}
	}

	// ---- for Entrances ----

	@Override
	public final boolean step(Scene scene, double dt) {
		before = t;
		t += dt * pace;
		double late = (Hud.now() - began) * pace - t;
		if (late > LAG) {
			t += late;
		}
		if (t < length && fighting()) {
			t = length;
		}
		if (t < length) {
			play(scene, (t - before));
		} else if (before < length) {
			t = length;
			play(scene, (t - before));
			home();
		} else {
			play(scene, (t - before));
		}
		return t < length + after;
	}

	/** Whether the server has let the boss loose already. */
	private static boolean fighting() {
		Wire.Boss boss = Session.get(Wire.Boss.class);
		return boss != null && boss.id() != null && !"INTRO".equals(boss.state());
	}

	/** Puts the boss's picture to where the boss is. */
	final void home() {
		put(place.spot, place.yaw);
	}

	/** How much faster than the clock it is played. */
	final double pace() {
		return pace;
	}

	/** The scene's time also after it has ended, for what stays built up. */
	final double time() {
		return (Hud.now() - began) * pace;
	}

}
