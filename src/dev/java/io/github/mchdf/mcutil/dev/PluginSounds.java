package io.github.mchdf.mcutil.dev;

import io.github.mchdf.mcutil.client.Session;
import io.github.mchdf.mcutil.net.Wire;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * The sounds the plugin plays for everybody with what it says of the relics, as docs/relics.md lists them. In a world of
 * one's own, where no plugin is, they are played here, so that the films sound as the game does on the server.
 */
final class PluginSounds {
	/** Of all the crashes of one fall only the first one is heard. */
	private static boolean crashed;

	private PluginSounds() {
	}

	static void init() {
		Session.on(Wire.RelicFx.class, fx -> {
			if (Minecraft.getInstance().hasSingleplayerServer()) {
				hear(fx);
			}
		});
	}

	private static void hear(Wire.RelicFx fx) {
		Vec3 me = player();
		List<Double> n = fx.n();
		switch (fx.relic() + ' ' + fx.act()) {
			case "charge_horn dash" -> play(place(n, 3), SoundEvents.GOAT_HORN_SOUND_VARIANTS.getFirst().value(), .7, 1.5);
			case "charge_horn land" -> play(place(n, 0), SoundEvents.MACE_SMASH_GROUND, .6, 1.2);
			case "gust_rod use" -> play(me, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 1, 1);
			case "echo_shard use" -> play(me, SoundEvents.WARDEN_SONIC_BOOM, .7, 1.3);
			case "echo_shard ring" -> play(me, SoundEvents.AMETHYST_BLOCK_RESONATE, .8, .7 + .1 * n.getFirst());
			case "thorn_shell use" -> play(me, SoundEvents.ARMOR_EQUIP_TURTLE.value(), 1, .8);
			case "thorn_shell block" -> play(me, SoundEvents.SHIELD_BLOCK.value(), .7, 1.5);
			case "blood_tear use" -> play(me, SoundEvents.RESPAWN_ANCHOR_CHARGE, .8, 1.4);
			case "greed_idol use" -> play(place(n, 0), SoundEvents.RESPAWN_ANCHOR_AMBIENT, 1, .6);
			case "greed_idol heal" -> play(me, SoundEvents.AMETHYST_BLOCK_CHIME, 1, .8);
			case "stopped_clock use" -> play(place(n, 0), SoundEvents.BELL_RESONATE, 1, 1.6);
			case "stopped_clock stop" -> play(me, SoundEvents.IRON_TRAPDOOR_CLOSE, .8, .6);
			case "stopped_clock go" -> {
				if (!fx.mobs().isEmpty()) {
					play(of(fx.mobs().getFirst()), SoundEvents.GLASS_BREAK, 1, .7);
				}
			}
			case "lightning_rod strike" -> {
				play(place(n, 1), SoundEvents.LIGHTNING_BOLT_IMPACT, 1.5, .8);
				play(place(n, 1), SoundEvents.LIGHTNING_BOLT_THUNDER, 1, 1.1);
			}
			case "chain_hook throw" -> play(me, SoundEvents.TRIDENT_THROW.value(), .8, .7);
			case "chain_hook hit" -> play(place(n, 0), SoundEvents.CHAIN_PLACE, 1.2, .7);
			case "chain_hook land" -> play(place(n, 0), SoundEvents.CHAIN_BREAK, 1, .8);
			case "tumbling_weight aim" -> play(me, SoundEvents.CHAIN_PLACE, .8, .6);
			case "tumbling_weight fall" -> {
				play(me, SoundEvents.MACE_SMASH_AIR, 1, .6);
				crashed = false;
			}
			case "tumbling_weight crash" -> {
				if (!crashed) {
					crashed = true;
					play(of(fx.mobs().getFirst()), SoundEvents.MACE_SMASH_GROUND, .8, .7);
				}
			}
			case "blood_brush aim" -> play(me, SoundEvents.BRUSH_GENERIC, 1, .6);
			case "blood_brush draw" -> {
				switch (n.getFirst().intValue()) {
					case 0 -> play(me, SoundEvents.EVOKER_CAST_SPELL, 1, .7);
					case 1 -> play(me, SoundEvents.PLAYER_ATTACK_SWEEP, 1, .6);
					default -> fx.mobs().forEach(mob -> play(of(mob), SoundEvents.LIGHTNING_BOLT_IMPACT, .8, .7));
				}
			}
			case "rewind_glass use" -> play(me, SoundEvents.BEACON_DEACTIVATE, 1, 1.6);
			case "rewind_glass land" -> play(place(n, 0), SoundEvents.BEACON_ACTIVATE, .8, 1.7);
			case "puppet_string use" -> play(me, SoundEvents.SPIDER_AMBIENT, .7, 1.8);
			case "puppet_string tie" -> play(of(fx.mobs().getFirst()), SoundEvents.EVOKER_PREPARE_ATTACK, .8, 1.6);
			case "puppet_string swing" -> play(me, SoundEvents.PLAYER_ATTACK_SWEEP, .8, .8);
			case "puppet_string burst" -> play(place(n, 0), SoundEvents.GENERIC_EXPLODE.value(), .8, 1.3);
			case "beating_heart beat" -> play(me, SoundEvents.WARDEN_HEARTBEAT, .8, 1.2 + .1 * n.getFirst());
			case "beating_heart use" -> {
				play(me, SoundEvents.WARDEN_HEARTBEAT, 1.5, .6);
				play(me, SoundEvents.GENERIC_EXPLODE.value(), .7, .8);
			}
			case "torn_map open" -> play(me, SoundEvents.BOOK_PAGE_TURN, 1, .8);
			case "torn_map tear" -> {
				play(me, SoundEvents.BOOK_PAGE_TURN, 1.2, .5);
				play(me, SoundEvents.PORTAL_TRIGGER, .4, 1.8);
			}
			case "torn_map arrive" -> play(place(n, 0), SoundEvents.ENDERMAN_TELEPORT, .7, .7);
			case "black_star throw" -> play(place(n, 0), SoundEvents.ENDER_PEARL_THROW, 1, .5);
			case "black_star open" -> play(place(n, 0), SoundEvents.PORTAL_TRIGGER, .6, 1.4);
			case "black_star burst" -> play(place(n, 0), SoundEvents.GENERIC_EXPLODE.value(), 1, .6);
			default -> {
			}
		}
	}

	private static Vec3 player() {
		return Minecraft.getInstance().player.position();
	}

	private static Vec3 of(int mob) {
		Entity entity = Minecraft.getInstance().level.getEntity(mob);
		return entity == null ? player() : entity.position();
	}

	private static Vec3 place(List<Double> n, int from) {
		return new Vec3(n.get(from), n.get(from + 1), n.get(from + 2));
	}

	static void play(Vec3 at, SoundEvent sound, double volume, double pitch) {
		Minecraft.getInstance().level.playLocalSound(at.x, at.y, at.z, sound, SoundSource.MASTER, (float) volume, (float) pitch, false);
	}
}
