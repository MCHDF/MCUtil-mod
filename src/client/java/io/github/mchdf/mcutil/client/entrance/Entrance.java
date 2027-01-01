package io.github.mchdf.mcutil.client.entrance;

import io.github.mchdf.mcutil.client.Session;
import io.github.mchdf.mcutil.client.Settings;
import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Effect;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Limbs;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.fx.Stage;
import io.github.mchdf.mcutil.client.gui.Hud;
import io.github.mchdf.mcutil.client.sound.Clip;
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
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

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
	/** Lines let into the room, and walls that come apart; a scene that wants them makes them in {@link #terrain}. */
	@Nullable Inlay inlay;
	@Nullable Breach breach;
	/** Whether it is the boss's stronger form; its body may not be known yet when the scene begins. */
	boolean awakened;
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

	/** Gets it ready to be played from where it is by now, in as many seconds as the server gives it. */
	final void prepare(ClientLevel level, Place place, Wire.Entrance said) {
		this.level = level;
		this.place = place;
		bodies = said.bodies().stream().mapToInt(Integer::intValue).toArray();
		awakened = said.awakened();
		pace = length / Math.max(.5, said.seconds());
		t = before = said.age() * pace;
		began = Session.came() - said.age();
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

	/** What moves in the space behind the walls, in every picture from when they come apart; {@code t} and {@code there} as in {@link #build}. */
	void far(Stage stage, double t, double there) {
	}

	/** How many seconds before the end of the scene the boss's bar comes up. */
	double bar() {
		return 1.1;
	}

	/** What the boss does after its entrance, for one whose whole fight is told here. */
	void hear(Wire.BossAct said) {
	}

	void hear(Wire.BossFx said) {
	}

	/** The fight is over. Whoever has to put something away first says so, and then goes on until {@link #over}. */
	boolean leave() {
		return false;
	}

	boolean over() {
		return false;
	}

	/** It is broken off, because another boss comes or nobody is there any more who could see it. */
	void end() {
	}

	/** Once in every tick of the game, as long as its scene goes on. */
	void tick() {
	}

	/** Eight numbers for the shaders of this boss, such as how strongly its heart beats just now. */
	void cues(double[] cues, double t) {
	}

	/** A slab of wall or ceiling breaks loose: dust, crumbs and the sound of it. */
	void broke(Scene scene, Breach.Piece piece) {
		Vec3 at = place.at(piece.middle.x, piece.middle.y, piece.middle.z);
		scene.sound(at, piece.n < .5 ? Clip.ROCK : Clip.BASALT, Maths.rnd(.45, .65), Maths.rnd(.45, .6));
		if (piece.faces.size() > 9) {
			scene.sound(at, Clip.HEAVY_CORE, .35, Maths.rnd(.5, .6));
		}
		scene.shake(.12);
		for (Face face : piece.faces) {
			if (face.cell().other(12) < .5) {
				Vec3 spot = place.at(face.cell().x() + face.out().x * .7, face.cell().y() + face.out().y * .7, face.cell().z() + face.out().z * .7);
				crumbs(terrain.into(face.cell()), spot, 3, .4, 1.2, place.way(face.out().x, face.out().y, face.out().z));
			}
		}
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
		return glide(t, from, to);
	}

	/** The same at another moment. */
	static double glide(double t, double from, double to) {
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
		stand(scene, x, y, z, turn, 0);
	}

	/** The same, and leaning over towards the doorway by {@code lean} radians, about its feet and with whoever rides on it. */
	final void stand(Scene scene, double x, double y, double z, double turn, double lean) {
		if (t > length) {
			// It is the server's again.
			return;
		}
		put(place.at(x, 0, z), (float) (place.yaw - turn / Maths.RAD));
		Body mount = scene.body(boss());
		if (y == 0 && lean == 0 || mount == null) {
			return;
		}
		Vec3 side = place.way(1, 0, 0);
		Quaternionf over = new Quaternionf().rotationAxis((float) lean, (float) side.x, 0, (float) side.z);
		for (int id : bodies) {
			Body one = scene.body(id);
			if (one != null) {
				Vec3 middle = one.feet().subtract(mount.feet()).add(0, one.height() / 2, 0);
				Vector3f leant = over.transform(middle.toVector3f());
				scene.tumble(one, new Vec3(leant.x - middle.x, leant.y - middle.y + y, leant.z - middle.z), over, 1);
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
		if (t > length) {
			return;
		}
		scene.pose(id, state -> {
			state.walkAnimationPos = (float) (walked / STEP * Math.PI / .6662 / Math.max(.5, state.scale));
			state.walkAnimationSpeed = (float) stride;
			state.yRot = state.xRot = 0;
			// Inside a wall or the ground it would be black.
			state.lightCoords = LightCoordsUtil.max(state.lightCoords, LightCoordsUtil.getLightCoords(level, place.inside(state.x, state.y, state.z)));
			more.accept(state);
		}, limbs);
	}

	/** Bends somebody of human shape forward from the hips, the legs staying as they are; the game turns its models about the neck. */
	static void bend(Limbs limbs, double a) {
		limbs.turn("root", a, 0, 0).move("root", 0, 12 * (1 - Math.cos(a)), -12 * Math.sin(a));
		limbs.turn("right_leg", -a, 0, 0).turn("left_leg", -a, 0, 0);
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

	/** Lines, holes and what is to be seen through them. */
	final void stage(Stage stage, double there) {
		double t = time();
		double[] cues = new double[8];
		cues(cues, t);
		stage.room(place.left, place.back, place.rightWall, place.front, place.top);
		stage.moment(t, there, breach == null ? 0 : breach.open(t), Settings.calm(), cues);
		if (inlay != null) {
			inlay.draw(stage, this, breach, t);
		}
		if (breach != null) {
			breach.draw(stage, this, t, there);
			if (breach.open(t) > 0) {
				far(stage, t, there);
			}
		}
	}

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
		if (breach != null) {
			breach.broken(before, t).forEach(piece -> broke(scene, piece));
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
		return t < length + after && !over();
	}

	/** Whether the server has let the boss loose already. */
	private static boolean fighting() {
		Wire.Boss boss = Session.get(Wire.Boss.class);
		return boss != null && boss.id() != null && !"INTRO".equals(boss.state());
	}

	/** Puts the boss's picture to where the boss is. */
	void home() {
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
