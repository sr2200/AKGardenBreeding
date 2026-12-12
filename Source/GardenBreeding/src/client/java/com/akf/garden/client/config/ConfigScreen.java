package com.akf.garden.client.config;

import com.akf.garden.config.ConfigManager;
import com.akf.garden.config.GardenConfig;
import com.akf.garden.config.ServerConfig;
import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.OptionDescription;
import dev.isxander.yacl3.api.YetAnotherConfigLib;
import dev.isxander.yacl3.api.controller.DoubleFieldControllerBuilder;
import dev.isxander.yacl3.api.controller.IntegerFieldControllerBuilder;
import dev.isxander.yacl3.api.controller.LongFieldControllerBuilder;
import dev.isxander.yacl3.api.controller.TickBoxControllerBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Mod Menu から開く YACL の設定画面（設計書 8.3）。{@code config/ak_garden.json} の写しを書きかえ、「保存」で書き込んで使う。
 * タブはいちばん上の「のんびり」と、設計書 8.2 のまとまりごと。ほかの人のサーバーにつないでいる時は、どれもサーバーの設定なので見るだけにする。
 */
public final class ConfigScreen {
	private static final String KEY = "config.ak_garden.";

	private final GardenConfig edit;
	/** クライアントだけの設定の写し（設計書 8.4）。どのサーバーでも変えられる。 */
	private final ClientConfig client = ClientConfig.get().copy();
	/** 自分で開いていないサーバーにつないでいる：サーバーの設定は変えられない。 */
	private final boolean serverLocked;

	private ConfigScreen() {
		this.edit = ConfigManager.read(ConfigManager.path());
		Minecraft mc = Minecraft.getInstance();
		this.serverLocked = mc.level != null && mc.getSingleplayerServer() == null;
	}

	public static Screen create(Screen parent) {
		return new ConfigScreen().build().generateScreen(parent);
	}

	private YetAnotherConfigLib build() {
		GardenConfig d = GardenConfig.defaults();

		// のんびりの切り替えは、いちばん上のタブに置く（設計書 8.3）
		ConfigCategory.Builder relaxed = category("relaxed")
				.option(bool("relaxed", d.relaxed, () -> edit.relaxed, v -> edit.relaxed = v));

		GardenConfig.Genetics g = edit.genetics, dg = d.genetics;
		ConfigCategory.Builder genetics = category("genetics")
				.option(doubleField("genetics.crossover_gap_rate", dg.crossoverGapRate, () -> g.crossoverGapRate, v -> g.crossoverGapRate = v, 0, 0.5))
				.option(doubleField("genetics.mutation_flip", dg.mutationFlip, () -> g.mutationFlip, v -> g.mutationFlip = v, 0, 1))
				.option(doubleField("genetics.mutation_drift", dg.mutationDrift, () -> g.mutationDrift, v -> g.mutationDrift = v, 0, 1))
				.option(doubleField("genetics.mutation_rare", dg.mutationRare, () -> g.mutationRare, v -> g.mutationRare = v, 0, 1))
				.option(doubleField("genetics.boost_below_50", dg.boostBelow50, () -> g.boostBelow50, v -> g.boostBelow50 = v, 1, 20))
				.option(doubleField("genetics.boost_below_30", dg.boostBelow30, () -> g.boostBelow30, v -> g.boostBelow30 = v, 1, 20))
				.option(doubleField("genetics.boost_fertilizer", dg.boostFertilizer, () -> g.boostFertilizer, v -> g.boostFertilizer = v, 1, 20))
				.option(doubleField("genetics.boost_cap", dg.boostCap, () -> g.boostCap, v -> g.boostCap = v, 1, 50));

		GardenConfig.Fitness f = edit.fitness, df = d.fitness;
		ConfigCategory.Builder fitness = category("fitness")
				.option(intField("fitness.weight_base", df.weightBase, () -> f.weightBase, v -> f.weightBase = v, 0, 100))
				.option(intField("fitness.weight_hardiness", df.weightHardiness, () -> f.weightHardiness, v -> f.weightHardiness = v, 0, 20))
				.option(intField("fitness.weight_lack", df.weightLack, () -> f.weightLack, v -> f.weightLack = v, 0, 50))
				.option(intField("fitness.weight_excess", df.weightExcess, () -> f.weightExcess, v -> f.weightExcess = v, 0, 50))
				.option(intField("fitness.weight_allowance", df.weightAllowance, () -> f.weightAllowance, v -> f.weightAllowance = v, 0, 6))
				.option(doubleField("fitness.growth_effect", df.growthEffect, () -> f.growthEffect, v -> f.growthEffect = v, 0, 1))
				.option(doubleField("fitness.seed_effect", df.seedEffect, () -> f.seedEffect, v -> f.seedEffect = v, 0, 1))
				.option(relaxedBool("fitness.wither", df.wither, () -> f.wither, v -> f.wither = v))
				.option(intField("fitness.wither_one_in", df.witherOneIn, () -> f.witherOneIn, v -> f.witherOneIn = v, 1, 10000))
				.option(intField("fitness.water_range", df.waterRange, () -> f.waterRange, v -> f.waterRange = v, 0, 8))
				.option(intField("fitness.water_effect", df.waterEffect, () -> f.waterEffect, v -> f.waterEffect = v, 0, 6))
				.option(intField("fitness.soil_effect", df.soilEffect, () -> f.soilEffect, v -> f.soilEffect = v, 0, 6))
				.option(intField("fitness.greenhouse_effect", df.greenhouseEffect, () -> f.greenhouseEffect, v -> f.greenhouseEffect = v, 0, 6))
				.option(intField("fitness.greenhouse_range", df.greenhouseRange, () -> f.greenhouseRange, v -> f.greenhouseRange = v, 2, 16))
				.option(intField("fitness.cold_height_start", df.coldHeightStart, () -> f.coldHeightStart, v -> f.coldHeightStart = v, 0, 400))
				.option(intField("fitness.cold_height_step", df.coldHeightStep, () -> f.coldHeightStep, v -> f.coldHeightStep = v, 1, 400))
				.option(intField("fitness.land_visible", df.landVisible, () -> f.landVisible, v -> f.landVisible = v, 1, 100))
				.option(intField("fitness.land_total", df.landTotal, () -> f.landTotal, v -> f.landTotal = v, 1, 1000))
				.option(intField("fitness.land_fitness", df.landFitness, () -> f.landFitness, v -> f.landFitness = v, 0, 100));

		GardenConfig.Generations n = edit.generations, dn = d.generations;
		ConfigCategory.Builder generations = category("generations")
				.option(intField("generations.natural_hidden_generations", dn.naturalHidden, () -> n.naturalHidden, v -> n.naturalHidden = v, 0, 20))
				.option(intField("generations.bed_base_generations", dn.bedBase, () -> n.bedBase, v -> n.bedBase = v, 0, 50))
				.option(intField("generations.bed_max_mulch", dn.bedMaxMulch, () -> n.bedMaxMulch, v -> n.bedMaxMulch = v, 1, 64))
				.option(intField("generations.population", dn.population, () -> n.population, v -> n.population = v, 2, 64))
				.option(doubleField("generations.selection", dn.selection, () -> n.selection, v -> n.selection = v, 0, 10))
				.option(intField("generations.bed_ticks_per_generation", dn.bedTicksPerGeneration, () -> n.bedTicksPerGeneration,
						v -> n.bedTicksPerGeneration = v, 20, 240000));

		GardenConfig.Inbreeding b = edit.inbreeding, db = d.inbreeding;
		ConfigCategory.Builder inbreeding = category("inbreeding")
				.option(relaxedBool("inbreeding.enabled", db.enabled, () -> b.enabled, v -> b.enabled = v))
				.option(intField("inbreeding.mild", db.mild, () -> b.mild, v -> b.mild = v, 0, 100))
				.option(intField("inbreeding.strong", db.strong, () -> b.strong, v -> b.strong = v, 0, 100));

		GardenConfig.Life l = edit.life, dl = d.life;
		ConfigCategory.Builder life = category("life")
				.option(intField("life.growth_one_in", dl.growthOneIn, () -> l.growthOneIn, v -> l.growthOneIn = v, 1, 1000))
				.option(doubleField("life.mulch_growth", dl.mulchGrowth, () -> l.mulchGrowth, v -> l.mulchGrowth = v, 1, 4))
				.option(relaxedInt("life.seed_rounds", dl.seedRounds, () -> l.seedRounds, v -> l.seedRounds = v, 0, 100))
				.option(relaxedInt("life.lifespan_days", dl.lifespanDays, () -> l.lifespanDays, v -> l.lifespanDays = v, 0, 100))
				.option(intField("life.regrow_days", dl.regrowDays, () -> l.regrowDays, v -> l.regrowDays = v, 0, 100))
				.option(bool("life.protect_others", dl.protectOthers, () -> l.protectOthers, v -> l.protectOthers = v))
				.option(bool("life.catch_up", dl.catchUp, () -> l.catchUp, v -> l.catchUp = v))
				.option(bool("life.sleep_growth", dl.sleepGrowth, () -> l.sleepGrowth, v -> l.sleepGrowth = v))
				.option(bool("life.trader_offers", dl.traderOffers, () -> l.traderOffers, v -> l.traderOffers = v));

		GardenConfig.Natural c = edit.natural, dc = d.natural;
		ConfigCategory.Builder natural = category("natural")
				.option(bool("natural.enabled", dc.enabled, () -> c.enabled, v -> c.enabled = v))
				.option(intField("natural.one_in", dc.oneIn, () -> c.oneIn, v -> c.oneIn = v, 1, 10000))
				.option(intField("natural.bee_boost", dc.beeBoost, () -> c.beeBoost, v -> c.beeBoost = v, 1, 10000))
				.option(intField("natural.bee_range", dc.beeRange, () -> c.beeRange, v -> c.beeRange = v, 0, 32))
				.option(intField("natural.range", dc.range, () -> c.range, v -> c.range = v, 1, 8))
				.option(doubleField("natural.selection", dc.selection, () -> c.selection, v -> c.selection = v, 0, 10))
				.option(bool("natural.bees", dc.bees, () -> c.bees, v -> c.bees = v))
				.option(intField("natural.bee_chance", dc.beeChance, () -> c.beeChance, v -> c.beeChance = v, 0, 100));

		GardenConfig.Almanac a = edit.almanac, da = d.almanac;
		ConfigCategory.Builder almanac = category("almanac")
				.option(intField("almanac.magnifier_marks_at", da.marksAt, () -> a.marksAt, v -> a.marksAt = v, 0, 10000))
				.option(intField("almanac.magnifier_genes_at", da.genesAt, () -> a.genesAt, v -> a.genesAt = v, 0, 10000));

		GardenConfig.Show s = edit.show, ds = d.show;
		ConfigCategory.Builder show = category("show")
				.option(bool("show.enabled", ds.enabled, () -> s.enabled, v -> s.enabled = v))
				.option(intField("show.interval_days", ds.intervalDays, () -> s.intervalDays, v -> s.intervalDays = v, 1, 100))
				.option(intField("show.garden_radius", ds.gardenRadius, () -> s.gardenRadius, v -> s.gardenRadius = v, 1, 32))
				.option(intField("show.garden_height", ds.gardenHeight, () -> s.gardenHeight, v -> s.gardenHeight = v, 0, 16))
				.option(intField("show.stand_range", ds.standRange, () -> s.standRange, v -> s.standRange = v, 1, 32))
				.option(relaxedInt("show.gold", ds.gold, () -> s.gold, v -> s.gold = v, 0, 1000))
				.option(relaxedInt("show.silver", ds.silver, () -> s.silver, v -> s.silver = v, 0, 1000))
				.option(relaxedInt("show.bronze", ds.bronze, () -> s.bronze, v -> s.bronze = v, 0, 1000))
				.option(intField("show.varieties_per_point", ds.varietiesPerPoint, () -> s.varietiesPerPoint, v -> s.varietiesPerPoint = v, 1, 10000))
				.option(intField("show.max_raise", ds.maxRaise, () -> s.maxRaise, v -> s.maxRaise = v, 0, 100))
				.option(longField("show.prize_gold", ds.prizeGold, () -> s.prizeGold, v -> s.prizeGold = v))
				.option(longField("show.prize_silver", ds.prizeSilver, () -> s.prizeSilver, v -> s.prizeSilver = v))
				.option(longField("show.prize_bronze", ds.prizeBronze, () -> s.prizeBronze, v -> s.prizeBronze = v))
				.option(longField("show.prize_effort", ds.prizeEffort, () -> s.prizeEffort, v -> s.prizeEffort = v))
				.option(bool("show.village", ds.village, () -> s.village, v -> s.village = v))
				.option(doubleField("show.village_prize", ds.villagePrize, () -> s.villagePrize, v -> s.villagePrize = v, 1, 5));

		// クライアントだけの設定はいちばん後ろの「画面」のタブ（設計書 8.3・8.4）。ほかの人のサーバーでも変えられる
		ClientConfig dc0 = new ClientConfig();
		ConfigCategory.Builder screen = category("screen")
				.option(clientBool("client.notify.overlay", dc0.overlay, () -> client.overlay, v -> client.overlay = v))
				.option(clientBool("client.notify.chat", dc0.chat, () -> client.chat, v -> client.chat = v))
				.option(clientBool("client.notify.sound", dc0.sound, () -> client.sound, v -> client.sound = v))
				.option(clientBool("client.display.shelf_closeness", dc0.shelfCloseness, () -> client.shelfCloseness, v -> client.shelfCloseness = v))
				.option(clientBool("client.display.magnifier_overlay", dc0.magnifierOverlay, () -> client.magnifierOverlay, v -> client.magnifierOverlay = v))
				.option(clientBool("client.display.gene_words", dc0.geneWords, () -> client.geneWords, v -> client.geneWords = v));

		return YetAnotherConfigLib.createBuilder()
				.title(Component.translatable(KEY + "title"))
				.category(relaxed.build())
				.category(genetics.build())
				.category(fitness.build())
				.category(generations.build())
				.category(inbreeding.build())
				.category(life.build())
				.category(natural.build())
				.category(almanac.build())
				.category(show.build())
				.category(screen.build())
				.save(this::save)
				.build();
	}

	/** 範囲を直してファイルに書き、使う。自分で開いている世界なら、サーバーにも読み直させる。 */
	private void save() {
		ClientConfig.save(client);
		if (serverLocked) return;
		ConfigManager.save(edit);
		IntegratedServer server = Minecraft.getInstance().getSingleplayerServer();
		if (server != null) server.execute(() -> ServerConfig.reload(server));
	}

	// ---- 項目を作る

	private static ConfigCategory.Builder category(String name) {
		return ConfigCategory.createBuilder().name(Component.translatable(KEY + "category." + name));
	}

	private OptionDescription description(String key) {
		return description(key, false);
	}

	/** {@code relaxed}：のんびりの切り替えで上書きされる項目なら、そのことを説明に足す（設計書 8.3）。 */
	private OptionDescription description(String key, boolean relaxed) {
		Component text = Component.translatable(KEY + key + ".desc");
		if (relaxed) {
			text = Component.empty().append(text).append("\n\n").append(Component.translatable(KEY + key + ".relaxed").withStyle(ChatFormatting.DARK_GREEN));
		}
		if (serverLocked) {
			text = Component.empty().append(text).append("\n\n").append(Component.translatable(KEY + "server_locked").withStyle(ChatFormatting.RED));
		}
		return OptionDescription.of(text);
	}

	/** ほかの人のサーバーにつないでいる時は、灰色にして変えられないようにする。 */
	private <T> Option<T> server(Option.Builder<T> builder) {
		return builder.available(!serverLocked).build();
	}

	private Option<Boolean> bool(String key, boolean def, Supplier<Boolean> get, Consumer<Boolean> set) {
		return bool(key, def, get, set, false);
	}

	private Option<Boolean> relaxedBool(String key, boolean def, Supplier<Boolean> get, Consumer<Boolean> set) {
		return bool(key, def, get, set, true);
	}

	private Option<Boolean> bool(String key, boolean def, Supplier<Boolean> get, Consumer<Boolean> set, boolean relaxed) {
		return server(Option.<Boolean>createBuilder()
				.name(Component.translatable(KEY + key))
				.description(description(key, relaxed))
				.binding(def, get, set)
				.controller(TickBoxControllerBuilder::create));
	}

	/** クライアントだけの設定：ほかの人のサーバーでも灰色にしない。 */
	private Option<Boolean> clientBool(String key, boolean def, Supplier<Boolean> get, Consumer<Boolean> set) {
		return Option.<Boolean>createBuilder()
				.name(Component.translatable(KEY + key))
				.description(OptionDescription.of(Component.translatable(KEY + key + ".desc")))
				.binding(def, get, set)
				.controller(TickBoxControllerBuilder::create)
				.build();
	}

	private Option<Integer> intField(String key, int def, Supplier<Integer> get, Consumer<Integer> set, int min, int max) {
		return intField(key, def, get, set, min, max, false);
	}

	private Option<Integer> relaxedInt(String key, int def, Supplier<Integer> get, Consumer<Integer> set, int min, int max) {
		return intField(key, def, get, set, min, max, true);
	}

	private Option<Integer> intField(String key, int def, Supplier<Integer> get, Consumer<Integer> set, int min, int max, boolean relaxed) {
		return server(Option.<Integer>createBuilder()
				.name(Component.translatable(KEY + key))
				.description(description(key, relaxed))
				.binding(def, get, set)
				.controller(o -> IntegerFieldControllerBuilder.create(o).range(min, max)));
	}

	private Option<Long> longField(String key, long def, Supplier<Long> get, Consumer<Long> set) {
		return server(Option.<Long>createBuilder()
				.name(Component.translatable(KEY + key))
				.description(description(key))
				.binding(def, get, set)
				.controller(o -> LongFieldControllerBuilder.create(o).range(0L, 1_000_000_000L)));
	}

	private Option<Double> doubleField(String key, double def, Supplier<Double> get, Consumer<Double> set, double min, double max) {
		return server(Option.<Double>createBuilder()
				.name(Component.translatable(KEY + key))
				.description(description(key))
				.binding(def, get, set)
				.controller(o -> DoubleFieldControllerBuilder.create(o).range(min, max)));
	}
}
