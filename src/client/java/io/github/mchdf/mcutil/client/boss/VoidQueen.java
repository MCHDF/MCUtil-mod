package io.github.mchdf.mcutil.client.boss;

import io.github.mchdf.mcutil.net.Wire;

/**
 * 공허의 여왕: a strip of space behind engraved glass, with the black sun for a head. No part of her is a mob's, so she is not
 * put together like the others but painted by herself, see {@link Eclipse}.
 */
final class VoidQueen implements Look {
	/** The words stand so far from her eye. */
	private static final double NAME = 60;

	/** The numbers of the colours the words have: the name, what matters most, everything else and the rim around them. */
	private enum Tone {
		NIGHT(8, 9, 9, 0), DARK(4, 4, 4, 0), HOT(19, 19, 19, 10), DAY(18, 19, 18, 10), FADED(6, 6, 6, 0);

		private final int name;
		private final int strong;
		private final int text;
		private final int rim;

		Tone(int name, int strong, int text, int rim) {
			this.name = 0xFF000000 | Eclipse.COLORS[name];
			this.strong = 0xFF000000 | Eclipse.COLORS[strong];
			this.text = 0xFF000000 | Eclipse.COLORS[text];
			this.rim = 0xFF000000 | Eclipse.COLORS[rim];
		}
	}

	@Override
	public Brush brush(Sheet on, boolean awakened) {
		return new Eclipse(on);
	}

	/** The words follow the front of colour that runs out from her eye. */
	private static Tone tone(Moment s) {
		if (!s.awake) {
			return Tone.NIGHT;
		}
		if (s.dead >= 0) {
			return Eclipse.back(s.dead) > NAME ? Tone.DAY : Tone.FADED;
		}
		double passed = Eclipse.passed(NAME);
		return s.woke < Eclipse.DARK * .71 ? Tone.NIGHT : s.woke < passed ? Tone.DARK : s.woke < passed + 200 ? Tone.HOT : Tone.DAY;
	}

	@Override
	public Words words(Wire.Boss boss, Moment s) {
		Tone tone = tone(s);
		boolean awake = s.awake && tone != Tone.NIGHT;
		String phase = awake ? "각성 페이즈" : boss.phase() > 1 ? Math.min(boss.phase(), boss.phases() - 1) + " 페이즈" : "";
		boolean chance = boss.stunned() > 0;
		return new Words(awake ? "각성한" : "", boss.name(), boss.enraged() ? "광폭화" : phase, !s.awake && boss.stagger() >= 0, chance, "",
				new Words.Hues(tone.name, tone.text, boss.enraged() || s.awake ? tone.strong : tone.name, chance ? tone.strong : tone.name, tone.name, tone.rim));
	}

	/** The point of the left one of her eight blades. */
	@Override
	public int faceLeft(boolean awakened) {
		return -10;
	}

	/** The colours of the awakening go back into her eye first. */
	@Override
	public double wordsStay(boolean awake) {
		return awake ? 1000 : Look.super.wordsStay(false);
	}

	@Override
	public double barStays(boolean awake) {
		return awake ? Eclipse.HOME + 60 : Look.super.barStays(false);
	}
}
