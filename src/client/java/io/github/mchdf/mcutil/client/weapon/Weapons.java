package io.github.mchdf.mcutil.client.weapon;

import io.github.mchdf.mcutil.client.Session;
import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Effect;
import io.github.mchdf.mcutil.client.fx.Effects;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.net.Wire;
import java.util.Objects;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The five dungeon weapons: draws what the plugin says they do (docs/weapons.md) and what is to be seen without it. */
public final class Weapons {
	private Weapons() {
	}

	public static void init() {
		Shine.init();
		Session.on(Wire.WeaponFx.class, Weapons::hear);
		ClientTickEvents.END_CLIENT_TICK.register(Weapons::tick);
		Session.onLeave(() -> {
			Swings.clear();
			Flights.clear();
			CannonCharge.clear();
		});
	}

	private static void tick(Minecraft client) {
		if (client.level == null || !Session.playing()) {
			return;
		}
		Flights.look(client.level);
		for (Player player : client.level.players()) {
			Weapon weapon = Using.weapon(player);
			if (weapon != null) {
				hold(player.getId(), weapon);
			}
		}
	}

	private static void hold(int who, Weapon weapon) {
		switch (weapon.family()) {
			case BOW -> begin(who, new BowDraw(weapon));
			case TRIDENT -> begin(who, new TridentRaise(weapon));
			case RESONANCE -> begin(who, new CannonCharge(weapon));
			default -> {
			}
		}
	}

	private static void begin(int who, Effect effect) {
		if (Effects.find(effect.getClass(), who) == null) {
			Effects.start(effect, who);
		}
	}

	private static void hear(Wire.WeaponFx fx) {
		Weapon weapon = Weapon.of(fx.family(), fx.tier());
		if (weapon == null) {
			return;
		}
		switch (fx.act()) {
			case "shot" -> {
				boolean full = fx.n().getFirst() >= 1;
				Flights.expect(fx.mobs().getFirst(), new ArrowFlight(fx.who(), weapon, full));
				if (full) {
					Strike.play(fx.who(), strike -> Bow.loose(strike, weapon));
				}
			}
			case "thrown" -> {
				Flights.expect(fx.mobs().getFirst(), new TridentFlight(fx.who(), weapon));
				Strike.play(fx.who(), strike -> Trident.leave(strike, weapon));
			}
			case "charge" -> CannonCharge.need(fx.who(), fx.n().get(0), fx.n().get(1));
			case "wave", "echo" -> {
				Vec3 end = place(fx, 0).add(place(fx, 3).scale(fx.n().get(6)));
				Strike.play(fx.who(), strike -> Cannon.fire(strike, weapon, end, fx.act().equals("echo"), fx.n().get(7)));
			}
			default -> {
				if (weapon.family() == Family.BOW || weapon.family() == Family.TRIDENT) {
					land(fx);
				}
				Strike.play(fx.who(), strike -> strike(strike, weapon, fx));
			}
		}
	}

	/** An arrow or a trident that does not go on behind the mob it has hit has ended its flight. */
	private static void land(Wire.WeaponFx fx) {
		if (fx.act().equals("hit") && fx.mobs().size() > 1 && fx.n().get(6) < 1) {
			ArrowFlight.strike(fx.mobs().get(1), place(fx, 3));
			TridentFlight.strike(fx.mobs().get(1));
		}
	}

	/** Something that happens to a mob. */
	private static void strike(Strike strike, Weapon weapon, Wire.WeaponFx fx) {
		Scene scene = strike.scene();
		Body mob = scene.body(fx.mobs().getFirst());
		if (fx.act().equals("chain")) {
			chain(strike, mob, fx);
			return;
		}
		if (mob == null) {
			return;
		}
		switch (fx.act()) {
			case "hit" -> hit(strike, weapon, mob, fx);
			case "echo_hit" -> Cannon.hit(strike, weapon, mob, place(fx, 0), true);
			case "fire" -> Traits.fire(scene, mob, fx.n().getFirst());
			case "bleed" -> Traits.bleed(scene, mob, fx.n().getFirst());
			case "bled" -> Traits.bled(scene, mob);
			case "frost" -> Traits.frost(scene, mob, fx.n().getFirst());
			case "push" -> Traits.push(scene, mob, place(fx, 0));
			case "execute" -> Traits.execute(strike, mob);
			case "drain" -> Traits.drain(strike, mob);
			default -> {
			}
		}
	}

	/** 연쇄 번개 also leaps from a mob that it has killed, or that is already gone: then from the place the message gives. */
	private static void chain(Strike strike, @Nullable Body first, Wire.WeaponFx fx) {
		Scene scene = strike.scene();
		if (first == null && fx.n().size() < 3) {
			return;
		}
		Supplier<Vec3> from = first == null ? () -> place(fx, 0) : Traits.chest(scene, first);
		Traits.chain(strike, from, fx.mobs().stream().skip(1).map(scene::body).filter(Objects::nonNull).toList());
	}

	private static void hit(Strike strike, Weapon weapon, Body mob, Wire.WeaponFx fx) {
		Vec3 direction = place(fx, 0);
		boolean flown = fx.mobs().size() > 1;
		switch (weapon.family()) {
			case SWORD -> Sword.hit(strike, weapon, mob, direction);
			case AXE -> Axe.hit(strike, weapon, mob, direction);
			case TRIDENT -> {
				if (flown) {
					Trident.hitThrown(strike, weapon, mob, direction, place(fx, 3));
				} else {
					Trident.hit(strike, weapon, mob, direction);
				}
			}
			case BOW -> {
				if (flown) {
					Bow.hit(strike, weapon, mob, direction, place(fx, 3), fx.n().get(6) >= 1);
				}
			}
			case RESONANCE -> Cannon.hit(strike, weapon, mob, direction, false);
		}
	}

	/** Three of the message's numbers, as a place or a direction. */
	private static Vec3 place(Wire.WeaponFx fx, int from) {
		return new Vec3(fx.n().get(from), fx.n().get(from + 1), fx.n().get(from + 2));
	}
}
