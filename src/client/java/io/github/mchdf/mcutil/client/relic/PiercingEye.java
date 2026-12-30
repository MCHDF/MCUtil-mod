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
import io.github.mchdf.mcutil.client.sound.Clip;
import io.github.mchdf.mcutil.client.sound.Sounds;
import io.github.mchdf.mcutil.client.sound.Voice;
import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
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
	/** How much of it opens and closes in a second. */
	private static final double OPENING = 2.6;
	private static final double CLOSING = 5;
	private static final int GLITTER = 26;

	// The sound is in E, as the game's amethyst is; the A sharp of its Lydian scale stands for whatever is not known yet.
	/** Whole tones on the harp while it opens, and back down when it closes. */
	private static final int[] RUN = {54, 56, 58, 64, 66, 68, 70, 76};
	private static final int[] RUN_BACK = {70, 68, 66, 64, 58};
	private static final int[] CHORD = {64, 71};
	private static final int[] SECRET = {88, 92, 94};
	/** A secret room is found: the melody and when each note comes. Two of them, the last included, stand on a chord. */
	private static final int[] FOUND = {83, 88, 90, 94, 95, 92, 97, 100};
	private static final double[] BEATS = {0, .0875, .175, .2625, .35, .60, .72, .88};
	private static final int FIRST = 4;
	private static final int LAST = 7;

	private final int cast;
	private boolean called;
	private boolean closing;
	private double k;
	private double found;
	private @Nullable Sight sight;
	private boolean closed;
	/** The last sight that was told by sound, the sides that were heard, and the voices for the player alone. */
	private @Nullable Sight told;
	private final Set<Direction> sides = EnumSet.noneOf(Direction.class);
	private final List<Voice> inside = new ArrayList<>();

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
			if (!closing) {
				soundOpen(scene);
			}
		}
		closing |= scene.gone();
		if (closing && !closed) {
			closed = true;
			soundClose(scene);
		}
		k = closing ? k - dt * CLOSING : Math.min(sight == null ? SQUINT : 1, k + dt * OPENING);
		scene.fov = lerp(scene.fov, closing ? 70 : 60, Math.min(1, dt * 5));
		if (sight != null) {
			sight.waiting.forEach(mob -> mob.step(dt));
		}
		if (sight != told) {
			told = sight;
			if (scene.own() && !closing && sides.add(sight.side)) {
				soundSight(scene, sight);
			}
		}
		if (found == 1) {
			scene.shake(.3);
			// If no time passes, it is still 1 in the next step.
			if (scene.own() && !closing && dt > 0) {
				soundFound(scene);
			}
		}
		found = Math.max(0, found - dt * .5);
		return !closing || k > 0;
	}

	// ---- what it sounds like ----

	/** The lid of a wet eye, on top of the plugin's knock, and under it something large that wakes and hums on E. */
	private static void soundOpen(Scene scene) {
		Vec3 at = scene.me().eye();
		scene.sound(at, Clip.EYE, .45, .95);
		scene.sound(at, Clip.INK, .7, 1.3);
		scene.sound(at, Clip.SPYGLASS, .9, 2);
		scene.sound(at, Clip.SPELL, .35, Clip.SPELL.pitch(71));
		scene.sound(at, Clip.CONDUIT, .3, 1.19);
	}

	/** The eye shuts, loudest when it is shut, and for the player the harp runs back. */
	private void soundClose(Scene scene) {
		scene.mute();
		inside.forEach(Voice::fade);
		inside.clear();
		if (k <= 0 || scene.gone()) {
			return;
		}
		Vec3 at = scene.me().eye();
		scene.sound(at, Clip.EYE, .5, 1.25).glide(.6, 1 / CLOSING);
		scene.sound(at, Clip.INK, .8, .8);
		scene.sound(at, Clip.SPYGLASS, .9, 1.45);
		if (!sides.isEmpty()) {
			for (int i = 0; i < RUN_BACK.length; i++) {
				int note = RUN_BACK[i];
				scene.cue(i * .035, () -> Sounds.inside(Clip.HARP, .26, Clip.HARP.pitch(note)));
			}
		}
	}

	/** What is behind a wall the player had not looked at yet. The first one opens the eye wide, to a chord that hangs in the air. */
	private void soundSight(Scene scene, Sight sight) {
		double wide = (1 - k) / OPENING;
		if (sides.size() == 1) {
			inside(Clip.SPYGLASS, .9, 1.07);
			inside(Clip.SPELL, .35, Clip.SPELL.pitch(66));
			for (int i = 0; i < RUN.length; i++) {
				int note = RUN[i];
				double volume = .20 + i * .02;
				whileOpen(scene, wide * i / RUN.length, () -> inside(Clip.HARP, volume, Clip.HARP.pitch(note)));
			}
			whileOpen(scene, wide, () -> {
				if (found == 0) {
					for (int note : CHORD) {
						inside(Clip.VIBRAPHONE, .20, Clip.VIBRAPHONE.pitch(note));
					}
				}
			});
		}
		whileOpen(scene, wide, () -> {
			if (sight.room == null) {
				inside(Clip.PUT, .9, .8);
				inside(Clip.THUD, .9, .8);
			} else if (sight.secret) {
				soundSecret(scene);
			} else {
				soundRoom(scene, sight);
			}
		});
	}

	/** An empty room is a hollow fifth. Mobs make it C sharp minor, louder the more there are, and an elite puts the A sharp on top. */
	private void soundRoom(Scene scene, Sight sight) {
		int mobs = sight.elites.size();
		boolean elite = sight.elites.contains(true);
		double loud = elite ? 1 : Math.min(.9, .45 + .07 * mobs);
		inside(Clip.GUITAR, .42 * loud, Clip.GUITAR.pitch(49));
		whileOpen(scene, .11, () -> inside(Clip.GUITAR, .40 * loud, Clip.GUITAR.pitch(mobs == 0 ? 56 : 52)));
		if (mobs > 0) {
			inside(Clip.BASS, .38 * loud, Clip.BASS.pitch(37));
			soundStab(scene, 49, .28 * loud);
			soundStab(scene, 52, .25 * loud);
		}
		if (elite) {
			soundStab(scene, 58, .22);
		}
	}

	/** Only the short note of a horn. */
	private void soundStab(Scene scene, int note, double volume) {
		Voice horn = inside(Clip.HORN, volume, Clip.HORN.pitch(note));
		whileOpen(scene, .45, horn::fade);
	}

	/** A question, unless it has just been answered. */
	private void soundSecret(Scene scene) {
		for (int i = 0; i < SECRET.length; i++) {
			int note = SECRET[i];
			whileOpen(scene, i * .11, () -> {
				if (found == 0) {
					inside(Clip.GLOCKENSPIEL, .42, Clip.GLOCKENSPIEL.pitch(note));
					inside(Clip.CRYSTAL_TAP, .8, Clip.CRYSTAL_TAP.pitch(note));
				}
			});
		}
	}

	/** Nobody had seen it before: up over the A sharp into E major, and once more to the E above. */
	private void soundFound(Scene scene) {
		for (int i = 0; i < FOUND.length; i++) {
			int note = FOUND[i];
			boolean chord = i == FIRST || i == LAST;
			double volume = chord ? .8 : .45 + i * .03;
			whileOpen(scene, BEATS[i], () -> {
				inside(Clip.GLOCKENSPIEL, volume, Clip.GLOCKENSPIEL.pitch(note));
				if (!chord) {
					inside(Clip.CRYSTAL_TAP, .9, Clip.CRYSTAL_TAP.pitch(note));
				}
			});
		}
		soundChord(scene, BEATS[FIRST], Clip.CRYSTAL_B, 64, 68, 71);
		soundChord(scene, BEATS[LAST], Clip.CRYSTAL_E, 64, 71, 76);
		soundHorn(scene, BEATS[FIRST], 68);
		soundHorn(scene, BEATS[FIRST], 71);
		soundHorn(scene, BEATS[LAST], 64);
		soundHorn(scene, BEATS[LAST], 71);
	}

	private void soundChord(Scene scene, double second, Clip crystal, int... harp) {
		whileOpen(scene, second, () -> {
			inside(crystal, 1, 1);
			inside(Clip.BASS, .40, Clip.BASS.pitch(40));
			inside(Clip.VIBRAPHONE, .32, Clip.VIBRAPHONE.pitch(76));
			for (int note : harp) {
				inside(Clip.HARP, .34, Clip.HARP.pitch(note));
			}
		});
	}

	/** Calls shortly before this second and holds its note from there on. */
	private void soundHorn(Scene scene, double second, int note) {
		double pitch = Clip.HORN.pitch(note);
		whileOpen(scene, second - Clip.CALLING / pitch, () -> inside(Clip.HORN, .22, pitch));
	}

	/** In the ears of the player alone, until the eye closes. */
	private Voice inside(Clip clip, double volume, double pitch) {
		Voice voice = Sounds.inside(clip, volume, pitch);
		inside.add(voice);
		return voice;
	}

	private void whileOpen(Scene scene, double seconds, Runnable what) {
		scene.cue(seconds, () -> {
			if (!closing) {
				what.run();
			}
		});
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
