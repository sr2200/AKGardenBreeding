package com.akf.garden.core.fitness;

import com.akf.garden.core.appearance.Traits.Size;

import java.util.random.RandomGenerator;

/**
 * 適合度の効き方（設計書 4.5.3）。
 *
 * <table>
 *   <tr><th>適合度</th><th>育つ速さ</th><th>咲いた時</th><th>種の数</th></tr>
 *   <tr><td>80〜100</td><td>1.5倍</td><td>色が冴え、大きさが1段上がることがある</td><td>2〜3個</td></tr>
 *   <tr><td>50〜79</td><td>ふつう</td><td>ふつう</td><td>1〜2個</td></tr>
 *   <tr><td>20〜49</td><td>0.5倍</td><td>色がくすむ</td><td>0〜1個</td></tr>
 *   <tr><td>0〜19</td><td>0.25倍</td><td>咲かないことがある</td><td>0個</td></tr>
 * </table>
 */
public final class FitnessEffect {
	/** 適合度が分からない時の値（「合う」50〜79 の中）。 */
	public static final int NEUTRAL = 65;

	/** 丈夫さがこれ以上だと、花が小さくなりやすい（設計書 4.2.2）。 */
	public static final int TOUGH_HARDINESS = 5;

	private FitnessEffect() {
	}

	/** 受粉1回でできる種の数：80 以上 2〜3個、50 以上 1〜2個、20 以上 0〜1個、20 未満 0個。 */
	public static int seedCount(int fitness, RandomGenerator random) {
		return seedCount(fitness, 0, random);
	}

	/** 種の数から {@code penalty}（近交で弱った分、設計書 4.7.2）を引く。0 より少なくはならない。 */
	public static int seedCount(int fitness, int penalty, RandomGenerator random) {
		int n;
		if (fitness >= 80) n = 2 + random.nextInt(2);
		else if (fitness >= 50) n = 1 + random.nextInt(2);
		else if (fitness >= 20) n = random.nextInt(2);
		else n = 0;
		return Math.max(0, n - Math.max(0, penalty));
	}

	/**
	 * 種の数（{@link #seedCount(int, int, RandomGenerator)}）。{@code strength}（0〜1。設定の「適合度の効きの強さ」）の割合でだけ
	 * 適合度で決め、残りは「合う」（{@link #NEUTRAL}）の数にする。1 なら今までと同じ。
	 */
	public static int seedCount(int fitness, int penalty, double strength, RandomGenerator random) {
		if (strength < 1 && random.nextDouble() >= Math.max(0, strength)) fitness = NEUTRAL;
		return seedCount(fitness, penalty, random);
	}

	/**
	 * 育つ速さの倍率（{@link #growthMultiplier(int)}）を、{@code strength}（0〜1）の強さで効かせる。0 なら適合度で変わらない（1倍）。
	 */
	public static double growthMultiplier(int fitness, double strength) {
		double s = Double.isNaN(strength) ? 1 : Math.max(0, Math.min(1, strength));
		return 1 + (growthMultiplier(fitness) - 1) * s;
	}

	/** 育つ速さの倍率。 */
	public static double growthMultiplier(int fitness) {
		return switch (FitnessClass.of(fitness)) {
			case GOOD -> 1.5;
			case FAIR -> 1.0;
			case LOW -> 0.5;
			case POOR -> 0.25;
		};
	}

	/** つぼみから咲く時に、咲かずに止まるか（とても合わない時は半分の確率で咲かない）。 */
	public static boolean failsToBloom(int fitness, RandomGenerator random) {
		return FitnessClass.of(fitness) == FitnessClass.POOR && random.nextBoolean();
	}

	/**
	 * 咲いた時の大きさ：よく合う時は 1/3 の確率で1段上がり、丈夫さ（足し算）が {@link #TOUGH_HARDINESS} 以上なら
	 * 1/2 の確率で1段下がる（設計書 4.2.2・4.5.3）。
	 */
	public static Size bloomSize(Size base, int fitness, int hardiness, RandomGenerator random) {
		int step = 0;
		if (FitnessClass.of(fitness) == FitnessClass.GOOD && random.nextInt(3) == 0) step++;
		if (hardiness >= TOUGH_HARDINESS && random.nextBoolean()) step--;
		Size[] sizes = Size.values();
		return sizes[Math.max(0, Math.min(sizes.length - 1, base.ordinal() + step))];
	}

	/**
	 * 花びらの色（0xRRGGBB）を適合度で変える：よく合う時は冴え（鮮やかさ 1.2倍）、合わない時はくすむ（灰色へ 35%、
	 * とても合わない時は 50% 寄せる）。
	 */
	public static int tint(int rgb, int fitness) {
		double amount = switch (FitnessClass.of(fitness)) {
			case GOOD -> -0.2;
			case FAIR -> 0;
			case LOW -> 0.35;
			case POOR -> 0.5;
		};
		if (amount == 0) return rgb & 0xFFFFFF;
		int r = rgb >> 16 & 0xFF, g = rgb >> 8 & 0xFF, b = rgb & 0xFF;
		double gray = 0.299 * r + 0.587 * g + 0.114 * b;
		return channel(r, gray, amount) << 16 | channel(g, gray, amount) << 8 | channel(b, gray, amount);
	}

	private static int channel(int c, double gray, double amount) {
		return (int) Math.round(Math.max(0, Math.min(255, c + (gray - c) * amount)));
	}
}
