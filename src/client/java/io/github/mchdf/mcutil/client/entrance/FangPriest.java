package io.github.mchdf.mcutil.client.entrance;

import static io.github.mchdf.mcutil.client.fx.Maths.ease;
import static io.github.mchdf.mcutil.client.fx.Maths.hash;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
import static io.github.mchdf.mcutil.client.fx.Maths.noise;
import static io.github.mchdf.mcutil.client.fx.Maths.ramp;
import static io.github.mchdf.mcutil.client.fx.Maths.rnd;

import io.github.mchdf.mcutil.client.fx.Burst;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.fx.Style;
import io.github.mchdf.mcutil.client.sound.Clip;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.entity.state.IllagerRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.monster.illager.AbstractIllager.IllagerArmPose;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;

/**
 * 송곳니 대사제: a chapel of dark oak with ribs of bone, and candles in it. Then teeth grow along its walls, and it is no chapel
 * but a mouth. Fangs snap out of the floor one row after the other, a pair of jaws rises before the throat and shuts, and when
 * it opens the priest stands in it, glides over the tongue to its place and lifts its arms.
 */
final class FangPriest extends Entrance {
	private static final BlockState PLANKS = Blocks.DARK_OAK_PLANKS.defaultBlockState();
	private static final BlockState LOG = Blocks.DARK_OAK_LOG.defaultBlockState();
	private static final BlockState PANEL = Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState();
	private static final BlockState STONE = Blocks.SMOOTH_BASALT.defaultBlockState();
	private static final BlockState RIB = Blocks.BONE_BLOCK.defaultBlockState();
	private static final BlockState TOOTH = Blocks.CALCITE.defaultBlockState();
	private static final BlockState GUM = Blocks.DYED_TERRACOTTA.pick(DyeColor.PURPLE).defaultBlockState();
	private static final BlockState TONGUE = Blocks.WOOL.pick(DyeColor.PURPLE).defaultBlockState();
	private static final BlockState GROOVE = Blocks.DYED_TERRACOTTA.pick(DyeColor.BLUE).defaultBlockState();
	private static final BlockState HEM = Blocks.WOOL.pick(DyeColor.GRAY).defaultBlockState();
	private static final BlockState THROAT = Blocks.CONCRETE.pick(DyeColor.BLACK).defaultBlockState();
	private static final BlockState POST = Blocks.DARK_OAK_FENCE.defaultBlockState();
	private static final BlockState CANDLES = Blocks.CANDLE.defaultBlockState().setValue(BlockStateProperties.CANDLES, 3).setValue(BlockStateProperties.LIT, true);
	private static final Light PALE = Light.of(0xD8D0F0, 1.6);
	private static final Light VIOLET = Light.of(0x9A7BE0, 2);
	private static final Light FLAME = Light.of(0xEDE4FF, 3);
	private static final Light MIST = Light.of(0xB4AAC8, .14);
	private static final Light BONES = Light.of(0xDAD4C6, .15);

	/** When the first row of fangs comes, how long it takes until the next one, and how long each is there. */
	private static final double ROWS = 1.35;
	private static final double NEXT = .115;
	private static final int ROW = 8;
	private static final double BITE = .85;
	/** The jaws: they rise, are shut, open, and are gone again. */
	private static final double RISE = 2.3;
	private static final double SHUT = 3.05;
	private static final double OPEN = 3.6;
	private static final double SINK = 4.5;
	private static final double GLIDE = 3.95;
	private static final double HALT = 5.75;
	private static final double RAISE = 5.65;
	private static final double SNAP = 6.25;
	/** How far the jaws' middle is from the wall, and half their width. */
	private static final double OFF = 2.6;
	private static final double WIDE = 1.6;
	private static final int FANGS = 5;
	private static final int STANDS = 8;
	private static final int WISPS = 5;

	FangPriest() {
		super(7.2, 2.5);
	}

	private double jaws() {
		return place.back + OFF;
	}

	/** Half the width of the tongue there, 0 where there is none: it comes out of the throat and ends round. */
	private double tongue(double z) {
		double tip = Math.min(place.front - 3, 5.5);
		double wide = lerp(1.6, 2.6, ramp(z, place.back, tip - 3));
		double u = (z - (tip - wide)) / wide;
		return z > tip ? 0 : u > 0 ? wide * Math.sqrt(1 - u * u) : wide;
	}

	@Override
	void terrain() {
		// The light comes out of the throat together with the fangs, as fast as their rows, and the teeth along the walls grow behind it.
		inlay = new Inlay("fang_priest", terrain, ROWS, (rowZ(1) - rowZ(0)) / NEXT, 0, place.back);
		Direction.Axis across = place.right.getAxis();
		terrain.turn(cell -> {
			if (cell.floor()) {
				double inside = tongue(cell.z()) - Math.abs(cell.x());
				return inside < -.4 ? STONE : inside < .5 ? HEM : Math.abs(cell.x()) < .6 ? GROOVE : TONGUE;
			}
			// A rib every fourth block, up the walls and over the ceiling.
			boolean end = cell.z() < place.back || cell.z() > place.front;
			double along = end ? cell.x() : cell.z();
			boolean rib = Math.floorMod((int) Math.round(along), 4) == 2;
			if (cell.ceiling()) {
				return rib ? RIB.setValue(BlockStateProperties.AXIS, across) : Math.abs(cell.x()) < .6 || cell.n() < .55 ? GUM : PLANKS;
			}
			int down = (int) Math.round(place.top) - 1 - cell.row();
			return rib ? RIB : down < 1 || down < 2 && cell.n() < .5 ? GUM : cell.row() == 0 ? LOG : cell.row() < 3 ? PANEL : STONE;
		}, cell -> {
			double far = (cell.z() - place.back) / 11 + cell.other(1) * .3 + (cell.wall() ? cell.row() * .07 : 0);
			boolean flesh = cell.ceiling() || cell.wall() && cell.row() > place.top - 2.5;
			// At first only the chapel; what gives it away comes afterwards.
			return flesh ? far + 1.1 : far;
		});
	}

	/**
	 * The mouth on the floor does what the jaws and the fangs do: its own jaws and the gullet between them. The eyes in the far
	 * wall open when the priest lifts its head.
	 */
	@Override
	void cues(double[] cues, double t) {
		double bite = SNAP + BITE * .42;
		double shut = Math.pow(ramp(t, SHUT - .17, SHUT), 2.2);
		double snapped = Math.pow(ramp(t, bite - .15, bite), 2.2);
		double calm = ease(ramp(t, length - .2, length + 1.6));
		// Shut again with the fangs around the priest; for the fight it stays nearly closed.
		cues[0] = (1 - shut + ease(ramp(t, OPEN, OPEN + .5))) * (1 - snapped) + .35 * calm;
		cues[1] = way(RAISE - .15, RAISE + .35);
		cues[2] = Math.max(0, t - bite) * 13;
		cues[3] = ramp(t, bite, bite + .04) * (1 - ramp(t, bite + .35, bite + 1.7));
		// How far the gullet is open: it swallows twice, and each time its rings turn by a tooth.
		cues[4] = (.45 * (1 - shut) + way(RAISE - .15, RAISE + .35)) * (1 - snapped) + .9 * calm;
		cues[5] = Maths.out3(ramp(t, SHUT - .1, SHUT + .35)) + Maths.out3(ramp(t, bite - .1, bite + .35));
		// When the jaws shut, a wave runs from them through the room.
		cues[6] = OFF + Math.max(0, t - SHUT) * 15;
		cues[7] = ramp(t, SHUT, SHUT + .04) * (1 - ramp(t, SHUT + .3, SHUT + 1.3));
	}

	// ---- the priest ----

	@Override
	void play(Scene s, double dt) {
		sounds(s);
		double k = glide(GLIDE, HALT);
		double z = jaws() * (1 - k);
		double going = ramp(t, GLIDE, GLIDE + .35) * (1 - ramp(t, HALT - .35, HALT));
		double landed = way(length - .45, length - .05);
		double y = (.17 + .035 * Math.sin(t * 2.6)) * (1 - landed) + lift(t);
		// It leans into its way a little, and back when it comes to a halt.
		double lean = .10 * going - .07 * Math.sin(ramp(t, HALT - .3, HALT + .3) * Math.PI);
		stand(s, 0, y, z, 0, lean);
		if (t < SHUT) {
			gone(s);
		}
		priest(s);
		if (during(GLIDE, HALT)) {
			for (int i = Maths.count(16, dt); i > 0; i--) {
				s.burst(place.at(rnd(-.35, .35), .1, z - .1), 1, Burst.of(MIST).kind(Burst.Kind.SMOKE).speed(.4).up(.1).life(1.3).size(.45).drag(2).gravity(-.05).dark(.5));
			}
		}
		if (at(SNAP + BITE * .42)) {
			snap(s);
		}
	}

	/** Up in the air, above the fangs that shut around it. */
	private double lift(double t) {
		return .95 * ease(ramp(t, RAISE + .1, SNAP + .3)) * (1 - ease(ramp(t, SNAP + .5, length - .05)));
	}

	/** Its head bowed and its arms folded, until it looks up and lifts them. The game's folded arms are other parts than its free ones. */
	private void priest(Scene s) {
		double bowed = 1 - way(RAISE - .15, RAISE + .35);
		double free = way(RAISE, RAISE + .42) * (1 - way(SNAP + .45, length - .12));
		boolean folded = t < RAISE || t > length - .12;
		double thrown = ramp(t, SNAP + .25, SNAP + .33) * (1 - ease(ramp(t, SNAP + .33, SNAP + .8)));
		move(s, 0, 0, state -> {
			if (state instanceof IllagerRenderState illager) {
				illager.armPose = folded ? IllagerArmPose.CROSSED : IllagerArmPose.SPELLCASTING;
			}
		}, limbs -> {
			limbs.turn("head", .46 * bowed - .24 * free + .20 * thrown, 0, 0);
			limbs.to("right_leg", 0, 0, 0, 1).to("left_leg", 0, 0, 0, 1);
			if (!folded) {
				double wave = Math.cos(t * 13) * .16 * free;
				limbs.to("right_arm", lerp(-.95, wave - .10, free) - .5 * thrown, -.70 * (1 - free), 2.45 * free, 1);
				limbs.to("left_arm", lerp(-.95, .10 - wave, free) - .5 * thrown, .70 * (1 - free), -2.45 * free, 1);
			}
		});
	}

	// ---- what is heard and flies about ----

	private double rowZ(int i) {
		return lerp(place.back + 1.4, .4, i / (ROW - 1.0));
	}

	private void sounds(Scene s) {
		Vec3 maw = place.at(0, 1.2, jaws());
		if (at(.05)) {
			s.sound(place.at(0, 3, -4), Clip.OMEN, .4, .6);
			for (double w = .1; w < 1.6; w += .2) {
				s.cue(w, () -> s.sound(place.at(rnd(-8, 8), rnd(0, 5), rnd(-8, 8)), rnd(0, 1) < .5 ? Clip.WOOD : Clip.BONE_STEP, rnd(.25, .4), rnd(.5, .65)));
			}
			// The teeth.
			for (double w = 1.3; w < 2.9; w += .15) {
				s.cue(w, () -> s.sound(place.at(rnd(0, 1) < .5 ? place.left : place.rightWall, rnd(0, 6), rnd(-8, 8)), Clip.BONE, rnd(.3, .5), rnd(.5, .7)));
			}
		}
		for (int i = 0; i < STANDS; i++) {
			if (at(lit(i))) {
				s.sound(flame(i), Clip.IGNITE, .14, rnd(1.1, 1.3));
			}
		}
		for (int i = 0; i < ROW; i++) {
			if (at(ROWS + i * NEXT + BITE * .32)) {
				row(s, place.at(0, .2, rowZ(i)));
			}
		}
		if (at(RISE)) {
			s.sound(maw, Clip.EMERGE, .6, 1.1);
			s.sound(maw, Clip.CREAKING, .6, .5);
			for (double w = 0; w < .5; w += .12) {
				s.cue(w, () -> s.sound(maw, Clip.BONE, .6, rnd(.5, .6)));
			}
			s.shake(.2);
		}
		if (during(RISE, RISE + .5) && Maths.chance(24, 1 / 30.0)) {
			Vec3 rim = place.at(rnd(-2.4, 2.4), .15, jaws() + rnd(-1.4, 1.4));
			crumbs(STONE, rim, 5, .3, 1.6, new Vec3(0, 2.6, 0));
			s.burst(rim, 2, Burst.of(BONES).kind(Burst.Kind.SMOKE).speed(1).up(1).life(1.1).size(.5).drag(2).gravity(0).dark(.75));
		}
		if (at(SHUT)) {
			shut(s, maw);
		}
		if (at(SHUT + .25)) {
			s.sound(maw, Clip.BREATH, .7, .5);
		}
		if (at(OPEN)) {
			s.sound(maw, Clip.CREAK, .8, .6);
			s.sound(maw, Clip.CREAKING, .6, .55);
			s.cue(.12, () -> s.sound(maw, Clip.SQUISH, .4, .5));
		}
		if (at(GLIDE)) {
			s.sound(place.at(0, 1, jaws()), Clip.BREEZE, .22, .5);
			s.sound(place.at(0, 1, jaws()), Clip.CLOTH_EQUIP, .5, .5);
			s.cue(.7, () -> s.sound(place.at(0, 1, place.back * .4), Clip.CLOTH_EQUIP, .4, .55));
		}
		if (at(SINK)) {
			s.sound(maw, Clip.LONG_DIG, .6, .6);
			s.cue(.3, () -> s.sound(maw, Clip.BONE, .4, .5));
		}
		if (at(RAISE)) {
			s.sound(place.at(0, 1.5, 0), Clip.CLOTH_EQUIP, .7, .6);
			s.sound(place.at(0, 1.5, 0), Clip.INHALE, .4, .6);
		}
	}

	private void row(Scene s, Vec3 at) {
		s.sound(at, Clip.FANGS, .55, rnd(.85, 1));
		s.sound(at, Clip.BONE, .35, rnd(.6, .75));
		s.shake(.09);
		for (int x = -1; x <= 1; x++) {
			Vec3 one = at.add(place.way(x * 1.15, 0, 0));
			s.burst(one, 3, Burst.of(BONES).kind(Burst.Kind.SMOKE).speed(1.4).up(.4).life(.8).size(.32).drag(3).gravity(0).dark(.7));
			crumbs(STONE, one, 4, .2, 1.4, new Vec3(0, 1.8, 0));
		}
	}

	private void shut(Scene s, Vec3 maw) {
		s.sound(maw, Clip.FANGS, 1, .5);
		s.sound(maw, Clip.SMASH, .7, .7);
		s.sound(maw, Clip.HORN_BREAK, .8, .6);
		s.sound(maw, Clip.BONE, 1, .5);
		s.shake(.6);
		s.wave(place.at(0, .06, jaws()), 6, PALE.times(.10)).life(.7).bend(.04);
		for (double y = .6; y < 3.2; y += .35) {
			Vec3 at = place.at(0, y, jaws() + .8);
			s.burst(at, 3, Burst.of(BONES).kind(Burst.Kind.SMOKE).towards(place.way(rnd(-.6, .6), .1, 1), .5).speed(4).life(1.1).size(.45).drag(3).gravity(0).dark(.75));
			crumbs(TOOTH, at, 7, .2, 2.6, place.way(0, 1, 2));
		}
	}

	private void snap(Scene s) {
		Vec3 at = place.at(0, .06, 0);
		s.sound(at, Clip.FANGS, 1, .7);
		s.sound(at, Clip.SMASH, .5, .8);
		s.cue(.12, () -> s.sound(at, Clip.FANGS, .8, .6));
		s.cue(.16, () -> s.sound(at, Clip.BONE, .9, .5));
		s.shake(.7);
		s.wave(at, 9, VIOLET.times(.22)).life(.8).bend(.04);
		for (int i = 0; i < 40; i++) {
			double h = i / 40.0 * Maths.TAU;
			Vec3 way = new Vec3(Math.cos(h), .12, Math.sin(h));
			s.burst(at.add(way.x * 2.6, .15, way.z * 2.6), 2, Burst.of(MIST).kind(Burst.Kind.SMOKE).towards(way, .15).speed(rnd(3, 6)).life(1.3).size(.6).drag(2).gravity(0).dark(.7));
			crumbs(STONE, at.add(way.x * 2.2, .1, way.z * 2.2), 2, .2, 1.4, new Vec3(0, 2, 0));
		}
		s.burst(place.at(0, 2, 0), 30, Burst.of(FLAME, VIOLET).speed(3.5).up(1).life(.9).size(.035).gravity(1));
	}

	// ---- light ----

	/** Candles on stands along the side walls, the first ones at the back. */
	private Vec3 flame(int i) {
		double u = new double[] {.06, .32, .68, .94}[i / 2];
		return place.at(i % 2 == 0 ? place.left + .7 : place.rightWall - .7, 1.75, lerp(place.back, place.front, u));
	}

	private static double lit(int i) {
		return .45 + (i / 2) * .28;
	}

	@Override
	public void draw(Scene s, Draw d, Post post) {
		double end = 1 - ramp(t, length, length + after);
		double k = ramp(t, .2, 1.6) * end;
		post.tint(.90, .88, 1.08, k * .8);
		post.grey(k * .15);
		post.vignette(Light.rgb(.010, .006, .018), k * .28);
		// The candles duck when the jaws shut.
		double duck = 1 - .7 * ramp(t, SHUT, SHUT + .05) * (1 - ramp(t, SHUT + .1, SHUT + .5));
		for (int i = 0; i < STANDS; i++) {
			double lit = ramp(t, lit(i), lit(i) + .3) * end * duck;
			if (lit > 0) {
				double waver = .88 + .24 * noise(t * 5 + i * 5);
				if (i < 6) {
					d.lamp(flame(i).add(place.way(0, .2, 0)), 7, PALE.times(.34 * lit * waver));
				}
				d.glow(flame(i).add(0, .12, 0), .10, FLAME.fade(lit), 1);
				d.glow(flame(i).add(0, .12, 0), .9, VIOLET.times(.10).fade(lit * waver), 0);
			}
		}
		// The light of the wisps: between the teeth before they open, then with the priest, swaying before it from side to side.
		double wisps = ramp(t, SHUT + .05, SHUT + .4) * (1 - ramp(t, length - .1, length + 1));
		double flash = ramp(t, SNAP + .3, SNAP + .36) * (1 - ramp(t, SNAP + .36, SNAP + .9));
		if (wisps > 0) {
			double out = ramp(t, OPEN, GLIDE + .5);
			d.lamp(place.at(1.4 * out * Math.sin(t * 2.3), 1.5 + lift(t), jaws() * (1 - glide(GLIDE, HALT)) + .95), 5 + 4 * flash, VIOLET.times((.55 + .35 * flash) * wisps));
		}
		double inside = ramp(t, SHUT + .05, SHUT + .4) * (1 - ramp(t, GLIDE + .2, GLIDE + 1));
		if (inside > 0) {
			d.glow(place.at(0, 1.3, jaws() - .5), 1.9, VIOLET.times(.16).fade(inside), 0);
		}
		double seen = ramp(t, SHUT, OPEN) * (1 - ramp(t, length, length + 1.6));
		shine(s, d, PALE, .75 * seen, 0);
		wisps(d, seen * (1 - ramp(t, SNAP + .3, length + .6)));
		for (int i = 0; i < 16; i++) {
			double life = (t * .2 + hash(i * 1.9)) % 1;
			d.smoke(place.at(lerp(-3, 3, hash(i * 2.3)), .2 + hash(i) * .3, place.back + .5 + life * 6), 1.3 + life, MIST.fade(.55 * k * Math.sin(life * Math.PI)), .45, .3, i * 3.3);
		}
	}

	/** Pale lights that circle about it, each with a tail; when it lifts its arms they fly up. */
	private void wisps(Draw d, double k) {
		if (k <= 0) {
			return;
		}
		for (int i = 0; i < WISPS; i++) {
			List<Vec3> tail = new ArrayList<>();
			for (int n = 0; n < 12; n++) {
				tail.add(wisp(i, t - n * .028));
			}
			d.glow(tail.get(0), .09, FLAME.fade(k), 1);
			d.glow(tail.get(0), .34, VIOLET.times(.35).fade(k), 0);
			d.ribbon(tail, u -> .055 * (1 - u), u -> PALE.times(.8).fade(k * (1 - u) * .8), Style.ENERGY, 6, 2, i);
		}
	}

	private Vec3 wisp(int i, double t) {
		double a = t * 2.3 + i * Maths.TAU / WISPS;
		double up = ease(ramp(t, RAISE, SNAP + .2));
		double far = .85 + .12 * Math.sin(t * 1.7 + i * 2) - .25 * up;
		double z = jaws() * (1 - glide(t, GLIDE, HALT));
		return place.at(Math.cos(a) * far, 1.0 + .45 * Math.sin(a * .7 + i * 1.9) + up * .95 + lift(t), z + Math.sin(a) * far);
	}

	// ---- what is built up ----

	@Override
	void build(Things things, double t, double there) {
		throat(things, t, there);
		teeth(things, t, there);
		for (int i = 0; i < STANDS; i++) {
			double k = ease(ramp(t, lit(i) - .4, lit(i))) * there;
			if (k > 0) {
				Vec3 at = place.here(flame(i));
				Matrix4d m = place.frame(at.x, -1.6 * (1 - k), at.z);
				things.block(PLANKS, m, .46, .12, .46);
				things.block(POST, new Matrix4d(m).translate(0, .1, 0), .8, 1.05, .8);
				things.block(PLANKS, new Matrix4d(m).translate(0, 1.12, 0), .52, .10, .52);
				things.bright(CANDLES, new Matrix4d(m).translate(0, 1.2, 0).rotateY(i * 1.7), 1.15, 1.15, 1.15);
			}
		}
		if (t >= length) {
			return;
		}
		for (int i = 0; i < ROW; i++) {
			for (int x = -1; x <= 1; x++) {
				double bite = (t - ROWS - i * NEXT - Math.abs(x) * .03) / BITE;
				things.fangs(place.frame(x * 1.15 + (hash(i * 3.1 + x) - .5) * .25, 0, rowZ(i)).rotateY((hash(i * 1.7 + x * 5) - .5) * .5).scale(1.35), bite);
			}
		}
		jaws(things, t);
		ring(things, t, 9, 1.75, 0, .95);
		ring(things, t, 15, 2.85, .12, 1.15);
	}

	private void ring(Things things, double t, int n, double far, double late, double size) {
		double bite = (t - SNAP - late) / (BITE - .1);
		for (int i = 0; i < n && bite > 0; i++) {
			double a = i * Maths.TAU / n + far;
			// Beside each other, so that one sees between their teeth.
			things.fangs(place.frame(Math.cos(a) * far, 0, Math.sin(a) * far).rotateY(Math.PI / 2 - a).scale(size), bite);
		}
	}

	/** Two halves of a mouth that lie open on the ground, snap together over the middle and fall open again. */
	private void jaws(Things things, double t) {
		if (t < RISE || t > SINK + 1) {
			return;
		}
		double y = -4.4 * (1 - Maths.out3(ramp(t, RISE, RISE + .55))) - 4.4 * ease(ramp(t, SINK, SINK + .95));
		double gape = 1.05 + .10 * Math.sin(t * 9) * (1 - ramp(t, SHUT - .25, SHUT - .15));
		double closing = Math.pow(ramp(t, SHUT - .17, SHUT), 2.2);
		double since = t - SHUT;
		double sprung = since > 0 ? .10 * Math.exp(-9 * since) * Math.abs(Math.sin(since * 24)) : 0;
		// Something moves inside.
		double stir = .025 * Math.sin(t * 40) * ramp(t, OPEN - .2, OPEN) * (1 - ramp(t, OPEN, OPEN + .1));
		double open = gape * (1 - closing) + sprung + stir + 1.18 * ease(ramp(t, OPEN, OPEN + .5));
		for (int side = -1; side <= 1; side += 2) {
			Matrix4d half = place.frame(side * WIDE, y, jaws()).rotateZ(-side * open).translate(-side * WIDE, 0, 0);
			for (int i = 0; i < FANGS; i++) {
				// The teeth of one side stand in the gaps of the other.
				double a = (i - (FANGS - 1) / 2.0) * .62 + side * .14;
				double tall = 1.12 - Math.abs(a) * .20;
				Matrix4d m = new Matrix4d(half).translate(side * Math.cos(a) * WIDE, 0, Math.sin(a) * WIDE).rotateY(side > 0 ? -a : Math.PI + a);
				things.block(GUM, new Matrix4d(m).translate(.05, -.25, 0), 1.0, .72, 1.12);
				m.translate(0, .30, 0).rotateZ(.08);
				for (int part = 0; part < 4; part++) {
					double wide = .54 - part * .14;
					things.block(TOOTH, m, wide * 1.2, tall * (part == 3 ? .8 : .92), wide);
					m.translate(0, tall * .84, 0).rotateZ(.16 + part * .05);
				}
			}
		}
	}

	/** Black, with gums around it and teeth in them, against the far wall. It covers a doorway there may be. */
	private void throat(Things things, double t, double there) {
		double k = ease(ramp(t, .5, 1.5)) * there;
		if (k <= 0) {
			return;
		}
		double high = Math.min(4.7, place.top - 1.2);
		Matrix4d m = place.frame(0, -(high + 1.3) * (1 - k), place.back);
		for (int i = -2; i <= 2; i++) {
			things.block(THROAT, new Matrix4d(m).translate(i * .96, 0, 0), .97, high - i * i * .22, .06);
		}
		double deep = .7;
		for (int side = -1; side <= 1; side += 2) {
			for (int y = 0; y < 4; y++) {
				things.block(GUM, new Matrix4d(m).translate(side * (2.75 - y * .02), y * (high - .9) / 4, .3).rotateZ(side * (y - 1.5) * .05), .85 - hash(y + side) * .1, (high - .9) / 4 + .04, deep);
			}
		}
		for (int i = -3; i <= 3; i++) {
			double y = high - .15 - Math.abs(i) * Math.abs(i) * .10;
			things.block(GUM, new Matrix4d(m).translate(i * .84, y, .3).rotateZ(-i * .16), .94, .85, deep);
			double grown = ease(ramp(t, 1.7 + Math.abs(i) * .12, 2.2 + Math.abs(i) * .12)) * there;
			if (grown > 0) {
				tooth(things, new Matrix4d(m).translate(i * .84, y + .1, .42).rotateZ(Math.PI - i * .16), (Math.abs(i) == 2 ? 1.5 : .85) * grown, .52);
			}
		}
		for (int side = -1; side <= 1; side += 2) {
			double grown = ease(ramp(t, 1.9, 2.4)) * there;
			if (grown > 0) {
				tooth(things, new Matrix4d(m).translate(side * 2.2, -.05, .6).rotateZ(side * .08), 1.25 * grown, .6);
			}
		}
		// What hangs at the back of every throat.
		double hang = ease(ramp(t, 1.8, 2.4)) * there;
		if (hang > 0) {
			Matrix4d drop = new Matrix4d(m).translate(0, high - .1, .12).rotateZ(.10 * Math.sin(t * 1.9));
			things.block(GUM, drop.translate(0, -.95 * hang, 0), .26, .95 * hang, .12);
			things.block(GUM, drop.translate(0, -.32 * hang, 0), .42, .42 * hang, .18);
		}
	}

	/** Teeth along the side walls and beside the doorways, from below and from above. */
	private void teeth(Things things, double t, double there) {
		double deep = place.front - place.back;
		double wide = place.rightWall - place.left;
		for (int wall = 0; wall < 3; wall++) {
			double long_ = wall < 2 ? deep : wide;
			int n = (int) Math.round(long_ / 1.25);
			for (int i = 0; i < n; i++) {
				double seed = wall * 40 + i;
				double along = (i + .5) / n * long_;
				double from = 1.45 + (wall < 2 ? along / 11 : 1.5 + Math.abs(along - long_ / 2) * .04) + hash(seed) * .35;
				double k = Maths.out3(ramp(t, from, from + .4)) * there;
				if (k <= 0) {
					continue;
				}
				boolean gap = Math.abs(along - long_ / 2) < 2.1;
				double lean = (hash(seed * 2.1) - .5) * .16;
				if (!gap) {
					Matrix4d m = beside(wall, along, .42, 0);
					things.block(GUM, m, 1.15, .30 * k, .75);
					tooth(things, m.translate(0, .15, 0).rotateX(.05).rotateZ(lean), (.95 + .6 * hash(seed * 3.7)) * k, .62);
				}
				// Above the doorway they are longest.
				Matrix4d m = beside(wall, along + .5, .40, place.top);
				tooth(things, m.rotateX(Math.PI - .06).rotateZ(-lean), (1.05 + .7 * hash(seed * 5.3) + (gap ? .3 : 0)) * k, .66);
			}
		}
	}

	/** A place at a side wall or, for 2, at the wall with the doorway, with z pointing into the room. */
	private Matrix4d beside(int wall, double along, double off, double y) {
		return switch (wall) {
			case 0 -> place.frame(place.left + off, y, place.back + along).rotateY(Math.PI / 2);
			case 1 -> place.frame(place.rightWall - off, y, place.back + along).rotateY(-Math.PI / 2);
			default -> place.frame(place.left + along, y, place.front - off).rotateY(Math.PI);
		};
	}

	/** Stands on the zero of {@code m}, pointed. */
	private static void tooth(Things things, Matrix4d m, double high, double wide) {
		things.block(TOOTH, m, wide, high * .42, wide * .9);
		things.block(TOOTH, new Matrix4d(m).translate(0, high * .40, 0), wide * .68, high * .34, wide * .62);
		things.block(TOOTH, new Matrix4d(m).translate(0, high * .72, 0), wide * .36, high * .28, wide * .34);
	}
}
