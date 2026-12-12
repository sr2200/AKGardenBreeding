package com.akf.garden.almanac;

import com.akf.garden.AkGarden;
import com.akf.garden.component.GenomeData;
import com.akf.garden.core.appearance.BreedingCondition;
import com.akf.garden.core.appearance.NextGoal;
import com.akf.garden.core.appearance.VarietyPattern;
import com.akf.garden.core.appearance.Phenotype;
import com.akf.garden.breeding.GardenRules;
import com.akf.garden.core.appearance.Traits;
import com.akf.garden.core.appearance.VarietyCondition;
import com.akf.garden.data.GardenColors;
import com.akf.garden.env.EnvironmentReader;
import com.akf.garden.core.appearance.Traits.Size;
import com.akf.garden.core.appearance.Traits.Special;
import com.akf.garden.core.appearance.VarietyKey;
import com.akf.garden.data.NamedVarieties;
import com.akf.garden.item.FlowerText;
import com.akf.garden.network.AlmanacS2C;
import com.akf.garden.network.NoticeS2C;
import com.akf.garden.network.RegistryS2C;
import com.akf.garden.network.ColorMapS2C;
import com.akf.garden.network.VarietiesS2C;
import com.akf.garden.registry.ModStrains;
import com.akf.garden.strain.Strain;
import com.akf.garden.state.AlmanacState;
import com.akf.garden.state.PlayerAlmanac;
import com.akf.garden.state.RegistryState;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 図鑑と進捗（設計書 6章）：花が咲いた・受粉した・虫めがねで調べた、などの出来事を図鑑（{@link AlmanacState}）に書き、
 * 進捗の条件（{@link GardenEventTrigger}）に知らせる。持ち主がつないでいない時は図鑑に印だけを残し、次につないだ時に知らせる。
 * サーバーでだけ呼ぶ。
 */
public final class GardenAlmanac {
	public static final GardenEventTrigger TRIGGER = Registry.register(BuiltInRegistries.TRIGGER_TYPES, AkGarden.id("garden_event"),
			new GardenEventTrigger());

	// 出来事の名前（進捗の条件の event）
	public static final String POLLINATE = "pollinate";
	public static final String SPORT = "sport";
	public static final String RARE_GENE = "rare_gene";
	public static final String GENERATION = "generation";
	public static final String LAND_VARIETY = "land_variety";
	public static final String OUTCROSS = "outcross";
	public static final String REGISTER = "register";
	public static final String DESERT_TO_SNOW = "desert_to_snow";
	public static final String NAMED = "named";
	public static final String NAMED_ALL = "named_all";
	public static final String SHOW_GOLD = "show_gold";
	public static final String THEME_GOLD = "theme_gold";
	/** ミツバチの受粉で種が植わった（設計書 5.9・6.2）。 */
	public static final String BEE_CROSS = "bee_cross";
	/** 花束を作った（設計書 5.10・6.2）。 */
	public static final String BOUQUET = "bouquet";
	/** 村の品評会で金賞（設計書 7.4.2・6.2）。 */
	public static final String VILLAGE_GOLD = "village_gold";

	// 庭の日記の種類（設計書 6.7）。文はクライアントで言語ファイルから作る
	public static final String DIARY_START = "start";
	public static final String DIARY_FIRST_BLOOM = "first_bloom";
	public static final String DIARY_FIRST_CROSS = "first_cross";
	public static final String DIARY_NAMED = "named";
	public static final String DIARY_SPORT = "sport";
	public static final String DIARY_RARE = "rare";
	public static final String DIARY_GENERATION = "generation";
	public static final String DIARY_LAND = "land";
	public static final String DIARY_REGISTER = "register";
	public static final String DIARY_REWARD = "reward";
	public static final String DIARY_SHOW = "show";
	/** 日記に書く、見える世代の節目（設計書 6.7）。 */
	private static final int[] GENERATION_MARKS = {10, 25, 50};

	/** 「砂漠の花を雪原で咲かせる」の家系とバイオーム（設計書 6.2）。 */
	private static final String DESERT = "minecraft:desert";
	private static final float SNOW_TEMPERATURE = 0.15f;
	private static final double DESERT_SHARE = 0.5;
	private static final int DESERT_FITNESS = 50;

	/** その人が最後に図鑑を開いた書見台（手に持った図鑑で開いたら無し）。図鑑のごほうびを受け取る時に見る（設計書 6.5）。サーバーのスレッドだけで使う。 */
	private static final Map<UUID, GlobalPos> LECTERNS = new HashMap<>();

	private GardenAlmanac() {
	}

	public static void init() {
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> onJoin(handler.getPlayer(), server));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> LECTERNS.remove(handler.getPlayer().getUUID()));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> LECTERNS.clear());
		ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, success) -> {
			for (ServerPlayer p : server.getPlayerList().getPlayers()) {
				ServerPlayNetworking.send(p, ColorMapS2C.current());
				ServerPlayNetworking.send(p, VarietiesS2C.current());
			}
		});
	}

	/** ゲームの日（1日目から）。 */
	public static int day(MinecraftServer server) {
		return (int) (server.overworld().getOverworldClockTime() / 24000L) + 1;
	}

	private static AlmanacState state(MinecraftServer server) {
		return AlmanacState.get(server);
	}

	/** つないだ時：色の表・名前付き品種・名簿を送り、図鑑の印から進捗を知らせ直す。 */
	private static void onJoin(ServerPlayer player, MinecraftServer server) {
		ServerPlayNetworking.send(player, ColorMapS2C.current());
		ServerPlayNetworking.send(player, VarietiesS2C.current());
		ServerPlayNetworking.send(player, RegistryS2C.of(RegistryState.get(server)));
		PlayerAlmanac almanac = state(server).of(player.getUUID());
		for (String flag : almanac.progress()) TRIGGER.trigger(player, flag, 1);
		TRIGGER.trigger(player, GENERATION, almanac.longestGeneration());
		TRIGGER.trigger(player, NAMED, almanac.named().size());
		AlmanacRewards.check(player);
	}

	/** 図鑑の画面を開く（手に持った図鑑から）：その人の図鑑と次のめあてを送る（名簿はつないだ時と変わった時に送ってある）。 */
	public static void open(ServerPlayer player) {
		open(player, null);
	}

	/**
	 * 図鑑の画面を開く。
	 *
	 * @param lectern 図鑑の乗った書見台から開いた時はその場所、手に持った図鑑から開いた時は {@code null}
	 */
	public static void open(ServerPlayer player, BlockPos lectern) {
		if (lectern != null) LECTERNS.put(player.getUUID(), GlobalPos.of(player.level().dimension(), lectern.immutable()));
		else LECTERNS.remove(player.getUUID());
		PlayerAlmanac almanac = state(player.level().getServer()).of(player.getUUID());
		ServerPlayNetworking.send(player, new AlmanacS2C(almanac, nextGoal(almanac), lectern != null));
	}

	/** 図鑑のごほうびを受け取る（図鑑の画面のボタン、設計書 6.5）。最後に開いた書見台に図鑑がまだあり、近くにいる時だけ渡す。渡したら画面を開き直す。 */
	public static AlmanacRewards.ClaimResult claimRewards(ServerPlayer player) {
		BlockPos lectern = atLectern(player);
		AlmanacRewards.ClaimResult result = AlmanacRewards.claim(player, lectern != null);
		switch (result) {
			case OK -> open(player, lectern);
			case NOT_AT_LECTERN -> player.sendSystemMessage(Component.translatable("message.ak_garden.reward_lectern").withStyle(ChatFormatting.YELLOW));
			case NOTHING -> {
			}
		}
		return result;
	}

	/** 最後に開いた書見台に図鑑がまだ乗っていて、その近くにいれば、その場所。 */
	private static BlockPos atLectern(ServerPlayer player) {
		GlobalPos at = LECTERNS.get(player.getUUID());
		if (at == null || !at.dimension().equals(player.level().dimension())) return null;
		BlockPos pos = at.pos();
		BlockState state = player.level().getBlockState(pos);
		if (!state.is(Blocks.LECTERN) || !state.getValue(LecternBlock.HAS_BOOK)) return null;
		if (!(player.level().getBlockEntity(pos) instanceof LecternBlockEntity book) || !book.getBook().is(com.akf.garden.registry.ModItems.ALMANAC)) return null;
		double reach = AlmanacRewards.CLAIM_REACH;
		return player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= reach * reach ? pos : null;
	}

	/**
	 * 次のめあて（設計書 6.6）：見つけた品種のある系統の、まだ見つけていない名前付き品種から、見つけた品種といちばんよく合うもの。
	 * 図鑑が同じなら同じものになる。
	 */
	public static AlmanacS2C.NextGoalView nextGoal(PlayerAlmanac almanac) {
		if (almanac.varieties().isEmpty()) return new AlmanacS2C.NextGoalView(AlmanacS2C.NextGoalView.START, "", "", 0, 0);
		List<NamedVarieties.Named> unfound = new ArrayList<>();
		for (NamedVarieties.Named n : NamedVarieties.all()) if (!almanac.named().containsKey(n.id().toString())) unfound.add(n);
		if (unfound.isEmpty()) return new AlmanacS2C.NextGoalView(AlmanacS2C.NextGoalView.ALL_FOUND, "", "", 0, 0);
		List<VarietyKey> found = new ArrayList<>();
		for (String k : almanac.varieties().keySet()) {
			VarietyKey key = VarietyKey.parse(k);
			if (key != null) found.add(key);
		}
		List<VarietyPattern> patterns = unfound.stream().map(NamedVarieties.Named::pattern).toList();
		NextGoal.Pick pick = NextGoal.choose(patterns, found);
		// 見つけた品種の系統に、まだの名前付き品種が無い時は、図鑑の順で最初のまだのもの
		if (pick == null) pick = new NextGoal.Pick(0, null, 0, patterns.getFirst().specificity());
		return new AlmanacS2C.NextGoalView(AlmanacS2C.NextGoalView.GOAL, unfound.get(pick.index()).id().toString(),
				pick.clue() == null ? "" : pick.clue().toString(), pick.matched(), pick.total());
	}

	/** 庭の日記に書く（設計書 6.7）。 */
	public static void diary(MinecraftServer server, UUID player, String kind, String... args) {
		AlmanacState state = state(server);
		state.of(player).addDiary(day(server), kind, args);
		state.setDirty();
	}

	/** 株を手に入れた（野生の花を掘った）：初めてなら日記に「庭づくりを始めた」（設計書 6.7）。 */
	public static void onFirstPlant(ServerPlayer player, String strain) {
		MinecraftServer server = player.level().getServer();
		if (state(server).of(player.getUUID()).flag("diary:" + DIARY_START)) diary(server, player.getUUID(), DIARY_START, strain);
	}

	/** 名簿が変わった時：みんなに送り直す。 */
	public static void broadcastRegistry(MinecraftServer server) {
		RegistryS2C payload = RegistryS2C.of(RegistryState.get(server));
		for (ServerPlayer p : server.getPlayerList().getPlayers()) ServerPlayNetworking.send(p, payload);
	}

	/**
	 * 出来事（印を付けるもの）：図鑑に印を付け、つないでいれば進捗に知らせる。
	 */
	public static void event(MinecraftServer server, UUID player, String event) {
		AlmanacState state = state(server);
		if (state.of(player).flag(event)) state.setDirty();
		ServerPlayer online = server.getPlayerList().getPlayer(player);
		if (online != null) TRIGGER.trigger(online, event, 1);
	}

	/** 受粉させた（初めての掛け合わせ）。 */
	public static void onPollinate(ServerPlayer player) {
		MinecraftServer server = player.level().getServer();
		boolean first = !state(server).of(player.getUUID()).progress().contains(POLLINATE);
		event(server, player.getUUID(), POLLINATE);
		if (first) diary(server, player.getUUID(), DIARY_FIRST_CROSS);
	}

	/** 種を取った：近交 50 以上の親から近交 0 の種が取れたら「血を入れて立て直す」（設計書 6.2）。 */
	public static void onSeeds(ServerPlayer player, GenomeData mother, GenomeData father, Iterable<GenomeData> seeds) {
		if (Math.max(mother.inbreeding(), father.inbreeding()) < 50) return;
		for (GenomeData seed : seeds) {
			if (seed.inbreeding() == 0) {
				event(player.level().getServer(), player.getUUID(), OUTCROSS);
				return;
			}
		}
	}

	/** 品種を登録した。 */
	public static void onRegister(ServerPlayer player, int registered) {
		MinecraftServer server = player.level().getServer();
		if (state(server).of(player.getUUID()).addGrown(registered)) state(server).setDirty();
		event(server, player.getUUID(), REGISTER);
		RegistryState.Entry entry = RegistryState.get(server).byId(registered);
		diary(server, player.getUUID(), DIARY_REGISTER, entry == null ? Integer.toString(registered) : entry.name());
	}

	/**
	 * 品種の花が咲いた（設計書 6.1）：持ち主の図鑑に、咲いた時の見た目と記録を載せる。
	 *
	 * @param genome    咲いた株（咲いた所の記録 {@code last_bloom} を付けたあと）
	 * @param bloomSize 咲いた時の大きさ
	 * @param owner     持ち主（{@code null} なら何もしない）
	 */
	public static void onBloom(ServerLevel level, BlockPos pos, String strain, GenomeData genome, Size bloomSize, int fitness, UUID owner) {
		if (owner == null) return;
		MinecraftServer server = level.getServer();
		AlmanacState state = state(server);
		PlayerAlmanac almanac = state.of(owner);
		ServerPlayer online = server.getPlayerList().getPlayer(owner);
		int day = day(server);
		Phenotype look = Phenotype.of(genome.genome()).withSize(bloomSize);
		VarietyKey key = VarietyKey.of(strain, look, GardenColors.get());
		String strainPrefix = strain + "/";
		boolean firstOfStrain = almanac.varieties().keySet().stream().noneMatch(k -> k.startsWith(strainPrefix));
		boolean newVariety = almanac.recordBloom(key.toString(), day, genome.visibleGeneration());
		if (firstOfStrain) almanac.addDiary(day, DIARY_FIRST_BLOOM, strain);
		for (int mark : GENERATION_MARKS) {
			if (genome.visibleGeneration() >= mark && almanac.flag("diary:generation_" + mark)) {
				almanac.addDiary(day, DIARY_GENERATION, Integer.toString(mark));
			}
		}
		VarietyCondition.Facts facts = facts(level, pos);
		BreedingCondition.Plant plant = plant(genome);
		Component notYet = null;
		List<Component> newNamed = new ArrayList<>();
		boolean foundNamed = false;
		for (NamedVarieties.Named named : NamedVarieties.matching(key)) {
			if (!named.growth().test(plant)) {
				// 見た目は合うが育ての条件が足りない：まだ載っていなければ、足りない条件だけを知らせる（設計書 6.1）
				if (notYet == null && !almanac.named().containsKey(named.id().toString())) {
					notYet = Component.translatable("message.ak_garden.almanac.named_not_yet",
							named.name().copy().withStyle(ChatFormatting.GOLD), FlowerText.growth(named.growth().missing(plant)))
							.withStyle(ChatFormatting.GRAY);
				}
				continue;
			}
			if (!named.condition().test(facts)) continue;
			// 咲いた株の見た目（図鑑の絵）と咲いた所も残す（設計書 6.1）
			if (almanac.addNamed(named.id().toString(), day, key.toString(), GlobalPos.of(level.dimension(), pos.immutable()))) {
				foundNamed = true;
				almanac.addDiary(day, DIARY_NAMED, named.id().toString());
				if (online != null) newNamed.add(Component.translatable("message.ak_garden.almanac.new_named",
						named.name().copy().withStyle(ChatFormatting.GOLD)).withStyle(ChatFormatting.YELLOW));
			}
		}
		if (online != null && (newVariety || notYet != null)) {
			// 画面の下は1行だけなので、新しい見た目の品種と、名前が付くまでの条件を1つにまとめて出す
			MutableComponent overlay = Component.empty();
			if (newVariety) overlay.append(Component.translatable("message.ak_garden.almanac.new_variety", FlowerText.describe(key))
					.withStyle(ChatFormatting.AQUA));
			if (newVariety && notYet != null) overlay.append("  ");
			if (notYet != null) overlay.append(notYet);
			// 知らせは控えめに：画面の下に短く、新しい見た目なら小さな音（設計書 6.1。出すかはクライアントだけの設定、8.4）
			NoticeS2C.send(online, overlay, null, newVariety ? NoticeS2C.SOUND_VARIETY : NoticeS2C.SOUND_NONE);
		}
		// 名前付き品種は会話の欄にも出し（会話の欄には咲いた所の座標も付ける）、少し目立つ音を鳴らす
		for (Component c : newNamed) {
			Component chat = c.copy().append(Component.translatable("message.ak_garden.almanac.new_named_at", pos.getX(), pos.getY(), pos.getZ())
					.withStyle(ChatFormatting.GRAY));
			NoticeS2C.send(online, c, chat, NoticeS2C.SOUND_NAMED);
		}
		// どの株か分かるように、株の上に光の粒を出す（遠くからでも見える。持ち主がいなくても出す）
		if (foundNamed) {
			level.sendParticles(ParticleTypes.END_ROD, true, true, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 24, 0.2, 0.5, 0.2, 0.03);
		}
		if (Phenotype.isSport(genome.genome())) {
			almanac.addSport(key.toString(), day);
			if (!almanac.progress().contains(SPORT)) almanac.addDiary(day, DIARY_SPORT, key.toString());
			flag(almanac, online, SPORT);
		}
		if (look.special().rainbow() && almanac.addRare("rainbow")) almanac.addDiary(day, DIARY_RARE, "rainbow");
		if (look.special().glow() && almanac.addRare("glow")) almanac.addDiary(day, DIARY_RARE, "glow");
		if (look.special() != Special.NONE) flag(almanac, online, RARE_GENE);
		if (genome.lastBloom() != null && genome.lastBloom().isLandVariety(GardenRules.LAND)) {
			if (almanac.addLand(genome.lastBloom().biome(), day)) almanac.addDiary(day, DIARY_LAND, genome.lastBloom().biome());
			flag(almanac, online, LAND_VARIETY);
		}
		if (genome.isRegistered()) almanac.addGrown(genome.registered());
		if (genome.lineage().shareOf(DESERT) >= DESERT_SHARE && fitness >= DESERT_FITNESS
				&& level.getBiome(pos).value().getBaseTemperature() < SNOW_TEMPERATURE) {
			flag(almanac, online, DESERT_TO_SNOW);
		}
		int namedTotal = NamedVarieties.all().size();
		if (namedTotal > 0 && almanac.named().size() >= namedTotal) flag(almanac, online, NAMED_ALL);
		if (online != null) {
			TRIGGER.trigger(online, GENERATION, almanac.longestGeneration());
			TRIGGER.trigger(online, NAMED, almanac.named().size());
			AlmanacRewards.check(online);
		}
		state.setDirty();
	}

	/** 咲いた株のようす（育ての条件、設計書 4.4.3）。 */
	public static BreedingCondition.Plant plant(GenomeData genome) {
		return new BreedingCondition.Plant(genome.lineage().kinds(), genome.visibleGeneration(), genome.genome().isAppearancePure());
	}

	/** 咲いた時の様子（特別な条件、設計書 4.4.3）。 */
	public static VarietyCondition.Facts facts(ServerLevel level, BlockPos pos) {
		boolean night = level.isDarkOutside();
		boolean fullMoon = night && level.getMoonBrightness(pos) >= 1.0f;
		boolean raining = level.isRaining() && level.canSeeSky(pos);
		boolean snowy = level.getBiome(pos).value().coldEnoughToSnow(pos, level.getSeaLevel());
		boolean greenhouse = EnvironmentReader.isGreenhouse(level, pos, GardenRules.GREENHOUSE_RANGE);
		return new VarietyCondition.Facts(night, fullMoon, raining, snowy, greenhouse, EnvironmentReader.biomeId(level, pos));
	}

	private static void flag(PlayerAlmanac almanac, ServerPlayer online, String event) {
		almanac.flag(event);
		if (online != null) TRIGGER.trigger(online, event, 1);
	}

	/** 虫めがねで調べた株を、家系図の欄に入れる（設計書 6.1）。 */
	public static void onInspect(ServerPlayer player, String strain, GenomeData genome) {
		MinecraftServer server = player.level().getServer();
		AlmanacState state = state(server);
		state.of(player.getUUID()).addInspected(new PlayerAlmanac.Inspected(genome.plantId(), strain, genome, day(server)));
		state.setDirty();
	}

	/** 図鑑を埋める（確かめ用、設計書 12.1）：名前付き品種をすべてと、特別なしの見た目の品種をすべて載せる。 */
	public static void fill(ServerPlayer player) {
		MinecraftServer server = player.level().getServer();
		AlmanacState state = state(server);
		PlayerAlmanac almanac = state.of(player.getUUID());
		int day = day(server);
		for (Strain strain : ModStrains.all()) {
			for (String color : GardenColors.get().colors()) {
				for (Traits.Depth depth : Traits.Depth.values()) {
					for (Traits.Form form : Traits.Form.values()) {
						for (Size size : Size.values()) {
							for (Traits.Pattern pattern : Traits.Pattern.values()) {
								almanac.recordBloom(new VarietyKey(strain.id(), color, depth, form, size, pattern, Special.NONE).toString(), day, 0);
							}
						}
					}
				}
			}
		}
		for (NamedVarieties.Named named : NamedVarieties.all()) almanac.addNamed(named.id().toString(), day);
		state.setDirty();
		TRIGGER.trigger(player, NAMED, almanac.named().size());
	}

	/** 図鑑を消す（確かめ用）。進捗はそのまま。 */
	public static void clear(ServerPlayer player) {
		AlmanacState state = state(player.level().getServer());
		state.of(player.getUUID()).clear();
		state.setDirty();
	}

	/** その人の図鑑に載せた見た目の品種の数（虫めがねで見える範囲を決める）。 */
	public static int varietyCount(ServerPlayer player) {
		return state(player.level().getServer()).of(player.getUUID()).varieties().size();
	}
}
