package com.akf.garden.breeding;

import com.akf.garden.config.GardenConfig;
import com.akf.garden.core.evolve.HiddenGenerations;
import com.akf.garden.core.fitness.Environment;
import com.akf.garden.core.fitness.FitnessCalculator;
import com.akf.garden.core.fitness.LandStreak;
import com.akf.garden.core.inherit.CrossoverSettings;
import com.akf.garden.core.inherit.MutationBoost;
import com.akf.garden.core.inherit.MutationRates;
import com.akf.garden.core.kinship.InbreedingEffect;
import com.akf.garden.core.show.Ribbon;
import com.akf.garden.data.StrainRules;

/**
 * 遊びの決まりの数（設計書 8.2）。値は設定ファイル {@code config/ak_garden.json} から {@link #apply} で移す
 * （{@link com.akf.garden.config.ConfigManager}）。読む前は既定の値。
 * <p>
 * {@code final} のもの（腐葉土・肥料の回数など）は、ブロックステートの範囲に使うので設定では変えられない。
 */
public final class GardenRules {
	private GardenRules() {
	}

	// ---- のんびり（設計書 8.2）
	/** のんびりの切り替え。入の間は、枯れない・老いない（寿命も無い）・近交で弱らない・品評会の賞の基準点を {@link #RELAXED_RIBBON_DROP} 下げる。 */
	public static volatile boolean RELAXED = false;
	/** のんびりの時に、賞の基準点を下げる分。 */
	public static final int RELAXED_RIBBON_DROP = 15;

	// ---- 遺伝
	public static volatile CrossoverSettings CROSSOVER = CrossoverSettings.DEFAULT;
	public static volatile MutationRates MUTATION = MutationRates.DEFAULT;
	public static volatile MutationBoost MUTATION_BOOST = MutationBoost.DEFAULT;

	// ---- 環境への適合
	public static volatile Environment.Settings ENVIRONMENT = Environment.Settings.DEFAULT;
	public static volatile FitnessCalculator.Weights FITNESS_WEIGHTS = FitnessCalculator.Weights.DEFAULT;
	/** 適合度の効きの強さ：育つ速さ（0〜1。既定 1）。 */
	public static volatile double FITNESS_GROWTH_EFFECT = 1;
	/** 適合度の効きの強さ：種の数（0〜1。既定 1）。 */
	public static volatile double FITNESS_SEED_EFFECT = 1;
	/** 近くの水を探す範囲（横。既定 4）。縦は土の高さの上下1つまで。 */
	public static volatile int WATER_RANGE = 4;
	/** 温室の判定で、上と横を見る範囲（既定 8）。 */
	public static volatile int GREENHOUSE_RANGE = 8;
	/** とても合わない花（適合度 20 未満）が枯れるか（設定で切れる）。 */
	public static volatile boolean WITHER = true;
	/** とても合わない花が、ランダムティック1回ごとに枯れる確率（1/N）。 */
	public static volatile int WITHER_ONE_IN = 40;
	/** 「〇〇育ち」（土地の品種）になる条件。クライアントの説明にも使うので、サーバーから送る。 */
	public static volatile LandStreak.Needed LAND = LandStreak.Needed.DEFAULT;
	/** 適合度を覚えておく時間（ティック）。これより古ければ環境を読み直す。 */
	public static final int FITNESS_CACHE_TICKS = 600;

	// ---- 世代と苗床（設計書 4.6.2・5.1.3）
	/** 裏の世代の集団の株の数と、選ばれやすさの強さ。 */
	public static volatile HiddenGenerations.Settings HIDDEN = HiddenGenerations.Settings.DEFAULT;
	/** 自然な掛け合わせ（と枯れた花から出る芽）で、裏で進む世代の数（既定 1）。 */
	public static volatile int NATURAL_HIDDEN_GENERATIONS = 1;
	/** 育種の苗床で、腐葉土の数に足す世代の数（既定 4。腐葉土 1〜6個で 5〜10世代）。 */
	public static volatile int BED_BASE_GENERATIONS = 4;
	/** 育種の苗床で、1回に使う腐葉土のいちばん多い数（既定 6）。 */
	public static volatile int BED_MAX_MULCH = 6;
	/** 育種の苗床で、1世代に掛かる時間（ティック。既定 8000 ＝ ゲームの 1/3 日）。 */
	public static volatile int BED_TICKS_PER_GENERATION = 8000;

	// ---- 図鑑（設計書 6.3）
	/** 虫めがねで「隠れた変異」と「固まっているか」が見える、図鑑の見た目の品種の数（既定 15）。 */
	public static volatile int MAGNIFIER_MARKS_AT = 15;
	/** 虫めがねで遺伝子まで見える、図鑑の見た目の品種の数（既定 30）。 */
	public static volatile int MAGNIFIER_GENES_AT = 30;

	// ---- 品評会（設計書 7章）
	/** 品評会を開くか（設計書 7.4。既定 入）。 */
	public static volatile boolean SHOW_ENABLED = true;
	/** 品評会の間隔（ゲームの日。既定 7）。 */
	public static volatile int SHOW_INTERVAL_DAYS = 7;
	/** 庭の部で見る、看板からの横の半径（既定 8）。 */
	public static volatile int SHOW_GARDEN_RADIUS = 8;
	/** 庭の部で見る、看板からの上下（既定 3）。 */
	public static volatile int SHOW_GARDEN_HEIGHT = 3;
	/** 鉢植え台を出せる、看板からの距離（既定 8）。 */
	public static volatile int SHOW_STAND_RANGE = 8;
	/** 村の品評会（設計書 7.4.2）。 */
	public static volatile boolean SHOW_VILLAGE = true;
	/** 村の品評会の賞金の倍率。 */
	public static volatile double SHOW_VILLAGE_PRIZE = 1.5;
	/** 賞の基準点と、図鑑で基準点が上がる分。 */
	public static volatile Ribbon.Thresholds RIBBONS = Ribbon.Thresholds.DEFAULT;
	private static volatile long[] prizes = {300, 150, 60, 20};

	/** 品評会の賞金（銅貨換算。AK Trade Expansion が入っている時だけ。設計書 11.2）。 */
	public static long prizeOf(Ribbon ribbon) {
		return prizes[ribbon.ordinal()];
	}

	/** 品評会の賞金。村の品評会の申し込みなら {@link #SHOW_VILLAGE_PRIZE} 倍（端は切り捨て。設計書 7.4.2）。 */
	public static long prizeOf(Ribbon ribbon, boolean village) {
		long base = prizeOf(ribbon);
		return village ? (long) Math.floor(base * SHOW_VILLAGE_PRIZE) : base;
	}

	// ---- 近い血
	public static volatile InbreedingEffect INBREEDING = InbreedingEffect.DEFAULT;

	// ---- 花の一生
	/** 育つ段が1つ進む確率（ランダムティック1回あたり 1/N。適合度で変わる前の値）。芽から咲くまでがゲームの約1日。 */
	public static volatile int GROWTH_ONE_IN = 9;
	/** 株の老い：種を付けるとこの回数で「枯れ」になる。0 なら老いない。 */
	public static volatile int SEED_ROUNDS = 2;
	/** 寿命：初めて咲いてから枯れるまでの日数（設計書 5.1.1。咲いてから受けたランダムティックの数で数える）。0 なら寿命なし。 */
	public static volatile int LIFESPAN_DAYS = 4;
	/** 枯れた花が無くなって、落ちた種から芽が出るまでの日数（ゲームの時刻）。0 なら無くならない。 */
	public static volatile int REGROW_DAYS = 1;
	/** 腐葉土をまいた花壇の土で、育つ速さに掛ける倍率。 */
	public static volatile double MULCH_GROWTH = 1.25;
	/** ほかの人の花に、受粉・掘る・切る・株分け・種取り・壊すをさせない（設計書 5.1.2。既定 切）。 */
	public static volatile boolean PROTECT_OTHERS = true;
	/** 離れている間に育つか（設計書 5.1.6）。 */
	public static volatile boolean CATCH_UP = true;
	/** ベッドで夜を飛ばした間に育つか（設計書 5.1.6）。 */
	public static volatile boolean SLEEP_GROWTH = true;
	/** 行商人が野生の種と花の地図を売るか（設計書 5.7）。 */
	public static volatile boolean TRADER_OFFERS = true;
	/** 追いつく時に、1回に数えるランダムティックのいちばん多い数（設計書 5.1.6）。 */
	public static final int CATCH_UP_MAX_ROLLS = 256;
	/** 変わり咲きの肥料を1回まくと、何回種ができるまで効くか（設計書 4.4.2）。ブロックステートの範囲なので変えられない。 */
	public static final int FERTILIZER_USES = 3;
	/** 腐葉土を1回まくと、何回咲くまで効くか。ブロックステートの範囲なので変えられない。 */
	public static final int MULCH_BLOOMS = 3;

	// ---- 自然な掛け合わせ
	public static volatile boolean NATURAL_CROSSING = true;
	/** 咲いている花にランダムティックが来た時に、自然な掛け合わせが起きる確率（1/N）。 */
	public static volatile int NATURAL_ONE_IN = 16;
	/** ミツバチが近くにいる時の、確率の倍率。 */
	public static volatile int NATURAL_BEE_BOOST = 2;
	/** ミツバチを探す範囲（ブロック）。 */
	public static volatile int NATURAL_BEE_RANGE = 8;
	/** 父を探す範囲・種が植わる範囲（横。既定 3）。縦は上下1つまで。 */
	public static volatile int NATURAL_RANGE = 3;
	/** 父を選ぶ時の、選ばれやすさの強さ（既定 0.5）。 */
	public static volatile double NATURAL_SELECTION = 0.5;
	/** ミツバチの受粉（設計書 5.9）。 */
	public static volatile boolean NATURAL_BEES = true;
	/** ミツバチの受粉の確率（%）。 */
	public static volatile int NATURAL_BEE_CHANCE = 50;

	/** その系統の交叉の決まり（設定の値に、データパック {@code strain} の上書きを重ねたもの）。 */
	public static CrossoverSettings crossover(String strain) {
		return StrainRules.crossover(strain, CROSSOVER);
	}

	/** その系統の適合度の式の重み（設定の値に、データパック {@code strain} の上書きを重ねたもの）。 */
	public static FitnessCalculator.Weights fitnessWeights(String strain) {
		return StrainRules.weights(strain, FITNESS_WEIGHTS);
	}

	/** 設定の値を移す（範囲は {@link GardenConfig#clamp} で直してあるもの）。 */
	public static void apply(GardenConfig config) {
		boolean relaxed = config.relaxed;
		RELAXED = relaxed;

		GardenConfig.Genetics g = config.genetics;
		CROSSOVER = new CrossoverSettings(g.crossoverGapRate);
		MUTATION = new MutationRates(g.mutationFlip, g.mutationDrift, g.mutationRare);
		MUTATION_BOOST = new MutationBoost(g.boostBelow50, g.boostBelow30, g.boostFertilizer, g.boostCap);

		GardenConfig.Fitness f = config.fitness;
		FITNESS_WEIGHTS = new FitnessCalculator.Weights(f.weightBase, f.weightHardiness, f.weightLack, f.weightExcess, f.weightAllowance);
		FITNESS_GROWTH_EFFECT = f.growthEffect;
		FITNESS_SEED_EFFECT = f.seedEffect;
		WITHER = f.wither && !relaxed;
		WITHER_ONE_IN = f.witherOneIn;
		WATER_RANGE = f.waterRange;
		GREENHOUSE_RANGE = f.greenhouseRange;
		ENVIRONMENT = new Environment.Settings(f.waterEffect, f.soilEffect, f.greenhouseEffect, f.coldHeightStart, f.coldHeightStep);
		LAND = new LandStreak.Needed(f.landVisible, f.landTotal, f.landFitness);

		GardenConfig.Generations n = config.generations;
		HIDDEN = new HiddenGenerations.Settings(n.population, n.selection);
		NATURAL_HIDDEN_GENERATIONS = n.naturalHidden;
		BED_BASE_GENERATIONS = n.bedBase;
		BED_MAX_MULCH = n.bedMaxMulch;
		BED_TICKS_PER_GENERATION = n.bedTicksPerGeneration;

		GardenConfig.Inbreeding b = config.inbreeding;
		INBREEDING = new InbreedingEffect(b.enabled && !relaxed, b.mild, b.strong);

		GardenConfig.Life l = config.life;
		GROWTH_ONE_IN = l.growthOneIn;
		MULCH_GROWTH = l.mulchGrowth;
		SEED_ROUNDS = relaxed ? 0 : l.seedRounds;
		LIFESPAN_DAYS = relaxed ? 0 : l.lifespanDays;
		REGROW_DAYS = l.regrowDays;
		PROTECT_OTHERS = l.protectOthers;
		CATCH_UP = l.catchUp;
		SLEEP_GROWTH = l.sleepGrowth;
		TRADER_OFFERS = l.traderOffers;

		GardenConfig.Natural c = config.natural;
		NATURAL_CROSSING = c.enabled;
		NATURAL_ONE_IN = c.oneIn;
		NATURAL_BEE_BOOST = c.beeBoost;
		NATURAL_BEE_RANGE = c.beeRange;
		NATURAL_RANGE = c.range;
		NATURAL_SELECTION = c.selection;
		NATURAL_BEES = c.bees;
		NATURAL_BEE_CHANCE = c.beeChance;

		MAGNIFIER_MARKS_AT = config.almanac.marksAt;
		MAGNIFIER_GENES_AT = config.almanac.genesAt;

		GardenConfig.Show s = config.show;
		SHOW_ENABLED = s.enabled;
		SHOW_INTERVAL_DAYS = s.intervalDays;
		SHOW_GARDEN_RADIUS = s.gardenRadius;
		SHOW_GARDEN_HEIGHT = s.gardenHeight;
		SHOW_STAND_RANGE = s.standRange;
		SHOW_VILLAGE = s.village;
		SHOW_VILLAGE_PRIZE = s.villagePrize;
		int drop = relaxed ? RELAXED_RIBBON_DROP : 0;
		RIBBONS = new Ribbon.Thresholds(s.gold - drop, s.silver - drop, s.bronze - drop, s.varietiesPerPoint, s.maxRaise);
		prizes = new long[] {s.prizeGold, s.prizeSilver, s.prizeBronze, s.prizeEffort};
	}
}
