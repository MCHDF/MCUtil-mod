package io.github.mchdf.mcutil.client.fx;

import static io.github.mchdf.mcutil.client.fx.Maths.TAU;
import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.clamp;
import static io.github.mchdf.mcutil.client.fx.Maths.hash;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
import static io.github.mchdf.mcutil.client.fx.Maths.unit;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BinaryOperator;
import java.util.function.Consumer;
import java.util.function.DoubleFunction;
import java.util.function.DoubleUnaryOperator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;
import org.joml.Vector3d;

/**
 * What an effect calls to put light into the world. Places are the world's, sizes are blocks. Light is drawn into the
 * layer the object stands for: hidden by the world, or {@link #over} the eye, {@link #through} walls, or on the
 * {@link #far} side of a lens.
 */
public final class Draw {
	public static final Vec3 EAST = new Vec3(1, 0, 0);
	public static final Vec3 NORTH = new Vec3(0, 0, -1);
	private static final int DOME_ROUND = 28;
	private static final int DOME_HIGH = 14;

	enum Layer {
		WORLD, OVER, FAR
	}

	/** How the world hides a piece of light; the number the shader knows it by. */
	private static final double HIDDEN = 0;
	private static final double ALWAYS = 1;
	private static final double CLINGING = 2;
	/** How much light armour and weapons add where all their sides are seen at once; all of it would burn out to white. */
	private static final double GEAR = .25;

	private final Frame frame;
	private final Layer layer;

	Draw(Frame frame, Layer layer) {
		this.frame = frame;
		this.layer = layer;
	}

	// ---- layers ----

	/**
	 * In front of everything, the hand too, for what the player holds before their own eyes. Seen from outside, on
	 * another player or in third person, it is an ordinary thing in the world.
	 */
	public Draw over() {
		return frame.first() ? frame.overDraw : frame.draw;
	}

	/** Seen through walls, whoever looks. */
	public Draw through() {
		return frame.overDraw;
	}

	/** Seen only through the lens of {@link Post#lens}, and in the room of {@link Post#room} if there is one. */
	public Draw far() {
		return frame.farDraw;
	}

	// ---- the eye ----

	/**
	 * A place before the eyes of whoever the effect belongs to: x to the right, y up, −z ahead, as large on the screen
	 * as in the design whatever the player's field of view.
	 */
	public Vec3 view(double x, double y, double z) {
		Vec3 r = frame.eyeRight();
		Vec3 u = frame.eyeUp();
		Vec3 f = frame.eyeForward();
		return frame.eye().add(r.x * x + u.x * y - f.x * z, r.y * x + u.y * y - f.y * z, r.z * x + u.z * y - f.z * z);
	}

	/** The same as a matrix, to be turned and moved further, for {@link #sprite}. */
	public Matrix4d viewSpace() {
		Vec3 r = frame.eyeRight();
		Vec3 u = frame.eyeUp();
		Vec3 f = frame.eyeForward();
		Vec3 e = frame.eye();
		return new Matrix4d(r.x, r.y, r.z, 0, u.x, u.y, u.z, 0, -f.x, -f.y, -f.z, 0, e.x, e.y, e.z, 1);
	}

	/** The directions of the screen itself, wherever the camera is: to the right, up, and into it. */
	public Vec3 right() {
		return frame.sight.right;
	}

	public Vec3 up() {
		return frame.sight.up;
	}

	public Vec3 forward() {
		return frame.sight.forward;
	}

	/**
	 * Where a place is on the screen: x and y from its middle, y upwards, the screen being 1 high; z is how far away it
	 * is, less than 0 behind the camera. {@link Post} counts the same way.
	 */
	public Vec3 spot(Vec3 p) {
		return frame.sight.spot(p);
	}

	// ---- light ----

	/** A light that shines on the world around it. Only the eight strongest of a picture do. */
	public void lamp(Vec3 at, double reach, Light c) {
		frame.lamp(at, reach, c);
	}

	/** A round glow of radius s; {@code core} 0 leaves out its bright middle. */
	public void glow(Vec3 p, double s, Light c, double core) {
		glow(p.x, p.y, p.z, s, c, core);
	}

	public void glow(Vec3 p, double s, Light c) {
		glow(p.x, p.y, p.z, s, c, 1);
	}

	void glow(double x, double y, double z, double s, Light c, double core) {
		facing(x, y, z, s, c, Style.GLOW, core, 0, 0);
	}

	/** A puff of smoke, {@code life} from 0 to 1, {@code dark} saying how much it hides. */
	public void smoke(Vec3 p, double s, Light c, double life, double dark, double seed) {
		smoke(p.x, p.y, p.z, s, c, life, dark, seed);
	}

	void smoke(double x, double y, double z, double s, Light c, double life, double dark, double seed) {
		facing(x, y, z, s, c, Style.SMOKE, life, dark, seed);
	}

	/** A line of light with thin ends, reaching {@code len} from p both ways along d. */
	public void streak(Vec3 p, Vec3 d, double len, double wide, Light c) {
		Vec3 e = unit(d);
		streak(p.x, p.y, p.z, e.x, e.y, e.z, len, wide, c);
	}

	void streak(double x, double y, double z, double dx, double dy, double dz, double len, double wide, Light c) {
		Vec3 eye = frame.sight.at;
		double ex = eye.x - x;
		double ey = eye.y - y;
		double ez = eye.z - z;
		double sx = dy * ez - dz * ey;
		double sy = dz * ex - dx * ez;
		double sz = dx * ey - dy * ex;
		double s = wide / Math.max(1e-9, Math.sqrt(sx * sx + sy * sy + sz * sz));
		Vec3 n = frame.sight.forward;
		quad(x, y, z, dx * len, dy * len, dz * len, sx * s, sy * s, sz * s, c, Style.STREAK, 0, 0, 0, n.x, n.y, n.z);
	}

	/** Something flat of radius r, lying on the ground. */
	public void flat(Vec3 p, double r, Light c, Style style, double a, double b, double q) {
		flat(p, r, c, style, a, b, q, EAST, NORTH);
	}

	/** Something flat of radius r in the plane of x and y. */
	public void flat(Vec3 p, double r, Light c, Style style, double a, double b, double q, Vec3 x, Vec3 y) {
		Vec3 n = x.cross(y);
		quad(p.x, p.y, p.z, x.x * r, x.y * r, x.z * r, y.x * r, y.y * r, y.z * r, c, style, a, b, q, n.x, n.y, n.z);
	}

	private void facing(double x, double y, double z, double s, Light c, Style style, double a, double b, double q) {
		Vec3 r = frame.sight.right;
		Vec3 u = frame.sight.up;
		Vec3 n = frame.sight.forward;
		quad(x, y, z, r.x * s, r.y * s, r.z * s, u.x * s, u.y * s, u.z * s, c, style, a, b, q, n.x, n.y, n.z);
	}

	/** A band along these points that always shows its broad side. */
	public void ribbon(List<Vec3> points, double wide, Light c, Style style, double a, double b, double q) {
		ribbon(points, u -> wide, u -> c, style, a, b, q, null);
	}

	/** A band whose half width and colour change along it; both get 0 at the first point and 1 at the last. */
	public void ribbon(List<Vec3> points, DoubleUnaryOperator wide, DoubleFunction<Light> c, Style style, double a, double b, double q) {
		ribbon(points, wide, c, style, a, b, q, null);
	}

	/** A band whose width lies along {@code side}. */
	public void ribbon(List<Vec3> points, DoubleUnaryOperator wide, DoubleFunction<Light> c, Style style, double a, double b, double q, Vec3 side) {
		Vec3 eye = frame.sight.at;
		band(points, side != null ? (p, along) -> side : (p, along) -> unit(along.cross(eye.subtract(p))), wide, c, style, a, b, q);
	}

	/** A band that lies flat on the ground, whichever way it turns. */
	public void trail(List<Vec3> points, DoubleUnaryOperator wide, DoubleFunction<Light> c, Style style, double a, double b, double q) {
		band(points, (p, along) -> unit(along.cross(Maths.UP)), wide, c, style, a, b, q);
	}

	private void band(List<Vec3> points, BinaryOperator<Vec3> side, DoubleUnaryOperator wide, DoubleFunction<Light> c, Style style, double a, double b, double q) {
		int n = points.size();
		Batch batch = batch();
		Vec3 before = null;
		Vec3 left = null;
		Vec3 right = null;
		Light color = null;
		for (int i = 0; i < n; i++) {
			Vec3 p = points.get(i);
			double u = n == 1 ? 0 : (double) i / (n - 1);
			Vec3 s = side.apply(p, points.get(Math.min(n - 1, i + 1)).subtract(points.get(Math.max(0, i - 1))));
			double w = wide.applyAsDouble(u);
			Vec3 l = add(p, s, -w);
			Vec3 r = add(p, s, w);
			Light k = c.apply(u);
			if (before != null && (k.a() > 0 || color.a() > 0) && batch.room()) {
				double v = (double) (i - 1) / (n - 1);
				Vec3 f = frame.sight.forward;
				vertex(batch, left.x, left.y, left.z, v, -1, color, style, a, b, q, f.x, f.y, f.z, depth());
				vertex(batch, l.x, l.y, l.z, u, -1, k, style, a, b, q, f.x, f.y, f.z, depth());
				vertex(batch, r.x, r.y, r.z, u, 1, k, style, a, b, q, f.x, f.y, f.z, depth());
				vertex(batch, right.x, right.y, right.z, v, 1, color, style, a, b, q, f.x, f.y, f.z, depth());
			}
			before = p;
			left = l;
			right = r;
			color = k;
		}
	}

	/** A ball, or as much of it as lies above {@code low}: −.5 all of it, 0 the upper half. */
	public void dome(Vec3 p, double r, Light c, Style style, double a, double b, double q, double low) {
		Batch batch = batch();
		for (int i = 0; i < DOME_ROUND; i++) {
			for (int j = 0; j < DOME_HIGH && batch.room(); j++) {
				domeCorner(batch, p, r, c, style, a, b, q, low, i, j);
				domeCorner(batch, p, r, c, style, a, b, q, low, i + 1, j);
				domeCorner(batch, p, r, c, style, a, b, q, low, i + 1, j + 1);
				domeCorner(batch, p, r, c, style, a, b, q, low, i, j + 1);
			}
		}
	}

	private void domeCorner(Batch batch, Vec3 p, double r, Light c, Style style, double a, double b, double q, double low, int i, int j) {
		double h = (double) i / DOME_ROUND * TAU;
		double e = lerp(low * Math.PI, Math.PI / 2, (double) j / DOME_HIGH);
		double x = Math.cos(e) * Math.cos(h);
		double y = Math.sin(e);
		double z = Math.cos(e) * Math.sin(h);
		vertex(batch, p.x + x * r, p.y + y * r, p.z + z * r, (double) i / DOME_ROUND, (double) j / DOME_HIGH, c, style, a, b, q, x, y, z, depth());
	}

	/** Jagged light from a to b with side branches. The same seed gives the same bolt. */
	public void bolt(Vec3 a, Vec3 b, double seed, double wide, Light c, int twigs, double rough) {
		Vec3 d = b.subtract(a);
		double len = d.length();
		int n = (int) Math.max(6, Math.round(len * 2.4));
		Vec3 x = unit(d.cross(Math.abs(d.y) > Math.abs(d.x) + Math.abs(d.z) ? new Vec3(1, 0, .3) : Maths.UP));
		Vec3 y = unit(d.cross(x));
		List<Vec3> points = new ArrayList<>(n + 1);
		for (int i = 0; i <= n; i++) {
			double u = (double) i / n;
			double k = i == 0 || i == n ? 0 : (Math.sin(u * Math.PI) * len * rough + .02) * 1.1;
			points.add(add(add(add(a, d, u), x, (hash(seed + i * 1.7) - .5) * k), y, (hash(seed + i * 2.9 + 40) - .5) * k));
		}
		ribbon(points, u -> wide * (1 - u * .35), u -> c, Style.ENERGY, 5, 3, seed);
		ribbon(points, wide * 5, c.fade(.16), Style.MIST, 4, 2, seed);
		for (int t = 0; t < twigs; t++) {
			Vec3 from = points.get(1 + (int) (hash(seed + t * 9.1) * (n - 2)));
			Vec3 aside = add(x.scale(hash(seed + t * 3) - .5), y, hash(seed + t * 5) - .5);
			bolt(from, add(add(from, d, .10 + hash(seed + t) * .2), aside, len * .34), seed + 50 + t * 7, wide * .5, c, 0, .22);
		}
	}

	/** Any four-cornered piece: its middle, and from there to the middle of its right and its upper edge. */
	public void quad(Vec3 p, Vec3 x, Vec3 y, Light c, Style style, double a, double b, double q) {
		Vec3 n = unit(x.cross(y));
		quad(p.x, p.y, p.z, x.x, x.y, x.z, y.x, y.y, y.z, c, style, a, b, q, n.x, n.y, n.z);
	}

	private void quad(double x, double y, double z, double ax, double ay, double az, double bx, double by, double bz, Light c, Style style,
			double a, double b, double q, double nx, double ny, double nz) {
		Batch batch = batch();
		if (c.a() <= 0 || !batch.room()) {
			return;
		}
		double depth = depth();
		vertex(batch, x - ax - bx, y - ay - by, z - az - bz, -1, -1, c, style, a, b, q, nx, ny, nz, depth);
		vertex(batch, x + ax - bx, y + ay - by, z + az - bz, 1, -1, c, style, a, b, q, nx, ny, nz, depth);
		vertex(batch, x + ax + bx, y + ay + by, z + az + bz, 1, 1, c, style, a, b, q, nx, ny, nz, depth);
		vertex(batch, x - ax + bx, y - ay + by, z - az + bz, -1, 1, c, style, a, b, q, nx, ny, nz, depth);
	}

	private Batch batch() {
		return switch (layer) {
			case WORLD -> frame.world;
			case OVER -> frame.over;
			case FAR -> frame.far;
		};
	}

	private double depth() {
		return layer == Layer.WORLD || layer == Layer.FAR && frame.post.room != null ? HIDDEN : ALWAYS;
	}

	private void vertex(Batch batch, double x, double y, double z, double u, double v, Light c, Style style, double a, double b, double q,
			double nx, double ny, double nz, double depth) {
		Vec3 eye = frame.sight.at;
		batch.put(x - eye.x).put(y - eye.y).put(z - eye.z).put(u).put(v).put(c.r()).put(c.g()).put(c.b()).put(c.a())
				.put(style.ordinal()).put(a).put(b).put(q).put(nx).put(ny).put(nz).put(depth);
	}

	// ---- mobs ----

	/** The outline of a mob or player as light, with whatever it wears and holds. {@code power} fills it, 0 only its rim. */
	public void aura(int entity, Light c, double power, double waver) {
		models(entity, null, null, c, Style.AURA, power, waver, depth());
	}

	/** The outline of somebody who is only in a {@link Room}. */
	public void aura(Room.Guest guest, Light c, double power, double waver) {
		models(guest.who(), guest.feet(), guest.pose(), c, Style.AURA, power, waver, depth());
	}

	/** A colour laid over what is to be seen of a mob, {@code c.a} of it. */
	public void wash(int entity, Light c) {
		models(entity, null, null, c, Style.WASH, 0, 0, CLINGING);
	}

	/**
	 * A shape of light that looks like this mob or player, standing with its feet at another place. {@code pose} may
	 * change how it stands: the turn of its body and head, its steps, whether it crouches.
	 */
	public void ghost(int entity, Vec3 feet, Consumer<LivingEntityRenderState> pose, Light c, double power, double waver) {
		models(entity, feet, pose, c, Style.AURA, power, waver, depth());
	}

	private void models(int id, Vec3 feet, Consumer<LivingEntityRenderState> pose, Light c, Style style, double a, double b, double depth) {
		Entity entity = Minecraft.getInstance().level.getEntity(id);
		if (entity != null) {
			models(entity, feet, pose, c, style, a, b, depth);
		}
	}

	private void models(Entity entity, Vec3 feet, Consumer<LivingEntityRenderState> pose, Light c, Style style, double a, double b, double depth) {
		if (c.a() <= 0) {
			return;
		}
		// A mob that stands there hides its own body behind its armour. Through a wall, and in a ghost, both are seen.
		boolean open = depth == ALWAYS || feet != null;
		frame.models.trace(entity, feet, pose, frame.sight.camera, corners(c, style, a, b, depth),
				corners(open ? c.fade(c.a() * GEAR) : c, style, a, b, depth), batch()::room);
	}

	private Models.Corners corners(Light c, Style style, double a, double b, double depth) {
		Batch batch = batch();
		Vec3 eye = frame.sight.at;
		return (x, y, z, nx, ny, nz) -> vertex(batch, eye.x + x, eye.y + y, eye.z + z, 0, 0, c, style, a, b, 0, nx, ny, nz, depth);
	}

	// ---- things ----

	/**
	 * A picture as a thing one pixel thick, a block wide and standing on the middle of {@code m}. {@code picture} is a
	 * path as in {@link io.github.mchdf.mcutil.client.pixel.Images}, at most 64 pixels wide; {@code lit} the light on it,
	 * {@code wash} a colour laid over it, {@code gone} how far it has crumbled away.
	 */
	public void sprite(String picture, Matrix4d m, double lit, Light wash, double gone) {
		solid(picture, Shape.slab(picture), new Matrix4d(m).translate(-.5, -.5, -.5).scale(1 / 16.0), Light.rgb(lit, lit, lit), wash, gone);
	}

	/** Any solid thing, its measures in sixteenths unless {@code m} makes them larger. Things are always in the world or {@link #over}. */
	public void solid(String picture, Shape shape, Matrix4d m, Light lit, Light wash, double gone) {
		if (gone >= 1) {
			return;
		}
		Batch batch = frame.solids;
		Vec3 eye = frame.sight.at;
		Vector3d n = new Vector3d();
		Vector3d p = new Vector3d();
		int cell = Pictures.cell(picture);
		for (Shape.Face face : shape.faces()) {
			if (!batch.room()) {
				return;
			}
			m.transformDirection(face.nx(), face.ny(), face.nz(), n).normalize();
			double shade = .62 + .38 * Math.max(0, n.y) + .12 * Math.abs(n.z);
			for (int i = 0; i < 4; i++) {
				face.corner(i, p);
				m.transformPosition(p);
				batch.put(p.x - eye.x).put(p.y - eye.y).put(p.z - eye.z).put(Pictures.u(cell, face.u(i))).put(Pictures.v(cell, face.v(i)))
						.put(lit.r() * shade).put(lit.g() * shade).put(lit.b() * shade).put(1)
						.put(wash.r()).put(wash.g()).put(wash.b()).put(wash.a())
						.put(clamp(gone)).put(layer == Layer.OVER ? 1 : 0);
			}
		}
	}
}
