package com.akf.garden.breeding;

import com.akf.garden.core.evolve.FitnessSelection;
import com.akf.garden.core.fitness.Environment;
import com.akf.garden.core.fitness.FitnessCalculator;
import com.akf.garden.core.inherit.CrossoverSettings;
import com.akf.garden.core.inherit.MutationBoost;
import com.akf.garden.core.inherit.MutationRates;
import com.akf.garden.core.kinship.InbreedingEffect;

/**
 * 遊びの決まりの数（設計書 8.2）。段階10で設定ファイル・設定画面から変えられるようにする。それまでは既定の値。
 */
public final class GardenRules {
	private GardenRules() {
	}

	// ---- 遺伝
	public static final CrossoverSettings CROSSOVER = CrossoverSettings.DEFAULT;
	public static final MutationRates MUTATION = MutationRates.DEFAULT;
	public static final MutationBoost MUTATION_BOOST = MutationBoost.DEFAULT;

	// ---- 環境への適合
	public static final Environment.Settings ENVIRONMENT = Environment.Settings.DEFAULT;
	public static final FitnessCalculator.Weights FITNESS_WEIGHTS = FitnessCalculator.Weights.DEFAULT;
	/** 近くの水を探す範囲（横。既定 4）。縦は土の高さの上下1つまで。 */
	public static final int WATER_RANGE = 4;
	/** 温室の判定で、上と横を見る範囲（既定 8）。 */
	public static final int GREENHOUSE_RANGE = 8;
	/** とても合わない花（適合度 20 未満）が枯れるか（設定で切れる）。 */
	public static final boolean WITHER = true;
	/** とても合わない花が、ランダムティック1回ごとに枯れる確率（1/N）。 */
	public static final int WITHER_ONE_IN = 40;
	/** 適合度を覚えておく時間（ティック）。これより古ければ環境を読み直す。 */
	public static final int FITNESS_CACHE_TICKS = 600;

	// ---- 近い血
	public static final InbreedingEffect INBREEDING = InbreedingEffect.DEFAULT;

	// ---- 花の一生
	/** 育つ段が1つ進む確率（ランダムティック1回あたり 1/N。適合度で変わる前の値）。芽から咲くまでがゲームの約1日。 */
	public static final int GROWTH_ONE_IN = 9;
	/** 株の老い：種を付けるとこの回数で「枯れ」になる。0 なら老いない。 */
	public static final int SEED_ROUNDS = 3;
	/** 腐葉土をまいた花壇の土で、育つ速さに掛ける倍率。 */
	public static final double MULCH_GROWTH = 1.25;
	/** 腐葉土を1回まくと、何回咲くまで効くか。 */
	public static final int MULCH_BLOOMS = 3;

	// ---- 自然な掛け合わせ
	public static final boolean NATURAL_CROSSING = true;
	/** 咲いている花にランダムティックが来た時に、自然な掛け合わせが起きる確率（1/N）。 */
	public static final int NATURAL_ONE_IN = 16;
	/** ミツバチが近くにいる時の、確率の倍率。 */
	public static final int NATURAL_BEE_BOOST = 2;
	/** ミツバチを探す範囲（ブロック）。 */
	public static final int NATURAL_BEE_RANGE = 8;
	/** 父を探す範囲・種が植わる範囲（横。既定 3）。縦は上下1つまで。 */
	public static final int NATURAL_RANGE = 3;
	/** 父を選ぶ時の、選ばれやすさの強さ。 */
	public static final double NATURAL_SELECTION = FitnessSelection.DEFAULT_STRENGTH;
}
