package io.github.mchdf.mcutil.client.entrance;

import io.github.mchdf.mcutil.client.Session;
import io.github.mchdf.mcutil.client.Settings;
import io.github.mchdf.mcutil.client.fx.Burst;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Effects;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.gui.Hud;
import io.github.mchdf.mcutil.client.queen.Cue;
import io.github.mchdf.mcutil.client.queen.Fight;
import io.github.mchdf.mcutil.client.queen.Painter;
import io.github.mchdf.mcutil.client.queen.QueenSounds;
import io.github.mchdf.mcutil.client.sound.Sounds;
import io.github.mchdf.mcutil.net.QueenActs;
import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;

/**
 * 공허의 여왕: the room opens like a puzzle box, and it does not close again before she is gone. For her the entrance is only the
 * beginning. All of the fight is a {@link Fight}, which the {@link Painter} shows where the room was; here it gets to know the game.
 */
final class VoidQueen extends Entrance {
	/** What is drawn needs so fine a time, whatever the game has to catch up on. */
	private static final double STEP = 1 / 30.0;
	private static final double TICK = 1 / 20.0;
	/** What comes within so many seconds is about the same moment. */
	private static final double TOGETHER = .005;

	/** Something the plugin has said, and the moment at which it came. What it does is told how many seconds ago that was. */
	private record Heard(double came, DoubleConsumer what) {
	}

	private final List<Heard> heard = new ArrayList<>();
	private QueenActs.Room room;
	private Fight fight;
	private Painter painter;
	private QueenSounds sounds;
	private Scene scene;
	/** Until which moment of {@link Hud#now} the fight has been played. */
	private double until;

	VoidQueen() {
		super(QueenActs.ENTRANCE, Double.POSITIVE_INFINITY);
	}

	/** Nothing of the room turns into other blocks: it is no longer to be seen. */
	@Override
	void terrain() {
		int size = place.high.getX() - place.low.getX() + 1;
		room = QueenActs.Room.of(place.low.getX(), place.low.getY(), place.low.getZ(), size, place.ahead.getStepX(), place.ahead.getStepZ());
		fight = new Fight(room);
		until = Session.came();
		double age = t;
		hear(late -> fight.enter(age));
		painter = new Painter(fight);
		sounds = new QueenSounds(fight, this::outside, Sounds::at);
		Effects.realm(painter, this);
	}

	@Override
	double bar() {
		return 3.6;
	}

	private void hear(DoubleConsumer what) {
		heard.add(new Heard(Session.came(), what));
	}

	@Override
	void hear(Wire.BossAct said) {
		hear(late -> fight.hear(said, said.age() + late));
	}

	@Override
	void hear(Wire.BossFx said) {
		hear(late -> fight.hear(said, said.age() + late));
	}

	@Override
	boolean leave() {
		hear(late -> {
			fight.leave();
			sounds.leave();
		});
		return true;
	}

	@Override
	boolean over() {
		return fight.over();
	}

	@Override
	void end() {
		sounds.end();
	}

	/** Her body is only there to be struck, and the plugin says where. */
	@Override
	void home() {
	}

	/**
	 * Goes by the clock and not by {@code dt}: what the plugin says holds from the moment on at which it comes. After a picture that has
	 * taken long the fight would be ahead of the plugin otherwise.
	 */
	@Override
	void play(Scene scene, double dt) {
		this.scene = scene;
		gone(scene);
		for (Heard one : heard) {
			if (one.came - until > TOGETHER) {
				playUntil(one.came);
			}
			one.what.accept(Math.max(0, until - one.came));
		}
		heard.clear();
		playUntil(Hud.now());
		if (fight.over()) {
			sounds.end();
		}
	}

	/** Also when no time has passed, for the plugin may have said something. */
	private void playUntil(double moment) {
		do {
			double dt = Maths.clamp(moment - until, 0, STEP);
			until += dt;
			step(dt);
		} while (moment - until > 1e-9);
	}

	private void step(double dt) {
		Minecraft client = Minecraft.getInstance();
		Entity watching = client.getCameraEntity() == null ? client.player : client.getCameraEntity();
		float partial = client.getDeltaTracker().getGameTimeDeltaPartialTick(true);
		Vec3 feet = inside(watching.getPosition(partial));
		Vec3 eye = inside(watching.getEyePosition(partial));
		Wire.Boss boss = Session.get(Wire.Boss.class);
		double hp = boss == null || boss.max() <= 0 ? 1 : boss.hp() / boss.max();
		// All that the game has stood still over would come at once.
		boolean late = Hud.now() - until > Sounds.LATE;
		fight.step(dt, feet, eye, hp, Settings.calm(), late ? Fight.NOBODY : around);
		if (!late) {
			sounds.step(dt);
		}
	}

	@Override
	public void draw(Scene scene, Draw d, Post post) {
		painter.over(post);
	}

	@Override
	void tick() {
		// Of what there is to strike in here the game knows nothing: it takes such a swing for a miss, and would let none follow for half a second.
		Minecraft.getInstance().missTime = 0;
		LocalPlayer player = Minecraft.getInstance().player;
		if (player != null && !player.isSpectator() && player.isAlive() && !player.isPassenger()) {
			Vec3 by = fight.carried(inside(player.position()), TICK);
			if (by.lengthSqr() > 0) {
				player.move(MoverType.SELF, new Vec3(by.x * room.towardZ() + by.z * room.towardX(), by.y, by.z * room.towardZ() - by.x * room.towardX()));
			}
		}
	}

	/** Where a place in the world is in the room. */
	private Vec3 inside(Vec3 p) {
		return new Vec3(room.roomX(p.x, p.z), p.y - room.floorY(), room.roomZ(p.x, p.z));
	}

	private Vec3 outside(Vec3 p) {
		return new Vec3(room.worldX(p.x, p.z), p.y + room.floorY(), room.worldZ(p.x, p.z));
	}

	private final Fight.Around around = new Fight.Around() {
		@Override
		public void burst(Vec3 at, int n, Burst how) {
			scene.burst(outside(at), n, how);
		}

		@Override
		public void wave(Vec3 at, double radius, Light c, double life, double thick, double bend) {
			scene.wave(outside(at), radius, c).life(life).thick(thick).bend(bend);
		}

		@Override
		public void shake(double strength) {
			scene.shake(strength);
		}

		@Override
		public void cue(Cue cue, Vec3 at, double strength) {
			sounds.cue(cue, at, strength);
		}
	};
}
