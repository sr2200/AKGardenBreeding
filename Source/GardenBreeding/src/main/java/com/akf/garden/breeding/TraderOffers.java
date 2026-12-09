package com.akf.garden.breeding;

import com.akf.garden.AkGarden;
import com.akf.garden.component.GenomeData;
import com.akf.garden.core.fitness.Environment;
import com.akf.garden.env.EnvironmentReader;
import com.akf.garden.item.FlowerText;
import com.akf.garden.registry.ModDataComponents;
import com.akf.garden.strain.Strain;
import com.mojang.datafixers.util.Pair;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.npc.wanderingtrader.WanderingTrader;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * 行商人の野生の種と花の地図（設計書 5.7）。26.3 の行商人の品はデータ（{@code villager_trade}）で決まり、Fabric API にも足す仕組みが
 * 無いので、行商人が読み込まれた時に、その行商人の品の後ろに足す（2026-11-29 に jar で確かめた）。足したら印のタグを付け、2度足さない。
 */
public final class TraderOffers {
	/** 足したことの印（エンティティのタグ。保存される）。 */
	public static final String TAG = AkGarden.MOD_ID + ".offers";
	/** 地図に印を付ける土地（設計書 5.7）。 */
	public static final TagKey<Biome> FLOWER_MAP_TARGETS = TagKey.create(Registries.BIOME, AkGarden.id("flower_map_targets"));

	/** 種の値段（エメラルド）と、1回で買える数・回数。 */
	private static final int SEED_PRICE = 3, SEED_COUNT = 3, SEED_USES = 4;
	/** 地図の値段（エメラルド）。 */
	private static final int MAP_PRICE = 8;
	/** 地図の場所を探す広さ（ブロック）と、横・縦に見る間（重さを抑える。設計書 13.2）。 */
	private static final int MAP_SEARCH_RADIUS = 2048, MAP_STEP_H = 64, MAP_STEP_V = 64;
	/** 地図の縮尺。 */
	private static final byte MAP_SCALE = 2;

	private TraderOffers() {
	}

	public static void init() {
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof WanderingTrader trader && GardenRules.TRADER_OFFERS && !trader.entityTags().contains(TAG)) add(trader, level);
		});
	}

	/** 行商人の品に、野生の種2つと花の地図（見つかれば）を足す。 */
	public static void add(WanderingTrader trader, ServerLevel level) {
		trader.addTag(TAG);
		MerchantOffers offers = trader.getOffers();
		RandomGenerator random = Randoms.of(level.getRandom());
		BlockPos pos = trader.blockPosition();
		Holder<Biome> here = level.getBiome(pos);
		for (int i = 0; i < 2; i++) {
			ItemStack seeds = wildSeeds(level, here, random);
			if (!seeds.isEmpty()) offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, SEED_PRICE), seeds, SEED_USES, 1, 0.05f));
		}
		if (level.dimension() == Level.OVERWORLD) {
			ItemStack map = flowerMap(level, pos, here);
			if (!map.isEmpty()) offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, MAP_PRICE), map, 1, 5, 0.05f));
		}
	}

	/**
	 * 遠い土地の血を持つ野生の種（設計書 5.7）：{@code wild} の花を1つと、ここと違うオーバーワールドのバイオームを1つ選ぶ。
	 * 適応はそのバイオームの気温・雨から決め、日陰と土はふつう。もとのバイオームはそのバイオームにする。
	 */
	public static ItemStack wildSeeds(ServerLevel level, Holder<Biome> here, RandomGenerator random) {
		List<WildFlowers.Wild> wilds = new ArrayList<>();
		for (WildFlowers.Wild w : WildFlowers.all().values()) {
			if (w.strainOrNull() != null && wilds.stream().noneMatch(x -> x.id().equals(w.id()))) wilds.add(w);
		}
		if (wilds.isEmpty()) return ItemStack.EMPTY;
		Registry<Biome> biomes = level.registryAccess().lookupOrThrow(Registries.BIOME);
		List<Holder<Biome>> far = new ArrayList<>();
		biomes.get(BiomeTags.IS_OVERWORLD).ifPresent(tag -> { for (Holder<Biome> b : tag) if (!b.equals(here)) far.add(b); });
		if (far.isEmpty()) return ItemStack.EMPTY;
		WildFlowers.Wild wild = wilds.get(random.nextInt(wilds.size()));
		Holder<Biome> biome = far.get(random.nextInt(far.size()));
		String biomeId = biome.unwrapKey().map(ResourceKey::identifier).map(Object::toString).orElse("");
		Biome b = biome.value();
		Environment env = Environment.of(new Environment.Factors(b.getBaseTemperature(), EnvironmentReader.downfall(b), 0, false,
				Environment.Soil.NORMAL, 15, 0, true, false), GardenRules.ENVIRONMENT);
		GenomeData genome = WildFlowers.create(wild, env, biomeId, random).asSeed();
		Strain strain = wild.strainOrNull();
		ItemStack stack = new ItemStack(strain.seeds(), SEED_COUNT);
		stack.set(ModDataComponents.GENOME, genome);
		return stack;
	}

	/** 野生の花の多い土地（{@link #FLOWER_MAP_TARGETS}）のうち、ここと違うバイオームで一番近い所に印を付けた地図。無ければ空。 */
	public static ItemStack flowerMap(ServerLevel level, BlockPos pos, Holder<Biome> here) {
		Pair<BlockPos, Holder<Biome>> found = level.findClosestBiome3d(b -> b.is(FLOWER_MAP_TARGETS) && !b.equals(here), pos,
				MAP_SEARCH_RADIUS, MAP_STEP_H, MAP_STEP_V);
		if (found == null) return ItemStack.EMPTY;
		BlockPos target = found.getFirst();
		ItemStack map = MapItem.create(level, target.getX(), target.getZ(), MAP_SCALE, true, true);
		MapItem.renderBiomePreviewMap(level, map);
		MapItemSavedData.addTargetDecoration(map, target, "+", MapDecorationTypes.TARGET_X);
		String biomeId = found.getSecond().unwrapKey().map(ResourceKey::identifier).map(Object::toString).orElse("");
		map.set(DataComponents.ITEM_NAME, Component.translatable("item.ak_garden.flower_map", FlowerText.biome(biomeId)));
		return map;
	}
}
