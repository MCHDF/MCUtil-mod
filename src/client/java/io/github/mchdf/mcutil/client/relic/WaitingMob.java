package io.github.mchdf.mcutil.client.relic;

import static io.github.mchdf.mcutil.client.fx.Maths.TAU;
import static io.github.mchdf.mcutil.client.fx.Maths.chance;
import static io.github.mchdf.mcutil.client.fx.Maths.rnd;

import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Room;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntitySpawnRequest;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** A mob of a fight that has not begun, as 꿰뚫는 눈 shows it: only seen, walking up and down where the fight will find it. */
final class WaitingMob {
	private static final double PACE = .7;
	private static final double LEASH = 1.5;
	/** As the plugin makes them. */
	private static final float ELITE_SIZE = 1.15f;
	/** Far from the numbers of the level's own entities. */
	private static int nextId = Integer.MIN_VALUE;
	private final Mob mob;
	private final Vec3 home;
	private final boolean elite;
	private final boolean walks;
	private Vec3 feet;
	private double yaw = rnd(0, TAU);
	private double walked = rnd(0, TAU);
	private double age = rnd(0, 60);

	private WaitingMob(Mob mob, Vec3 home, boolean elite) {
		this.mob = mob;
		this.home = home;
		this.elite = elite;
		feet = home;
		mob.setId(nextId++);
		ItemStack weapon = new ItemStack(weapon(mob));
		walks = !weapon.is(Items.BOW);
		mob.setItemSlot(EquipmentSlot.MAINHAND, weapon);
		if (mob instanceof AbstractPiglin piglin) {
			piglin.setImmuneToZombification(true);
		} else if (mob instanceof Hoglin hoglin) {
			hoglin.setImmuneToZombification(true);
		}
	}

	/** Null for a type this game does not know. */
	static @Nullable WaitingMob of(String type, Vec3 home, boolean elite) {
		ClientLevel level = Minecraft.getInstance().level;
		return BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.parse(type))
				.map(kind -> kind.create(level, new EntitySpawnRequest(EntitySpawnReason.LOAD, true)))
				.map(entity -> entity instanceof Mob mob ? new WaitingMob(mob, home, elite) : null).orElse(null);
	}

	/** What the plugin and the game give a mob of this type, which only comes with the mob itself. */
	private static Item weapon(Mob mob) {
		return switch (BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getPath()) {
			case "skeleton", "bogged", "illusioner" -> Items.BOW;
			case "wither_skeleton" -> Items.STONE_SWORD;
			case "piglin_brute" -> Items.GOLDEN_AXE;
			default -> Items.AIR;
		};
	}

	void step(double dt) {
		age += dt;
		if (chance(.4, dt)) {
			yaw = rnd(0, TAU);
		}
		if (!walks) {
			return;
		}
		Vec3 next = Maths.add(feet, Maths.look(yaw, 0), PACE * dt);
		mob.setPos(next);
		if (next.distanceTo(home) > LEASH || !mob.level().noBlockCollision(mob, mob.getBoundingBox())) {
			yaw = rnd(0, TAU);
			mob.setPos(feet);
			return;
		}
		feet = next;
		walked += dt * 4;
	}

	Room.Guest guest() {
		mob.setPos(feet);
		return new Room.Guest(mob, feet, this::stand);
	}

	private void stand(LivingEntityRenderState state) {
		state.bodyRot = (float) (yaw / Maths.RAD - 180);
		state.yRot = 0;
		state.xRot = 0;
		state.ageInTicks = (float) (age * 20);
		state.walkAnimationPos = (float) (walked * 2);
		state.walkAnimationSpeed = walks ? .5f : 0;
		state.scale = elite ? ELITE_SIZE : 1;
	}
}
