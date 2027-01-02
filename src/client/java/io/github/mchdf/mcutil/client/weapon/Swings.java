package io.github.mchdf.mcutil.client.weapon;

import io.github.mchdf.mcutil.client.Session;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

/**
 * The swings of all players' melee weapons. They are drawn as soon as the game shows the arm moving, without waiting
 * for the server to say whether it hit. One that comes before the weapon has nearly recovered is not drawn, just as
 * the plugin counts a hit from it for less.
 */
public final class Swings {
	/** The plugin's {@code WeaponArsenal.FX_GAUGE}. */
	private static final double RECOVERED = .8;
	private static final double TICKS = 20;

	private static final class Arm {
		private int last = Integer.MIN_VALUE;
		private int side = -1;
	}

	private static final Map<Integer, Arm> ARMS = new HashMap<>();

	private Swings() {
	}

	/** Somebody swings what is in their right hand. */
	public static void begin(LivingEntity who) {
		if (!(who instanceof Player) || !Session.playing()) {
			return;
		}
		Weapon weapon = Weapon.of(who.getMainHandItem());
		if (weapon == null || weapon.family() == Family.DAGGER || weapon.family() == Family.RESONANCE) {
			return;
		}
		Arm arm = ARMS.computeIfAbsent(who.getId(), id -> new Arm());
		double rest = TICKS / Math.max(.1, who.getAttributeValue(Attributes.ATTACK_SPEED));
		if (arm.last <= who.tickCount && who.tickCount < arm.last + rest * RECOVERED) {
			return;
		}
		arm.last = who.tickCount;
		arm.side = -arm.side;
		int side = arm.side;
		Strike.play(who.getId(), strike -> {
			strike.side = side;
			switch (weapon.family()) {
				case SWORD -> Sword.swing(strike, weapon);
				case AXE -> Axe.swing(strike, weapon);
				default -> Trident.thrust(strike, weapon);
			}
		});
	}

	static void clear() {
		ARMS.clear();
	}
}
