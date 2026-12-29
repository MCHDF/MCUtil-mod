package io.github.mchdf.mcutil.client.relic;

import static io.github.mchdf.mcutil.client.fx.Maths.ease;
import static io.github.mchdf.mcutil.client.fx.Maths.hash;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
import static io.github.mchdf.mcutil.client.fx.Maths.out3;

import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Effects;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Marked;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Room;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.fx.Style;
import io.github.mchdf.mcutil.client.gui.View;
import io.github.mchdf.mcutil.client.pixel.PixelFont;
import io.github.mchdf.mcutil.client.pixel.Pixels;
import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * 꿰뚫는 눈: held, the wall opens like an eye and shows the room behind it with its mobs, or what hides behind a cracked
 * wall.
 *
 * <p>{@code aim} opens it, {@code see} says to the player alone what is behind the wall they look at, {@code found} that
 * nobody had seen that room before, {@code end} closes it.
 */
final class PiercingEye implements Marked {
	static final Handling HANDLING = new Handling() {
		@Override
		public void press() {
			Say.what("piercing_eye", "aim");
		}

		@Override
		public void release(double seconds) {
			Say.what("piercing_eye", "release");
		}

		@Override
		public void cancel() {
			Say.what("piercing_eye", "cancel");
		}
	};
	private static final Light EYE = Light.of(0x9A4DFF, 3);
	private static final Light SUN = Light.of(0xFFAE2E, 2.6);
	private static final int ROOM_TEXT = 0xFFE3BFFF;
	private static final int SECRET_TEXT = 0xFFFFD66B;
	/** {@code what}, as the plugin says it. */
	private static final int A_ROOM = 1;
	private static final int A_SECRET = 2;
	private static final Direction[] SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
	/** A room with its walls. */
	private static final int SIZE = 21;
	private static final int HEIGHT = 9;
	/** How far it opens before it is known what there is to see. */
	private static final double SQUINT = .3;
	private static final int GLITTER = 26;

	private final int cast;
	private boolean called;
	private boolean closing;
	private double k;
	private double found;
	private @Nullable Sight sight;

	/** What is behind one wall. */
	private static final class Sight {
		private final Direction side;
		private final boolean secret;
		private final String name;
		/** The middle of the room's floor; the room itself is null where there is nothing but wall. */
		private final Vec3 middle;
		private final @Nullable Room room;
		/** The mobs that live, as entities. */
		private final List<Integer> living;
		private final List<WaitingMob> waiting = new ArrayList<>();
		private final List<Boolean> elites = new ArrayList<>();

		private Sight(Wire.RelicFx message) {
			List<Double> n = message.n();
			String[] lines = message.text().split("\n");
			int what = n.get(1).intValue();
			int x = Mth.floor(n.get(2));
			int y = Mth.floor(n.get(3));
			int z = Mth.floor(n.get(4));
			side = SIDES[n.getFirst().intValue()];
			secret = what == A_SECRET;
			name = lines[0];
			middle = new Vec3(x + SIZE / 2.0, y + 1, z + SIZE / 2.0);
			room = what == A_ROOM || secret ? new Room(new BoundingBox(x, y, z, x + SIZE - 1, y + HEIGHT - 1, z + SIZE - 1), side.getOpposite()) : null;
			living = message.mobs();
			for (int i = 1; i < lines.length; i++) {
				boolean elite = lines[i].endsWith("*");
				if (living.isEmpty()) {
					int at = 2 + i * 3;
					WaitingMob mob = WaitingMob.of(elite ? lines[i].substring(0, lines[i].length() - 1) : lines[i],
							new Vec3(n.get(at), n.get(at + 1), n.get(at + 2)), elite);
					if (mob == null) {
						continue;
					}
					waiting.add(mob);
				}
				elites.add(elite);
			}
		}
	}

	private PiercingEye(int cast) {
		this.cast = cast;
	}

	static void hear(Wire.RelicFx message) {
		PiercingEye eye = Effects.find(PiercingEye.class, message.who());
		if (eye == null || eye.cast != message.cast()) {
			if (!message.act().equals("aim")) {
				return;
			}
			eye = Effects.start(new PiercingEye(message.cast()), message.who());
		}
		switch (message.act()) {
			case "see" -> eye.sight = new Sight(message);
			case "found" -> eye.found = 1;
			case "end" -> eye.closing = true;
			default -> {
			}
		}
	}

	@Override
	public boolean step(Scene scene, double dt) {
		if (!called) {
			called = true;
			scene.call("piercing_eye", EYE);
		}
		closing |= scene.gone();
		k = closing ? k - dt * 5 : Math.min(sight == null ? SQUINT : 1, k + dt * 2.6);
		scene.fov = lerp(scene.fov, closing ? 70 : 60, Math.min(1, dt * 5));
		if (sight != null) {
			sight.waiting.forEach(mob -> mob.step(dt));
		}
		if (found == 1) {
			scene.shake(.3);
		}
		found = Math.max(0, found - dt * .5);
		return !closing || k > 0;
	}

	@Override
	public void draw(Scene scene, Draw d, Post post) {
		double b = ease(k);
		post.lens(0, .02, .40 * (.5 + .5 * out3(k)), Math.min(1, b * (1 + .05 * Math.sin(scene.t * 5))), EYE.times(.75));
		post.tint(.80, .72, 1.05, .5 * b);
		post.chroma(.006 * b);
		if (sight == null || sight.room == null) {
			return;
		}
		post.room(sight.room);
		if (sight.secret) {
			drawSecret(scene, d.far(), sight.middle);
		} else {
			drawMobs(scene, d.far(), sight, sight.room);
		}
		if (found > 0) {
			drawCrack(d, sight);
			drawCrack(d.far(), sight);
		}
	}

	private static void drawMobs(Scene scene, Draw far, Sight sight, Room room) {
		room.guests.clear();
		for (int i = 0; i < sight.elites.size(); i++) {
			boolean elite = sight.elites.get(i);
			Light aura = elite ? SUN.fade(.12) : EYE.fade(.30);
			Vec3 feet;
			if (sight.living.isEmpty()) {
				Room.Guest guest = sight.waiting.get(i).guest();
				room.guests.add(guest);
				far.aura(guest, aura, 0, .6);
				feet = guest.feet();
			} else {
				Body body = scene.body(sight.living.get(i));
				if (body == null) {
					continue;
				}
				far.aura(body.id(), aura, 0, .6);
				feet = body.feet();
			}
			far.flat(feet.add(0, .04, 0), elite ? 1.3 : .9, (elite ? SUN : EYE).fade(.8), Style.CIRCLE, 1, scene.t, 1);
		}
	}

	private static void drawSecret(Scene scene, Draw far, Vec3 middle) {
		for (int i = 0; i < GLITTER; i++) {
			double up = (hash(i + 30) * 3 + scene.t * (.2 + hash(i + 5) * .3)) % 3.4;
			far.glow(middle.add(hash(i) * 7 - 3.5, up, hash(i + 60) * 7 - 3.5), .12, (i % 2 == 1 ? SUN : EYE).fade(.9));
		}
		far.flat(middle.add(0, .04, 0), 4, SUN.fade(.6), Style.CIRCLE, 1, scene.t * .4, 2);
	}

	/** On the player's side of the wall. */
	private void drawCrack(Draw d, Sight sight) {
		Vec3 out = sight.side.getOpposite().getUnitVec3();
		// Behind it are the wall of that room and the one of this.
		Vec3 at = Maths.add(sight.middle, out, SIZE / 2.0 + 1.07).add(0, 1.6, 0);
		d.flat(at, 3.2 * (1.2 - found * .4), EYE.fade(found), Style.CRACK, 1.2, 1.4, 3, Maths.UP.cross(out), Maths.UP);
	}

	@Override
	public boolean crosshair() {
		return k <= .5;
	}

	@Override
	public void marks(Scene scene, View view, Pixels px) {
		if (k > .5 && sight != null) {
			Caption.write(px, PixelFont.NORMAL, sight.name, view.width() / 2.0, view.height() * .72, sight.secret ? SECRET_TEXT : ROOM_TEXT);
		}
	}
}
