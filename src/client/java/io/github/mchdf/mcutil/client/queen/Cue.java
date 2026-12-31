package io.github.mchdf.mcutil.client.queen;

/** What makes a sound in the fight and is not said by the clock of an act alone. */
public enum Cue {
	/** A plate of her dress, or a crystal of the crown, comes to its place. */
	PLATE, CROWN,
	/** Some plates break off; the strength says how many. */
	BREAK,
	/** A crystal sets out, strikes the floor, crumbles, flies back, and hits her. */
	DROP, STRIKE, CRUMBLE, BACK, HURT,
	/** The box bursts, from outside or because it has crushed somebody. */
	BOX,
	/** The open heart is struck. */
	HEART,
	/** Awake: a blade locks, she strikes, a crystal stands on the floor. */
	BLADE, BEAT, POST,
	/** A petal is struck back, or hits somebody; a star comes down. */
	PETAL_BACK, PETAL, STAR
}
