package io.github.mchdf.mcutil.client.entrance;

import io.github.mchdf.mcutil.client.Settings;
import io.github.mchdf.mcutil.client.fx.Look;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Mesh;
import io.github.mchdf.mcutil.client.fx.Scenery;
import io.github.mchdf.mcutil.client.fx.Stage;
import io.github.mchdf.mcutil.client.fx.Voxels;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Util;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;
import org.jspecify.annotations.Nullable;

/**
 * Walls and ceiling that come apart and show a space that has been hidden behind them. The blocks of the world stay where they
 * are, unseen: nobody can walk out, no light changes, and there is nothing to put back. The lowest row of a wall always
 * stays, and so does what frames a doorway, so that one can see where the room ends.
 *
 * <p>Whoever is outside sees the room whole.
 */
final class Breach {
	/** How long the cracks around a slab glow before it goes. */
	private static final double CRACK = .7;
	private static final double WIDE = .075;
	/** How long the light of the room stays on what flies out of it. */
	private static final double INDOORS = 1.3;
	/** What the shaders call cracks, and the air in a hole. */
	private static final int SEAM = 10;
	private static final int PANE = 20;
	/** How near one has to be to see the air in a hole. */
	private static final double NEAR = 4.6;

	/** A slab of wall or ceiling that goes as a whole; places are counted as in {@link Place}. */
	static final class Piece {
		final List<Face> faces = new ArrayList<>();
		final int side;
		/** A number from 0 to 1 that is always the same for this slab. */
		final double n;
		Vec3 middle = Vec3.ZERO;
		/** Into the room; it goes the other way. */
		Vec3 out = Vec3.ZERO;
		/** When it breaks loose. */
		double when;
		/** Until then it keeps the light and the lines of the room, wherever it has moved; {@link #when} unless a scene says otherwise. */
		double until;
		/** No light in the cracks around it before it goes: nobody is to see it coming. */
		boolean quiet;
		private @Nullable CompletableFuture<Mesh> mesh;
		private Matrix4d home = new Matrix4d();

		private Piece(int side, double n) {
			this.side = side;
			this.n = n;
		}

		boolean ceiling() {
			return side == Face.CEILING;
		}

		/** Another number like {@code n}. */
		double other(int k) {
			double v = n * 7919.13 * (k + 1) + k * .618;
			return v - Math.floor(v);
		}
	}

	/** Where a slab is, as seen from its place in the wall. */
	static final class Pose {
		/** How far it has gone. */
		double x;
		double y;
		double z;
		/** How far it has turned about each axis through its middle, in radians. */
		double turnX;
		double turnY;
		double turnZ;
		double size;
		/** From 0 to 1: it falls to dust. */
		double gone;

		private void home() {
			x = y = z = turnX = turnY = turnZ = gone = 0;
			size = 1;
		}

		/** Goes along a direction. */
		void go(Vec3 way, double far) {
			x += way.x * far;
			y += way.y * far;
			z += way.z * far;
		}
	}

	/** Says where a slab is {@code u} seconds after it broke loose. */
	interface Flight {
		void fly(Piece piece, double u, Pose pose);
	}

	/** The line between two slabs, or between one and what stays. */
	private record Seam(Piece one, @Nullable Piece other, double[] at, Vec3 across, Vec3 out, double along) {
	}

	private final String boss;
	final Look look;
	private final Terrain terrain;
	private final Place place;
	final List<Piece> pieces = new ArrayList<>();
	private final Map<Face, Piece> owners = new HashMap<>();
	private final List<Seam> seams = new ArrayList<>();
	private final Pose pose = new Pose();
	private Flight flight = Breach::drift;
	private @Nullable Scenery scenery;
	private final Map<Long, Face> grid = new HashMap<>();
	private Map<Integer, Mesh> rims = Map.of();
	private @Nullable CompletableFuture<Map<Integer, Mesh>> rimming;
	/** How many slabs were gone when the rims were last built, and how often that was. */
	private int rimmed;
	private int built;

	Breach(String boss, Look look, Terrain terrain, Place place) {
		this.boss = boss;
		this.look = look;
		this.terrain = terrain;
		this.place = place;
	}

	/**
	 * Cuts walls and ceiling into slabs about {@code size} blocks wide, except where {@code stays}. {@code when} says for each
	 * slab when it goes, infinity for never. To be called after {@link Terrain#turn}, as they are made of what that says.
	 */
	void cut(double size, Predicate<Face> stays, ToDoubleFunction<Piece> when) {
		Set<BlockPos> frames = new HashSet<>();
		for (BlockPos door : terrain.doors()) {
			BlockPos.betweenClosed(door.offset(-1, -1, -1), door.offset(1, 1, 1)).forEach(pos -> frames.add(pos.immutable()));
		}
		Map<Long, Piece> bySeed = new HashMap<>();
		for (Face face : terrain.faces()) {
			if (face.side() == Face.FLOOR || face.wall() && face.cell().row() == 0 || frames.contains(face.cell().pos()) || stays.test(face)) {
				continue;
			}
			long nearest = 0;
			double best = Double.POSITIVE_INFINITY;
			int cu = (int) Math.floor(face.u() / size);
			int cv = (int) Math.floor(face.v() / size);
			for (int i = cu - 1; i <= cu + 1; i++) {
				for (int j = cv - 1; j <= cv + 1; j++) {
					double seed = i * 12.9 + j * 78.2 + face.side() * 37.7;
					double du = (i + .5 + (Maths.hash(seed) - .5) * .9) * size - face.u();
					double dv = (j + .5 + (Maths.hash(seed + 5.3) - .5) * .9) * size - face.v();
					double d = du * du + dv * dv;
					if (d < best) {
						best = d;
						nearest = (long) face.side() << 40 | (long) (i + 512) << 20 | j + 512;
					}
				}
			}
			long key = nearest;
			bySeed.computeIfAbsent(key, k -> new Piece(face.side(), Maths.hash(k % 100003 * .137 + face.side()))).faces.add(face);
		}
		for (Piece piece : bySeed.values()) {
			Vec3 sum = Vec3.ZERO;
			for (Face face : piece.faces) {
				sum = sum.add(face.middle());
			}
			piece.middle = sum.scale(1.0 / piece.faces.size());
			piece.out = piece.faces.getFirst().out();
			piece.when = piece.until = when.applyAsDouble(piece);
			if (piece.when < Double.POSITIVE_INFINITY) {
				pieces.add(piece);
				piece.faces.forEach(face -> owners.put(face, piece));
				build(piece);
			}
		}
		// In the same order for everybody, and as they go.
		pieces.sort((a, b) -> Double.compare(a.when, b.when));
		seams();
	}

	/** How the slabs move; without it they {@link #drift}. */
	void flight(Flight flight) {
		this.flight = flight;
	}

	/** Has the space behind the walls built, away from the game's own thread. */
	void scenery(Consumer<Scenery> work) {
		scenery = new Scenery(look, new Vec3(place.left, 0, place.back), new Vec3(place.rightWall, place.top, place.front), work);
	}

	void close() {
		if (scenery != null) {
			scenery.close();
			scenery = null;
		}
	}

	private void build(Piece piece) {
		BlockPos base = piece.faces.getFirst().cell().pos();
		Voxels voxels = new Voxels();
		for (Face face : piece.faces) {
			BlockPos at = face.cell().pos().subtract(base);
			BlockState block = terrain.into(face.cell());
			voxels.set(at.getX(), at.getY(), at.getZ(), block);
			// Uneven behind, as if torn out of something thicker.
			if (face.cell().other(11) < .5 && !terrain.lamp(face.cell())) {
				Direction out = face.cell().out();
				voxels.set(at.getX() - out.getStepX(), at.getY() - out.getStepY(), at.getZ() - out.getStepZ(), block);
			}
		}
		piece.home = place.turned().translate(base.getX() - place.spot.x, base.getY() - place.spot.y, base.getZ() - place.spot.z);
		piece.mesh = CompletableFuture.supplyAsync(voxels::mesh, Util.backgroundExecutor());
	}

	private void seams() {
		for (Face face : terrain.faces()) {
			grid.put(key(face.side(), face.u(), face.v()), face);
		}
		for (Face face : owners.keySet()) {
			Piece one = owners.get(face);
			for (int i = 0; i < 4; i++) {
				int du = i == 0 ? 1 : i == 1 ? -1 : 0;
				int dv = i == 2 ? 1 : i == 3 ? -1 : 0;
				Face next = grid.get(key(face.side(), face.u() + du, face.v() + dv));
				Piece other = next == null ? null : owners.get(next);
				// Between two slabs only once.
				if (next == null || other == one || other != null && du + dv < 0) {
					continue;
				}
				boolean flat = face.side() <= Face.CEILING;
				boolean sideways = face.side() == Face.LEFT || face.side() == Face.RIGHT;
				Vec3 u = sideways ? new Vec3(0, 0, 1) : new Vec3(1, 0, 0);
				Vec3 v = flat ? new Vec3(0, 0, 1) : new Vec3(0, 1, 0);
				Vec3 across = u.scale(du).add(v.scale(dv));
				Vec3 along = du != 0 ? v : u;
				Vec3 at = face.middle().add(face.out().scale(.5)).add(across.scale(.5));
				Vec3 a = at.subtract(along.scale(.5));
				Vec3 b = at.add(along.scale(.5));
				seams.add(new Seam(one, other, new double[] {a.x, a.y, a.z, b.x, b.y, b.z}, across, face.out(), du != 0 ? face.v() : face.u()));
			}
		}
	}

	private static long key(int side, double u, double v) {
		return (long) side << 40 | (long) (Math.floor(u) + 512) << 20 | (long) (Math.floor(v) + 512);
	}

	/** Whether this side of the room is a hole by now. */
	boolean open(Face face, double t) {
		Piece piece = owners.get(face);
		return piece != null && t >= piece.when;
	}

	/** How many slabs have gone; they are in the order in which they go. */
	int loose(double t) {
		int n = 0;
		while (n < pieces.size() && t >= pieces.get(n).when) {
			n++;
		}
		return n;
	}

	/** How much of what can go has gone. */
	double open(double t) {
		return pieces.isEmpty() ? 0 : loose(t) / (double) pieces.size();
	}

	/** The slabs that break loose between two moments. */
	Collection<Piece> broken(double before, double t) {
		return pieces.stream().filter(piece -> piece.when > before && piece.when <= t).toList();
	}

	/** Fills the stage for {@code owner}, {@code there} falling from 1 to 0 when everything flies back into its place. */
	void draw(Stage stage, Object owner, double t, double there) {
		stage.beyond(boss, scenery);
		Vec3 eye = stage.eye();
		boolean inside = eye.x > place.left && eye.x < place.rightWall && eye.z > place.back && eye.z < place.front && eye.y > 0 && eye.y < place.top;
		int loose = inside ? loose(t) : 0;
		rims(loose);
		if (stage.holesAnew(owner, loose * 10_000L + built) && loose > 0) {
			for (Piece piece : pieces.subList(0, loose)) {
				piece.faces.forEach(face -> stage.hole(face.at(), face.spot(), face.out(), PANE));
			}
			terrain.windows().forEach(door -> stage.hole(door.at(), door.spot(), door.out(), PANE));
			rim(stage);
		}
		if (!inside) {
			return;
		}
		double back = Maths.ease(there);
		double wild = Settings.calm() ? .35 : 1;
		for (Piece piece : pieces.subList(0, loose)) {
			double u = t - piece.when;
			for (Face face : piece.faces) {
				if (face.middle().distanceToSqr(eye) < NEAR * NEAR) {
					stage.glimmer(face.at(), face.spot(), face.out(), PANE, there, face.light());
				}
			}
			Mesh mesh = piece.mesh == null ? null : piece.mesh.getNow(null);
			if (mesh == null) {
				continue;
			}
			pose.home();
			flight.fly(piece, u, pose);
			if (pose.gone >= 1 && there >= 1) {
				continue;
			}
			Matrix4d moved = new Matrix4d().translate(piece.middle.x + pose.x * back, piece.middle.y + pose.y * back, piece.middle.z + pose.z * back)
					.rotateXYZ(pose.turnX * back * wild, pose.turnY * back * wild, pose.turnZ * back * wild)
					.scale(Maths.lerp(1, pose.size, back)).translate(-piece.middle.x, -piece.middle.y, -piece.middle.z);
			double away = t - piece.until;
			double indoors = Math.max(1 - Maths.ramp(away, .1, INDOORS), 1 - back);
			double[] light = piece.faces.getFirst().light();
			stage.blocks(mesh, new Matrix4d(moved).mul(piece.home), look, indoors, light, pose.gone * back);
			double fade = (1 - Maths.ramp(away, .4, 2.2)) * (1 - pose.gone) * there;
			if (fade > 0) {
				for (Face face : piece.faces) {
					if (!terrain.lamp(face.cell())) {
						stage.ink(moved, face.at(), face.spot(), face.out(), face.side(), fade, face.light());
					}
				}
			}
		}
		cracks(stage, t, there);
	}

	/** Where a slab is missing one sees that the wall beside it is as thick as a block. Built away from the game's own thread. */
	private void rims(int loose) {
		if (rimming != null && rimming.isDone()) {
			rims = rimming.join();
			rimming = null;
			built++;
		}
		if (rimming != null || loose == rimmed || loose == 0) {
			return;
		}
		rimmed = loose;
		Set<Piece> gone = new HashSet<>(pieces.subList(0, loose));
		Map<Integer, Voxels> sides = new HashMap<>();
		for (Face face : terrain.faces()) {
			if (face.side() == Face.FLOOR || gone.contains(owners.get(face))) {
				continue;
			}
			for (int i = 0; i < 4; i++) {
				Face next = grid.get(key(face.side(), face.u() + (i == 0 ? 1 : i == 1 ? -1 : 0), face.v() + (i == 2 ? 1 : i == 3 ? -1 : 0)));
				if (next != null && gone.contains(owners.get(next))) {
					BlockPos at = face.cell().pos().subtract(place.low);
					sides.computeIfAbsent(face.side(), side -> new Voxels()).set(at.getX(), at.getY(), at.getZ(), terrain.into(face.cell()));
					break;
				}
			}
		}
		rimming = CompletableFuture.supplyAsync(() -> {
			Map<Integer, Mesh> meshes = new HashMap<>();
			sides.forEach((side, voxels) -> meshes.put(side, voxels.mesh()));
			return meshes;
		}, Util.backgroundExecutor());
	}

	private void rim(Stage stage) {
		Matrix4d home = place.turned().translate(place.low.getX() - place.spot.x, place.low.getY() - place.spot.y, place.low.getZ() - place.spot.z);
		rims.forEach((side, mesh) -> {
			// A little behind the wall, which is still there and is drawn itself.
			Vec3 in = side == Face.CEILING ? new Vec3(0, 1, 0) : new Vec3(side == Face.LEFT ? -1 : side == Face.RIGHT ? 1 : 0, 0, side == Face.BACK ? -1 : side == Face.FRONT ? 1 : 0);
			stage.rim(mesh, new Matrix4d().translate(in.x * .012, in.y * .012, in.z * .012).mul(home), look, .55, terrain.faces().getFirst().light());
		});
	}

	private void cracks(Stage stage, double t, double there) {
		double[] at = new double[12];
		double[] spot = new double[8];
		for (Seam seam : seams) {
			double when = Math.min(seam.one.when, seam.other == null ? Double.POSITIVE_INFINITY : seam.other.when);
			double k = Maths.ramp(t, when - CRACK, when);
			if (k <= 0 || t >= when || (seam.one.when == when ? seam.one : seam.other).quiet) {
				continue;
			}
			for (int i = 0; i < 4; i++) {
				int end = i == 0 || i == 3 ? 0 : 3;
				double off = i < 2 ? -WIDE : WIDE;
				at[i * 3] = seam.at[end] + seam.across.x * off + seam.out.x * .003;
				at[i * 3 + 1] = seam.at[end + 1] + seam.across.y * off + seam.out.y * .003;
				at[i * 3 + 2] = seam.at[end + 2] + seam.across.z * off + seam.out.z * .003;
				spot[i * 2] = seam.along + (end == 0 ? -.5 : .5);
				spot[i * 2 + 1] = i < 2 ? -1 : 1;
			}
			stage.glimmer(at, spot, seam.out, SEAM, k * there, seam.one.faces.getFirst().light());
		}
	}

	/**
	 * A step out of the wall, and then away: outwards and up, turning slowly. Three in ten stay and float around the room, the
	 * others go on until nothing is left of them.
	 */
	static void drift(Piece piece, double u, Pose pose) {
		double step = Maths.ease(Maths.ramp(u, 0, .35)) * .5;
		double v = Math.max(0, u - .3);
		boolean stays = piece.other(3) < .3;
		double far = stays ? 9 * (1 - Math.exp(-v * .7)) : 2.2 * v + 1.6 * v * v;
		pose.go(piece.out, -(step + far * (.7 + .6 * piece.other(4))));
		pose.y += stays ? 1.5 * (1 - Math.exp(-v * .6)) + Math.sin(u * .5 + piece.n * 9) * .25 * Math.min(1, v) : (piece.other(5) - .25) * 1.4 * v * v;
		double spin = stays ? 1 - Math.exp(-v * .5) + v * .03 : v * .8;
		pose.turnX = (piece.other(6) - .5) * 2.4 * spin;
		pose.turnY = (piece.other(7) - .5) * 1.6 * spin;
		pose.turnZ = (piece.other(8) - .5) * 2.4 * spin;
		pose.gone = stays ? 0 : Maths.ramp(v, 1.6, 3.2);
	}
}
