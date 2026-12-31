package io.github.mchdf.mcutil.client.entrance;

import io.github.mchdf.mcutil.client.Session;
import io.github.mchdf.mcutil.client.fx.Effects;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Stage;
import io.github.mchdf.mcutil.client.gui.Hud;
import io.github.mchdf.mcutil.client.queen.Painter;
import io.github.mchdf.mcutil.net.QueenActs;
import io.github.mchdf.mcutil.net.Wire;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import org.jspecify.annotations.Nullable;

/**
 * The bosses' appearances. The plugin says which boss comes where and how long that may take; what there is to see of it is
 * the {@link Entrance} of that boss. What the room has turned into stays until the fight is over.
 */
public final class Entrances {
	/** By the plugin's boss id ({@code BossType}). A boss without a scene of its own just stands there, as it always did. */
	private static final Map<String, Supplier<Entrance>> ALL = new HashMap<>();
	/** The room turns back from the middle outwards, so many blocks a second, and what was built sinks in so many seconds. */
	private static final double BACK = 9;
	private static final double SINK = 1.4;

	static {
		ALL.put("bog_archer", BogArcher::new);
		ALL.put("sand_king", SandKing::new);
		ALL.put("slime_lord", SlimeLord::new);
		ALL.put("gale_caster", GaleCaster::new);
		ALL.put("swamp_witch", SwampWitch::new);
		ALL.put("frost_hunter", FrostHunter::new);
		ALL.put("raid_chief", RaidChief::new);
		ALL.put("fang_priest", FangPriest::new);
		ALL.put("bastion_champion", BastionChampion::new);
		ALL.put("flame_watcher", FlameWatcher::new);
		ALL.put("black_knight", BlackKnight::new);
		ALL.put("pale_tree", PaleTree::new);
		ALL.put("deep_warden", DeepWarden::new);
		ALL.put(QueenActs.ID, VoidQueen::new);
	}

	/** A room that a boss has changed. */
	private static final class Room {
		private final ClientLevel level;
		private final Entrance entrance;
		private final Things things;
		private double stepped = Session.came();
		private double left = Double.POSITIVE_INFINITY;

		private Room(ClientLevel level, Entrance entrance, Place place) {
			this.level = level;
			this.entrance = entrance;
			things = new Things(place);
		}
	}

	private static @Nullable Room room;
	private static double barAt = Double.NEGATIVE_INFINITY;

	private Entrances() {
	}

	public static void init() {
		Painter.init();
		Session.on(Wire.Entrance.class, Entrances::hear);
		Session.on(Wire.BossAct.class, said -> {
			if (room != null && said.id() != null) {
				room.entrance.hear(said);
			}
		});
		Session.on(Wire.BossFx.class, said -> {
			if (room != null && said.id() != null) {
				room.entrance.hear(said);
			}
		});
		Session.onLeave(Entrances::clear);
		ClientTickEvents.END_CLIENT_TICK.register(client -> tick());
		LevelRenderEvents.COLLECT_SUBMITS.register(Entrances::draw);
	}

	/** When the boss's bar is to come up, on the clock of {@link Hud#now}; long ago if nothing speaks against it now. */
	public static double barAt() {
		return barAt;
	}

	/** How many seconds the scene of a boss is written for, 0 if it has none. */
	public static double seconds(String id) {
		Supplier<Entrance> scene = ALL.get(id);
		return scene == null ? 0 : scene.get().length;
	}

	private static void hear(Wire.Entrance said) {
		Supplier<Entrance> scene = said.id() == null ? null : ALL.get(said.id());
		if (said.id() == null) {
			leave();
			return;
		}
		clear();
		ClientLevel level = Minecraft.getInstance().level;
		if (scene == null || level == null || Minecraft.getInstance().player == null || said.bodies() == null || said.bodies().isEmpty()) {
			return;
		}
		Entrance entrance = scene.get();
		Place place = new Place(said);
		entrance.prepare(level, place, said);
		room = new Room(level, entrance, place);
		if (said.age() < said.seconds()) {
			barAt = Session.came() + said.seconds() - said.age() - entrance.bar();
		}
		if (said.age() < said.seconds() || entrance.after == Double.POSITIVE_INFINITY) {
			Effects.start(entrance, Minecraft.getInstance().player.getId());
		}
	}

	/** The fight is over: the room becomes itself again. */
	private static void leave() {
		barAt = Double.NEGATIVE_INFINITY;
		if (room != null && room.left == Double.POSITIVE_INFINITY) {
			room.left = Hud.now();
			if (!room.entrance.leave()) {
				Effects.stop(room.entrance);
			}
			room.entrance.terrain.back(cell -> cell.from(0, 0) / BACK + cell.other(5) * .3);
		}
	}

	private static void clear() {
		barAt = Double.NEGATIVE_INFINITY;
		if (room != null) {
			Effects.stop(room.entrance);
			room.entrance.end();
			if (room.level == Minecraft.getInstance().level) {
				room.entrance.terrain.undo();
			}
			forget();
		}
	}

	private static void tick() {
		if (room == null) {
			return;
		}
		if (room.level != Minecraft.getInstance().level) {
			room.entrance.end();
			forget();
			barAt = Double.NEGATIVE_INFINITY;
			return;
		}
		// One that has to put something away first goes on until then, and another boss that comes has to break it off.
		if (Effects.plays(room.entrance)) {
			room.entrance.tick();
		} else if (room.entrance.terrain.over() && Hud.now() > room.left + SINK) {
			forget();
		}
	}

	private static void forget() {
		if (room.entrance.breach != null) {
			room.entrance.breach.close();
		}
		room = null;
	}

	private static void draw(LevelRenderContext context) {
		if (room == null || room.level != Minecraft.getInstance().level) {
			return;
		}
		double now = Hud.now();
		room.entrance.terrain.step(Maths.clamp(now - room.stepped, 0, 5) * room.entrance.pace(), true);
		room.stepped = now;
		double there = 1 - Maths.ease((now - room.left) / SINK);
		room.things.begin(context);
		room.entrance.terrain.draw(room.things);
		if (there > 0) {
			room.entrance.build(room.things, room.entrance.time(), there);
			stage(context, there);
		}
	}

	private static void stage(LevelRenderContext context, double there) {
		Entrance entrance = room.entrance;
		if (entrance.inlay != null || entrance.breach != null) {
			Stage stage = Stage.open(context.levelState().cameraRenderState, entrance.place.spot, entrance.place.right, entrance.place.ahead);
			if (stage != null) {
				entrance.stage(stage, there);
				stage.close();
			}
		}
	}
}
