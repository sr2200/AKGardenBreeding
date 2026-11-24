package com.akf.garden.core.fitness;

/**
 * 環境の値（設計書 4.5.1）：植わっている所の暑さ・寒さ・乾き・湿り・明るさ。どれも 0〜6。
 * 暑さと寒さ、乾きと湿りは、どちらか片方だけが 0 より大きくなる。
 *
 * @param light 明るさ（6 がいちばん明るい）。日陰の遺伝子が要るのは {@code 6 - light} の分
 */
public record Environment(int heat, int cold, int dry, int wet, int light) {
	public static final int MAX = 6;

	/** 暖かくも寒くもなく、乾いても湿ってもいない、明るい所。 */
	public static final Environment MILD = new Environment(0, 0, 0, 0, MAX);

	public Environment {
		heat = clamp(heat);
		cold = clamp(cold);
		dry = clamp(dry);
		wet = clamp(wet);
		light = clamp(light);
	}

	static int clamp(int v) {
		return Math.max(0, Math.min(MAX, v));
	}

	/** その適応がどれだけ要るか（0〜6）。日陰は暗いほど要る。 */
	public int need(Adaptation adaptation) {
		return switch (adaptation) {
			case HEAT -> heat;
			case COLD -> cold;
			case DRY -> dry;
			case WET -> wet;
			case SHADE -> MAX - light;
		};
	}

	/**
	 * 読み取った値から環境の値を出す（設計書 4.5.1）。読み取り（バイオーム・光・水・土）は Minecraft 側で行う。
	 *
	 * <ul>
	 *   <li>暑さ・寒さ：バイオームの気温。0.8 より上は 0.2 ごとに暑さ +1、0.6 より下は 0.12 ごとに寒さ +1。
	 *       海面より {@code heightStart} 上から、{@code heightStep} ごとに寒さ +1。温室は寒さを {@code greenhouse} 下げる（暑くはしない）</li>
	 *   <li>乾き・湿り：バイオームの雨の多さ。0.4 より下は乾き、0.8 より上は湿り。近くの水で湿り +{@code water}、
	 *       湿った土で湿り +{@code soil}、砂の混じった土で乾き +{@code soil}（片方が増えると、もう片方が減る）</li>
	 *   <li>明るさ：空の光と、ブロックの光から 2 を引いた値の大きい方（0〜15）を 0〜6 に直す。空の光が無い所はブロックの光だけ</li>
	 * </ul>
	 */
	public static Environment of(Factors f, Settings s) {
		double heatRaw = f.temperature > 0.8 ? (f.temperature - 0.8) / 0.2 : 0;
		double coldRaw = f.temperature < 0.6 ? (0.6 - f.temperature) / 0.12 : 0;
		if (f.heightAboveSea > s.heightStart && s.heightStep > 0) coldRaw += (double) (f.heightAboveSea - s.heightStart) / s.heightStep;
		double warm = heatRaw - coldRaw;
		if (f.greenhouse && warm < 0) warm = Math.min(0, warm + s.greenhouse);

		double wetRaw = f.downfall > 0.8 ? (f.downfall - 0.8) * 20 : 0;
		double dryRaw = f.downfall < 0.4 ? (0.4 - f.downfall) * 13 : 0;
		double moist = wetRaw - dryRaw;
		if (f.waterNearby) moist += s.water;
		moist += switch (f.soil) {
			case MOIST -> s.soil;
			case SANDY -> -s.soil;
			case NORMAL -> 0;
		};

		int blockLight = Math.max(0, f.blockLight - 2);
		int raw = f.hasSkyLight ? Math.max(f.skyLight, blockLight) : blockLight;
		int light = (int) Math.round(Math.max(0, Math.min(15, raw)) * MAX / 15.0);

		return new Environment(round(warm), round(-warm), round(-moist), round(moist), light);
	}

	private static int round(double v) {
		return v <= 0 ? 0 : clamp((int) Math.round(v));
	}

	/** 土の種類（設計書 5.1）。 */
	public enum Soil {
		NORMAL, MOIST, SANDY
	}

	/**
	 * 読み取った値。
	 *
	 * @param temperature    バイオームの気温（バニラの値。平原 0.8、砂漠 2.0、雪原 0.0 など）
	 * @param downfall       バイオームの雨の多さ（0〜1。砂漠 0、平原 0.4、沼 0.9）
	 * @param heightAboveSea 海面からの高さ（ブロック）
	 * @param waterNearby    近くに水があるか
	 * @param soil           土の種類
	 * @param skyLight       空の光（0〜15。時刻で変わらない値）
	 * @param blockLight     ブロックの光（0〜15）
	 * @param hasSkyLight    空の光がある世界か（ネザー・エンドは無い）
	 * @param greenhouse     温室の中か
	 */
	public record Factors(double temperature, double downfall, int heightAboveSea, boolean waterNearby, Soil soil,
						  int skyLight, int blockLight, boolean hasSkyLight, boolean greenhouse) {
		public Factors {
			if (soil == null) soil = Soil.NORMAL;
		}
	}

	/**
	 * 環境の値の出し方の数（設計書 8.2）。
	 *
	 * @param water       近くの水で増える湿り（既定 1）
	 * @param soil        湿った土・砂の混じった土で変わる湿り・乾き（既定 2）
	 * @param greenhouse  温室で下がる寒さ（既定 2）
	 * @param heightStart 寒くなり始める、海面からの高さ（既定 48）
	 * @param heightStep  寒さが 1 上がる高さ（既定 32）
	 */
	public record Settings(int water, int soil, int greenhouse, int heightStart, int heightStep) {
		public static final Settings DEFAULT = new Settings(1, 2, 2, 48, 32);

		public Settings {
			water = clamp(water);
			soil = clamp(soil);
			greenhouse = clamp(greenhouse);
			heightStart = Math.max(0, heightStart);
			heightStep = Math.max(1, heightStep);
		}
	}
}
