package com.akf.garden.compat.trade;

import com.akf.garden.AkGarden;
import com.akf.garden.breeding.Randoms;
import com.akf.garden.component.GenomeData;
import com.akf.garden.core.appearance.Phenotype;
import com.akf.garden.core.fitness.Adaptation;
import com.akf.garden.core.show.FlowerWish;
import com.akf.garden.data.GardenColors;
import com.akf.garden.env.EnvironmentReader;
import com.akf.garden.item.FlowerText;
import com.akf.garden.item.GenomeItem;
import com.akf.garden.registry.ModDataComponents;
import com.akf.garden.registry.ModStrains;
import com.akf.garden.strain.Strain;
import com.akf.tradeexpansion.api.RequestProvider;
import com.akf.tradeexpansion.api.TradeExpansionApi;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biome;

import java.util.List;
import java.util.Optional;

/**
 * 村人の依頼のお題（設計書 11.4）：Trade Expansion の依頼の種類（{@link RequestProvider}、その設計書 S-8）として、
 * 「寒さに強い赤い八重のチューリップの株」のような株を頼む。お題の中身は {@link FlowerWish}。
 * このクラスは Trade Expansion 0.3.28 以上が入っている時だけ読み込む（{@link TradeCompat#init}）。
 */
public final class FlowerRequests implements RequestProvider {
	/** 依頼の種類の ID。 */
	public static final Identifier KIND = AkGarden.id("flower");
	/** 依頼の枠1つが、このお題になる確率。 */
	public static final double CHANCE = 0.35;
	/** 1つの依頼で頼む株の数の上限（1〜これ）。 */
	public static final int MAX_QUANTITY = 2;

	private static volatile MinecraftServer server;

	private FlowerRequests() {
	}

	/** 依頼の種類を登録する（メインの初期化で、サーバーとクライアントの両方。クライアントは持っている数を数えるのに使う）。 */
	public static void register() {
		RequestProvider.register(KIND, new FlowerRequests());
		ServerLifecycleEvents.SERVER_STARTED.register(s -> server = s);
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> server = null);
	}

	@Override
	public double chance(TradeExpansionApi.MarketInfo market) {
		return CHANCE;
	}

	@Override
	public Optional<Offer> create(TradeExpansionApi.MarketInfo market, RandomSource random) {
		List<String> strains = ModStrains.flowers().stream().map(Strain::id).toList();
		List<String> colors = new java.util.ArrayList<>();
		GardenColors.get().colors().forEach(colors::add);
		if (strains.isEmpty() || colors.isEmpty()) return Optional.empty();
		FlowerWish wish = FlowerWish.random(strains, colors, suited(market), Randoms.of(random));
		Strain strain = ModStrains.byId(wish.strain());
		int quantity = 1 + random.nextInt(MAX_QUANTITY);
		double value = wish.value(Math.max(0, GardenColors.get().pigmentsOf(wish.color()))) * quantity;
		return Optional.of(new Offer(wish.format(), title(wish), BuiltInRegistries.ITEM.getKey(strain.plant()), quantity, value));
	}

	@Override
	public boolean accepts(String data, ItemStack stack) {
		if (!(stack.getItem() instanceof GenomeItem item) || item.isSeed()) return false;
		GenomeData genome = stack.get(ModDataComponents.GENOME);
		FlowerWish wish = FlowerWish.parse(data);
		if (genome == null || wish == null) return false;
		String color = GardenColors.get().colorOf(Phenotype.of(genome.genome()));
		return wish.accepts(item.block().strainId(), color, genome.genome());
	}

	/** 村の土地（市場の中心のバイオーム）に合う適応。サーバーが分からない時は空（どの適応でもよい）。 */
	private static List<Adaptation> suited(TradeExpansionApi.MarketInfo market) {
		MinecraftServer s = server;
		ServerLevel level = s == null ? null : s.getLevel(market.dimension());
		if (level == null) return List.of();
		Holder<Biome> biome = level.getBiome(market.center());
		return FlowerWish.suited(biome.value().getBaseTemperature(), EnvironmentReader.downfall(biome.value()));
	}

	/** 「チューリップの株（赤・八重・寒さに強い）」。 */
	static MutableComponent title(FlowerWish wish) {
		Strain strain = ModStrains.byId(wish.strain());
		MutableComponent traits = FlowerText.color(wish.color());
		if (wish.doubled()) traits.append("・").append(Component.translatable("flower.ak_garden.form.double"));
		if (wish.large()) traits.append("・").append(Component.translatable("flower.ak_garden.size.large"));
		if (wish.picotee()) traits.append("・").append(Component.translatable("flower.ak_garden.pattern.picotee"));
		if (wish.adaptation() != null) traits.append("・").append(Component.translatable("request.ak_garden.adapt." + wish.adaptation().id()));
		Component name = strain == null ? Component.literal(wish.strain()) : Component.translatable(strain.translationKey());
		return Component.translatable("request.ak_garden.flower", name, traits);
	}
}
