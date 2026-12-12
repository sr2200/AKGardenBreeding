package com.akf.garden.config;

import com.akf.garden.core.inherit.CrossoverSettings;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * 設定（設計書 8.2）。{@code config/ak_garden.json} に、まとまりごとに1つの JSON の入れ物で書く
 * （{@code {"genetics": {"crossover_gap_rate": 0.15, ...}, ...}}）。書いていない項目は既定の値になる。
 * <p>
 * 設定画面が写しを書きかえられるように中身は書きかえられる形にする。使っている設定は丸ごと入れ替え（{@link ConfigManager#apply}）、
 * その場では書きかえない。範囲の外の値は {@link #clamp} で直す。
 */
public final class GardenConfig {
	/** のんびりの切り替え（設計書 8.2）。入の間は、枯れ・老い・近交の弱り・品評会の基準点を上書きする（個々の値は書き換えない）。 */
	public boolean relaxed;
	public Genetics genetics;
	public Fitness fitness;
	public Generations generations;
	public Inbreeding inbreeding;
	public Life life;
	public Natural natural;
	public Almanac almanac;
	public Show show;

	public GardenConfig(boolean relaxed, Genetics genetics, Fitness fitness, Generations generations, Inbreeding inbreeding, Life life, Natural natural,
						Almanac almanac, Show show) {
		this.relaxed = relaxed;
		this.genetics = genetics;
		this.fitness = fitness;
		this.generations = generations;
		this.inbreeding = inbreeding;
		this.life = life;
		this.natural = natural;
		this.almanac = almanac;
		this.show = show;
	}

	public static GardenConfig defaults() {
		return new GardenConfig(false, new Genetics(), new Fitness(), new Generations(), new Inbreeding(), new Life(), new Natural(), new Almanac(), new Show());
	}

	private static <T> MapCodec<T> section(String name, Codec<T> codec, T defaults) {
		// fieldOf + orElse（optionalFieldOf ではない）：無い項目は既定の値にし、書く時はいつも全部書く（作ったファイルに全部の設定が並ぶ）
		return codec.fieldOf(name).orElse(defaults);
	}

	public static final Codec<GardenConfig> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.BOOL.fieldOf("relaxed").orElse(false).forGetter(c -> c.relaxed),
			section("genetics", Genetics.CODEC, new Genetics()).forGetter(c -> c.genetics),
			section("fitness", Fitness.CODEC, new Fitness()).forGetter(c -> c.fitness),
			section("generations", Generations.CODEC, new Generations()).forGetter(c -> c.generations),
			section("inbreeding", Inbreeding.CODEC, new Inbreeding()).forGetter(c -> c.inbreeding),
			section("life", Life.CODEC, new Life()).forGetter(c -> c.life),
			section("natural", Natural.CODEC, new Natural()).forGetter(c -> c.natural),
			section("almanac", Almanac.CODEC, new Almanac()).forGetter(c -> c.almanac),
			section("show", Show.CODEC, new Show()).forGetter(c -> c.show)
	).apply(i, GardenConfig::new));

	/** 範囲の外の値を直す（読み込んだ時・保存する時）。直したものをそのまま返す。 */
	public GardenConfig clamp() {
		Genetics g = genetics;
		g.crossoverGapRate = clamp(g.crossoverGapRate, 0, CrossoverSettings.MAX_GAP_RATE);
		g.mutationFlip = clamp(g.mutationFlip, 0, 1);
		g.mutationDrift = clamp(g.mutationDrift, 0, 1);
		g.mutationRare = clamp(g.mutationRare, 0, 1);
		g.boostBelow50 = clamp(g.boostBelow50, 1, 20);
		g.boostBelow30 = clamp(g.boostBelow30, 1, 20);
		g.boostFertilizer = clamp(g.boostFertilizer, 1, 20);
		g.boostCap = clamp(g.boostCap, 1, 50);

		Fitness f = fitness;
		f.weightBase = clamp(f.weightBase, 0, 100);
		f.weightHardiness = clamp(f.weightHardiness, 0, 20);
		f.weightLack = clamp(f.weightLack, 0, 50);
		f.weightExcess = clamp(f.weightExcess, 0, 50);
		f.weightAllowance = clamp(f.weightAllowance, 0, 6);
		f.growthEffect = clamp(f.growthEffect, 0, 1);
		f.seedEffect = clamp(f.seedEffect, 0, 1);
		f.witherOneIn = clamp(f.witherOneIn, 1, 10000);
		f.waterRange = clamp(f.waterRange, 0, 8);
		f.waterEffect = clamp(f.waterEffect, 0, 6);
		f.soilEffect = clamp(f.soilEffect, 0, 6);
		f.greenhouseEffect = clamp(f.greenhouseEffect, 0, 6);
		f.greenhouseRange = clamp(f.greenhouseRange, 2, 16);
		f.coldHeightStart = clamp(f.coldHeightStart, 0, 400);
		f.coldHeightStep = clamp(f.coldHeightStep, 1, 400);
		f.landVisible = clamp(f.landVisible, 1, 100);
		f.landTotal = clamp(f.landTotal, f.landVisible, 1000);
		f.landFitness = clamp(f.landFitness, 0, 100);

		Generations n = generations;
		n.naturalHidden = clamp(n.naturalHidden, 0, 20);
		n.bedBase = clamp(n.bedBase, 0, 50);
		n.bedMaxMulch = clamp(n.bedMaxMulch, 1, 64);
		n.population = clamp(n.population, 2, 64);
		n.selection = clamp(n.selection, 0, 10);
		n.bedTicksPerGeneration = clamp(n.bedTicksPerGeneration, 20, 240000);

		Inbreeding b = inbreeding;
		b.mild = clamp(b.mild, 0, 100);
		b.strong = clamp(b.strong, b.mild, 100);

		Life l = life;
		l.growthOneIn = clamp(l.growthOneIn, 1, 1000);
		l.mulchGrowth = clamp(l.mulchGrowth, 1, 4);
		l.seedRounds = clamp(l.seedRounds, 0, 100);
		l.lifespanDays = clamp(l.lifespanDays, 0, 100);
		l.regrowDays = clamp(l.regrowDays, 0, 100);

		Natural c = natural;
		c.oneIn = clamp(c.oneIn, 1, 10000);
		c.beeBoost = clamp(c.beeBoost, 1, c.oneIn);
		c.beeRange = clamp(c.beeRange, 0, 32);
		c.range = clamp(c.range, 1, 8);
		c.selection = clamp(c.selection, 0, 10);
		c.beeChance = clamp(c.beeChance, 0, 100);

		Almanac a = almanac;
		a.marksAt = clamp(a.marksAt, 0, 10000);
		a.genesAt = clamp(a.genesAt, a.marksAt, 10000);

		Show s = show;
		s.intervalDays = clamp(s.intervalDays, 1, 100);
		s.gardenRadius = clamp(s.gardenRadius, 1, 32);
		s.gardenHeight = clamp(s.gardenHeight, 0, 16);
		s.standRange = clamp(s.standRange, 1, 32);
		s.gold = clamp(s.gold, 0, 1000);
		s.silver = clamp(s.silver, 0, s.gold);
		s.bronze = clamp(s.bronze, 0, s.silver);
		s.varietiesPerPoint = clamp(s.varietiesPerPoint, 1, 10000);
		s.maxRaise = clamp(s.maxRaise, 0, 100);
		s.prizeGold = clamp(s.prizeGold, 0, 1_000_000_000L);
		s.prizeSilver = clamp(s.prizeSilver, 0, 1_000_000_000L);
		s.prizeBronze = clamp(s.prizeBronze, 0, 1_000_000_000L);
		s.prizeEffort = clamp(s.prizeEffort, 0, 1_000_000_000L);
		s.villagePrize = clamp(s.villagePrize, 1, 5);
		return this;
	}

	static int clamp(int v, int min, int max) {
		return Math.max(min, Math.min(max, v));
	}

	static long clamp(long v, long min, long max) {
		return Math.max(min, Math.min(max, v));
	}

	static double clamp(double v, double min, double max) {
		if (Double.isNaN(v)) return min;
		return Math.max(min, Math.min(max, v));
	}

	// ---- まとまり

	/** 遺伝（交叉と突然変異。設計書 4.3・4.4）。 */
	public static final class Genetics {
		public double crossoverGapRate = CrossoverSettings.DEFAULT.gapRate();
		public double mutationFlip = 0.005;
		public double mutationDrift = 0.02;
		public double mutationRare = 0.0005;
		public double boostBelow50 = 2;
		public double boostBelow30 = 3;
		public double boostFertilizer = 3;
		public double boostCap = 5;

		public Genetics() {
		}

		Genetics(double crossoverGapRate, double mutationFlip, double mutationDrift, double mutationRare,
				 double boostBelow50, double boostBelow30, double boostFertilizer, double boostCap) {
			this.crossoverGapRate = crossoverGapRate;
			this.mutationFlip = mutationFlip;
			this.mutationDrift = mutationDrift;
			this.mutationRare = mutationRare;
			this.boostBelow50 = boostBelow50;
			this.boostBelow30 = boostBelow30;
			this.boostFertilizer = boostFertilizer;
			this.boostCap = boostCap;
		}

		static final Codec<Genetics> CODEC = RecordCodecBuilder.create(i -> {
			Genetics d = new Genetics();
			return i.group(
					Codec.DOUBLE.fieldOf("crossover_gap_rate").orElse(d.crossoverGapRate).forGetter(c -> c.crossoverGapRate),
					Codec.DOUBLE.fieldOf("mutation_flip").orElse(d.mutationFlip).forGetter(c -> c.mutationFlip),
					Codec.DOUBLE.fieldOf("mutation_drift").orElse(d.mutationDrift).forGetter(c -> c.mutationDrift),
					Codec.DOUBLE.fieldOf("mutation_rare").orElse(d.mutationRare).forGetter(c -> c.mutationRare),
					Codec.DOUBLE.fieldOf("boost_below_50").orElse(d.boostBelow50).forGetter(c -> c.boostBelow50),
					Codec.DOUBLE.fieldOf("boost_below_30").orElse(d.boostBelow30).forGetter(c -> c.boostBelow30),
					Codec.DOUBLE.fieldOf("boost_fertilizer").orElse(d.boostFertilizer).forGetter(c -> c.boostFertilizer),
					Codec.DOUBLE.fieldOf("boost_cap").orElse(d.boostCap).forGetter(c -> c.boostCap)
			).apply(i, Genetics::new);
		});
	}

	/** 環境への適合（設計書 4.5）。 */
	public static final class Fitness {
		public int weightBase = 82;
		public int weightHardiness = 3;
		public int weightLack = 6;
		public int weightExcess = 4;
		public int weightAllowance = 2;
		/** 適合度の効きの強さ：育つ速さ（0〜1。0 なら適合度で速さが変わらない）。 */
		public double growthEffect = 1;
		/** 適合度の効きの強さ：種の数（0〜1。0 ならいつも「合う」の数）。 */
		public double seedEffect = 1;
		public boolean wither = true;
		public int witherOneIn = 40;
		public int waterRange = 4;
		public int waterEffect = 1;
		public int soilEffect = 2;
		public int greenhouseEffect = 2;
		public int greenhouseRange = 8;
		public int coldHeightStart = 48;
		public int coldHeightStep = 32;
		public int landVisible = 3;
		public int landTotal = 5;
		public int landFitness = 80;

		public Fitness() {
		}

		/** 項目が 16 を超えるので、適合度の式・効き・環境・土地の品種の4つに分けて読み書きする。 */
		private record Weights(int base, int hardiness, int lack, int excess, int allowance) {
			static final Weights D = new Weights(82, 3, 6, 4, 2);
			static final MapCodec<Weights> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
					Codec.INT.fieldOf("weight_base").orElse(D.base).forGetter(Weights::base),
					Codec.INT.fieldOf("weight_hardiness").orElse(D.hardiness).forGetter(Weights::hardiness),
					Codec.INT.fieldOf("weight_lack").orElse(D.lack).forGetter(Weights::lack),
					Codec.INT.fieldOf("weight_excess").orElse(D.excess).forGetter(Weights::excess),
					Codec.INT.fieldOf("weight_allowance").orElse(D.allowance).forGetter(Weights::allowance)
			).apply(i, Weights::new));
		}

		private record Effects(double growth, double seed, boolean wither, int witherOneIn) {
			static final MapCodec<Effects> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
					Codec.DOUBLE.fieldOf("growth_effect").orElse(1.0).forGetter(Effects::growth),
					Codec.DOUBLE.fieldOf("seed_effect").orElse(1.0).forGetter(Effects::seed),
					Codec.BOOL.fieldOf("wither").orElse(true).forGetter(Effects::wither),
					Codec.INT.fieldOf("wither_one_in").orElse(40).forGetter(Effects::witherOneIn)
			).apply(i, Effects::new));
		}

		private record Surroundings(int waterRange, int waterEffect, int soilEffect, int greenhouseEffect, int greenhouseRange,
									int coldHeightStart, int coldHeightStep) {
			static final MapCodec<Surroundings> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
					Codec.INT.fieldOf("water_range").orElse(4).forGetter(Surroundings::waterRange),
					Codec.INT.fieldOf("water_effect").orElse(1).forGetter(Surroundings::waterEffect),
					Codec.INT.fieldOf("soil_effect").orElse(2).forGetter(Surroundings::soilEffect),
					Codec.INT.fieldOf("greenhouse_effect").orElse(2).forGetter(Surroundings::greenhouseEffect),
					Codec.INT.fieldOf("greenhouse_range").orElse(8).forGetter(Surroundings::greenhouseRange),
					Codec.INT.fieldOf("cold_height_start").orElse(48).forGetter(Surroundings::coldHeightStart),
					Codec.INT.fieldOf("cold_height_step").orElse(32).forGetter(Surroundings::coldHeightStep)
			).apply(i, Surroundings::new));
		}

		private record Land(int visible, int total, int fitness) {
			static final MapCodec<Land> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
					Codec.INT.fieldOf("land_visible").orElse(3).forGetter(Land::visible),
					Codec.INT.fieldOf("land_total").orElse(5).forGetter(Land::total),
					Codec.INT.fieldOf("land_fitness").orElse(80).forGetter(Land::fitness)
			).apply(i, Land::new));
		}

		static final Codec<Fitness> CODEC = RecordCodecBuilder.create(i -> i.group(
				Weights.CODEC.forGetter(c -> new Weights(c.weightBase, c.weightHardiness, c.weightLack, c.weightExcess, c.weightAllowance)),
				Effects.CODEC.forGetter(c -> new Effects(c.growthEffect, c.seedEffect, c.wither, c.witherOneIn)),
				Surroundings.CODEC.forGetter(c -> new Surroundings(c.waterRange, c.waterEffect, c.soilEffect, c.greenhouseEffect, c.greenhouseRange,
						c.coldHeightStart, c.coldHeightStep)),
				Land.CODEC.forGetter(c -> new Land(c.landVisible, c.landTotal, c.landFitness))
		).apply(i, (w, e, s, l) -> {
			Fitness f = new Fitness();
			f.weightBase = w.base;
			f.weightHardiness = w.hardiness;
			f.weightLack = w.lack;
			f.weightExcess = w.excess;
			f.weightAllowance = w.allowance;
			f.growthEffect = e.growth;
			f.seedEffect = e.seed;
			f.wither = e.wither;
			f.witherOneIn = e.witherOneIn;
			f.waterRange = s.waterRange;
			f.waterEffect = s.waterEffect;
			f.soilEffect = s.soilEffect;
			f.greenhouseEffect = s.greenhouseEffect;
			f.greenhouseRange = s.greenhouseRange;
			f.coldHeightStart = s.coldHeightStart;
			f.coldHeightStep = s.coldHeightStep;
			f.landVisible = l.visible;
			f.landTotal = l.total;
			f.landFitness = l.fitness;
			return f;
		}));
	}

	/** 世代と苗床（設計書 4.6・5.1.3）。 */
	public static final class Generations {
		public int naturalHidden = 1;
		public int bedBase = 4;
		public int bedMaxMulch = 6;
		public int population = 8;
		public double selection = 2;
		public int bedTicksPerGeneration = 8000;

		public Generations() {
		}

		Generations(int naturalHidden, int bedBase, int bedMaxMulch, int population, double selection, int bedTicksPerGeneration) {
			this.naturalHidden = naturalHidden;
			this.bedBase = bedBase;
			this.bedMaxMulch = bedMaxMulch;
			this.population = population;
			this.selection = selection;
			this.bedTicksPerGeneration = bedTicksPerGeneration;
		}

		static final Codec<Generations> CODEC = RecordCodecBuilder.create(i -> {
			Generations d = new Generations();
			return i.group(
					Codec.INT.fieldOf("natural_hidden_generations").orElse(d.naturalHidden).forGetter(c -> c.naturalHidden),
					Codec.INT.fieldOf("bed_base_generations").orElse(d.bedBase).forGetter(c -> c.bedBase),
					Codec.INT.fieldOf("bed_max_mulch").orElse(d.bedMaxMulch).forGetter(c -> c.bedMaxMulch),
					Codec.INT.fieldOf("population").orElse(d.population).forGetter(c -> c.population),
					Codec.DOUBLE.fieldOf("selection").orElse(d.selection).forGetter(c -> c.selection),
					Codec.INT.fieldOf("bed_ticks_per_generation").orElse(d.bedTicksPerGeneration).forGetter(c -> c.bedTicksPerGeneration)
			).apply(i, Generations::new);
		});
	}

	/** 近い血（設計書 4.7.2）。 */
	public static final class Inbreeding {
		public boolean enabled = true;
		public int mild = 50;
		public int strong = 75;

		public Inbreeding() {
		}

		Inbreeding(boolean enabled, int mild, int strong) {
			this.enabled = enabled;
			this.mild = mild;
			this.strong = strong;
		}

		static final Codec<Inbreeding> CODEC = RecordCodecBuilder.create(i -> {
			Inbreeding d = new Inbreeding();
			return i.group(
					Codec.BOOL.fieldOf("enabled").orElse(d.enabled).forGetter(c -> c.enabled),
					Codec.INT.fieldOf("mild").orElse(d.mild).forGetter(c -> c.mild),
					Codec.INT.fieldOf("strong").orElse(d.strong).forGetter(c -> c.strong)
			).apply(i, Inbreeding::new);
		});
	}

	/** 花の一生（設計書 5.1.1・5.1.2）。 */
	public static final class Life {
		public int growthOneIn = 9;
		public double mulchGrowth = 1.25;
		public int seedRounds = 2;
		/** 寿命：初めて咲いてから枯れるまでの日数（設計書 5.1.1）。0 なら寿命なし。 */
		public int lifespanDays = 4;
		public int regrowDays = 1;
		public boolean protectOthers = true;
		/** 離れている間に育つか（設計書 5.1.6）。 */
		public boolean catchUp = true;
		/** ベッドで夜を飛ばした間に育つか（設計書 5.1.6）。 */
		public boolean sleepGrowth = true;
		/** 行商人が野生の種と花の地図を売るか（設計書 5.7）。 */
		public boolean traderOffers = true;

		public Life() {
		}

		Life(int growthOneIn, double mulchGrowth, int seedRounds, int lifespanDays, int regrowDays, boolean protectOthers, boolean catchUp,
			 boolean sleepGrowth, boolean traderOffers) {
			this.growthOneIn = growthOneIn;
			this.mulchGrowth = mulchGrowth;
			this.seedRounds = seedRounds;
			this.lifespanDays = lifespanDays;
			this.regrowDays = regrowDays;
			this.protectOthers = protectOthers;
			this.catchUp = catchUp;
			this.sleepGrowth = sleepGrowth;
			this.traderOffers = traderOffers;
		}

		static final Codec<Life> CODEC = RecordCodecBuilder.create(i -> {
			Life d = new Life();
			return i.group(
					Codec.INT.fieldOf("growth_one_in").orElse(d.growthOneIn).forGetter(c -> c.growthOneIn),
					Codec.DOUBLE.fieldOf("mulch_growth").orElse(d.mulchGrowth).forGetter(c -> c.mulchGrowth),
					Codec.INT.fieldOf("seed_rounds").orElse(d.seedRounds).forGetter(c -> c.seedRounds),
					Codec.INT.fieldOf("lifespan_days").orElse(d.lifespanDays).forGetter(c -> c.lifespanDays),
					Codec.INT.fieldOf("regrow_days").orElse(d.regrowDays).forGetter(c -> c.regrowDays),
					Codec.BOOL.fieldOf("protect_others").orElse(d.protectOthers).forGetter(c -> c.protectOthers),
					Codec.BOOL.fieldOf("catch_up").orElse(d.catchUp).forGetter(c -> c.catchUp),
					Codec.BOOL.fieldOf("sleep_growth").orElse(d.sleepGrowth).forGetter(c -> c.sleepGrowth),
					Codec.BOOL.fieldOf("trader_offers").orElse(d.traderOffers).forGetter(c -> c.traderOffers)
			).apply(i, Life::new);
		});
	}

	/** 自然な掛け合わせ（設計書 5.6）。 */
	public static final class Natural {
		public boolean enabled = true;
		public int oneIn = 16;
		public int beeBoost = 2;
		public int beeRange = 8;
		public int range = 3;
		public double selection = 0.5;
		/** ミツバチの受粉（設計書 5.9）。 */
		public boolean bees = true;
		/** ミツバチの受粉の確率（%）。 */
		public int beeChance = 50;

		public Natural() {
		}

		Natural(boolean enabled, int oneIn, int beeBoost, int beeRange, int range, double selection, boolean bees, int beeChance) {
			this.bees = bees;
			this.beeChance = beeChance;
			this.enabled = enabled;
			this.oneIn = oneIn;
			this.beeBoost = beeBoost;
			this.beeRange = beeRange;
			this.range = range;
			this.selection = selection;
		}

		static final Codec<Natural> CODEC = RecordCodecBuilder.create(i -> {
			Natural d = new Natural();
			return i.group(
					Codec.BOOL.fieldOf("enabled").orElse(d.enabled).forGetter(c -> c.enabled),
					Codec.INT.fieldOf("one_in").orElse(d.oneIn).forGetter(c -> c.oneIn),
					Codec.INT.fieldOf("bee_boost").orElse(d.beeBoost).forGetter(c -> c.beeBoost),
					Codec.INT.fieldOf("bee_range").orElse(d.beeRange).forGetter(c -> c.beeRange),
					Codec.INT.fieldOf("range").orElse(d.range).forGetter(c -> c.range),
					Codec.DOUBLE.fieldOf("selection").orElse(d.selection).forGetter(c -> c.selection),
					Codec.BOOL.fieldOf("bees").orElse(d.bees).forGetter(c -> c.bees),
					Codec.INT.fieldOf("bee_chance").orElse(d.beeChance).forGetter(c -> c.beeChance)
			).apply(i, Natural::new);
		});
	}

	/** 図鑑（設計書 6.3）。 */
	public static final class Almanac {
		public int marksAt = 15;
		public int genesAt = 30;

		public Almanac() {
		}

		Almanac(int marksAt, int genesAt) {
			this.marksAt = marksAt;
			this.genesAt = genesAt;
		}

		static final Codec<Almanac> CODEC = RecordCodecBuilder.create(i -> {
			Almanac d = new Almanac();
			return i.group(
					Codec.INT.fieldOf("magnifier_marks_at").orElse(d.marksAt).forGetter(c -> c.marksAt),
					Codec.INT.fieldOf("magnifier_genes_at").orElse(d.genesAt).forGetter(c -> c.genesAt)
			).apply(i, Almanac::new);
		});
	}

	/** 品評会（設計書 7章・11.2）。 */
	public static final class Show {
		/** 品評会を開くか（設計書 7.4）。 */
		public boolean enabled = true;
		public int intervalDays = 7;
		public int gardenRadius = 8;
		public int gardenHeight = 3;
		public int standRange = 8;
		public int gold = 75;
		public int silver = 55;
		public int bronze = 35;
		public int varietiesPerPoint = 10;
		public int maxRaise = 10;
		public long prizeGold = 300;
		public long prizeSilver = 150;
		public long prizeBronze = 60;
		public long prizeEffort = 20;
		/** 村の品評会（設計書 7.4.2）。 */
		public boolean village = true;
		/** 村の品評会の賞金の倍率。 */
		public double villagePrize = 1.5;

		public Show() {
		}

		private record Place(boolean enabled, int intervalDays, int gardenRadius, int gardenHeight, int standRange) {
			static final MapCodec<Place> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
					Codec.BOOL.fieldOf("enabled").orElse(true).forGetter(Place::enabled),
					Codec.INT.fieldOf("interval_days").orElse(7).forGetter(Place::intervalDays),
					Codec.INT.fieldOf("garden_radius").orElse(8).forGetter(Place::gardenRadius),
					Codec.INT.fieldOf("garden_height").orElse(3).forGetter(Place::gardenHeight),
					Codec.INT.fieldOf("stand_range").orElse(8).forGetter(Place::standRange)
			).apply(i, Place::new));
		}

		private record Awards(int gold, int silver, int bronze, int varietiesPerPoint, int maxRaise) {
			static final MapCodec<Awards> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
					Codec.INT.fieldOf("gold").orElse(75).forGetter(Awards::gold),
					Codec.INT.fieldOf("silver").orElse(55).forGetter(Awards::silver),
					Codec.INT.fieldOf("bronze").orElse(35).forGetter(Awards::bronze),
					Codec.INT.fieldOf("varieties_per_point").orElse(10).forGetter(Awards::varietiesPerPoint),
					Codec.INT.fieldOf("max_raise").orElse(10).forGetter(Awards::maxRaise)
			).apply(i, Awards::new));
		}

		private record Prizes(long gold, long silver, long bronze, long effort) {
			static final MapCodec<Prizes> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
					Codec.LONG.fieldOf("prize_gold").orElse(300L).forGetter(Prizes::gold),
					Codec.LONG.fieldOf("prize_silver").orElse(150L).forGetter(Prizes::silver),
					Codec.LONG.fieldOf("prize_bronze").orElse(60L).forGetter(Prizes::bronze),
					Codec.LONG.fieldOf("prize_effort").orElse(20L).forGetter(Prizes::effort)
			).apply(i, Prizes::new));
		}

		private record Village(boolean village, double prize) {
			static final MapCodec<Village> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
					Codec.BOOL.fieldOf("village").orElse(true).forGetter(Village::village),
					Codec.DOUBLE.fieldOf("village_prize").orElse(1.5).forGetter(Village::prize)
			).apply(i, Village::new));
		}

		static final Codec<Show> CODEC = RecordCodecBuilder.create(i -> i.group(
				Place.CODEC.forGetter(c -> new Place(c.enabled, c.intervalDays, c.gardenRadius, c.gardenHeight, c.standRange)),
				Awards.CODEC.forGetter(c -> new Awards(c.gold, c.silver, c.bronze, c.varietiesPerPoint, c.maxRaise)),
				Prizes.CODEC.forGetter(c -> new Prizes(c.prizeGold, c.prizeSilver, c.prizeBronze, c.prizeEffort)),
				Village.CODEC.forGetter(c -> new Village(c.village, c.villagePrize))
		).apply(i, (p, a, z, v) -> {
			Show s = new Show();
			s.enabled = p.enabled;
			s.intervalDays = p.intervalDays;
			s.gardenRadius = p.gardenRadius;
			s.gardenHeight = p.gardenHeight;
			s.standRange = p.standRange;
			s.gold = a.gold;
			s.silver = a.silver;
			s.bronze = a.bronze;
			s.varietiesPerPoint = a.varietiesPerPoint;
			s.maxRaise = a.maxRaise;
			s.prizeGold = z.gold;
			s.prizeSilver = z.silver;
			s.prizeBronze = z.bronze;
			s.prizeEffort = z.effort;
			s.village = v.village;
			s.villagePrize = v.prize;
			return s;
		}));
	}
}
