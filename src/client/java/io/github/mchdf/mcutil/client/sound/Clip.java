package io.github.mchdf.mcutil.client.sound;

import io.github.mchdf.mcutil.MCUtil;
import java.util.Locale;
import net.minecraft.resources.Identifier;

/**
 * The recordings the mod's sounds are put together from. All of them are the game's own: {@code sounds.json} only names
 * them. Where it has several under one name they are alike, and the game picks one of them each time. The mod brings no
 * sound of its own.
 *
 * <p>There are noises only, no instruments: what they make up are sound effects, never a tune.
 */
public enum Clip {
	// Of the heart.
	LUB, DUB, THUD,
	// Blows: the heaviest first.
	SMASH, SMASH_AIR, EXPLOSION, SONIC_BOOM, SHOT, GUST, GOLEM_HIT, RAVAGER_STEP, GOLEM_STEP, STRONG_HIT, KNOCK, CRIT,
	FALL, FLESH_HIT,
	// Beasts.
	HOOF, SNORT, HORSE_BREATH, HOGLIN, WARDEN_ROAR, WARDEN_STEP, RAM, HORN_BREAK, RAVAGER_BITE, SNIFF, VOICE_YES, SPIDER_STEP, FANGS,
	RAVAGER_ROAR, RAVAGER_SNORT, BRUTE_ANGRY, BRUTE_SNORT,
	// Air.
	/** Air drawn in for {@link #INHALING} seconds, then cut off. */
	INHALE,
	BREATH, BREEZE, UPDRAFT, RIPTIDE, FLAP, SAIL, SWEEP, THROW, CAST, RETURN, OMEN,
	// Out of the ground.
	EMERGE, LONG_DIG, BASALT, ROCK, ROCK_PLACE, DRIPSTONE, GRAVEL, SAND, SOUL_SAND, BRUSHED, POT, SHARDS, CRACK,
	// Iron and gold.
	CHAIN, CHAINMAIL, LINK, COINS, SPAWNER, LANTERN, HEAVY_CORE, IRON_HIT, IRON_TRAPDOOR, IRON_DOOR_OPEN, LOCK,
	TRIDENT_GROUND, SHIELD, PIERCE, GRIND, CRANK, RATCHET, REEL, CROSSBOW, GATE, GATE_CLOSE,
	// Wood, leaves and bones.
	WOOD, LOG, WOOD_BREAK, WOOD_HIT, WOOD_CLICK, CHEST, SHUTTER, CREAK, CREAKING, CREAKING_TWITCH, CREAKING_FREEZE, STEM,
	BRANCH, BRANCH_PLACE, THORN_HURT, BAMBOO, LEAVES, LEAF_LITTER, ARROW, BONE, BONE_STEP,
	// Threads, cloth and paper.
	LEASH, UNLEASH, SNAP, BOW, WEB, LEATHER, CLOTH_EQUIP, STRIP, SHEAR, CUT, QUILL,
	// Wet.
	SQUISH, SMALL_SQUISH, SPLAT, SPLASH, SQUIRT, MUD, FROGSPAWN, INK, BOTTLE, BRUSHING, RESIN, SCULK, SCULK_CLICK,
	SHULKER_CLOSE, EGG_CRACK, EGG_BREAK,
	// Ice, fire and lightning.
	GLASS, FREEZE, SNOW, SNOW_BREAK, STRAY, BLAZE_BREATH, NETHER_BRICKS,
	/** Grows for {@link #CHARGING} seconds, then is cut off. */
	CHARGE,
	FUSE, FIZZ, TWINKLE, IGNITE, FLAME, LAVA, ROCKET, THUNDER,
	// Of the swamp and whoever lives in it.
	BUBBLES, BUBBLE_POP, SIMMER, WADE, HEAVY_SPLASH, DRIP, DRIPPING, OOZE, MAGMA_JUMP, LAVA_POP, BOGGED, CACKLE, WITCH, BREW, CRACKLE,
	// Small things put down.
	PUT,
	// Of the void: its air, what is far away in it, and what draws in or bursts.
	VOID_AIR, THIN_AIR, FAR_THUNDER, HEAVE, ROLL, DRAUGHT, RAIN, BLAST, SEAR,
	/** Grows for {@link #SWALLOWING} seconds, then is cut off. It has no place, but is heard all round. */
	MAELSTROM,
	// Of the void: heavy glass, splinters and blades.
	SPIKE, SPLIT, CRUNCH, SHATTER, PANE, SPLINTERS, RUBBLE, SPEAR, SPEAR_HIT, LUNGE, HEART_HIT, BOX_OPEN,
	/** Slides for {@link #SHUTTING} seconds, then shuts. */
	BOX_SHUT;

	/** At its own pitch, how long this one grows until it is cut off. */
	public static final double INHALING = .79;
	public static final double CHARGING = 1.59;
	public static final double SWALLOWING = 3.9;
	/** At its own pitch, how long it takes until the blow comes. */
	public static final double SHUTTING = .40;

	final Identifier id = MCUtil.id(name().toLowerCase(Locale.ROOT));
}
