package com.akf.garden.show;

import com.akf.garden.almanac.GardenAlmanac;
import com.akf.garden.block.DisplayStandBlockEntity;
import com.akf.garden.block.FlowerVaseBlockEntity;
import com.akf.garden.component.BouquetData;
import com.akf.garden.item.Bouquets;
import com.akf.garden.block.FlowerActions;
import com.akf.garden.block.ShowSignBlockEntity;
import com.akf.garden.block.TrophyBlock;
import com.akf.garden.breeding.GardenRules;
import com.akf.garden.compat.trade.TradeCompat;
import com.akf.garden.breeding.Randoms;
import com.akf.garden.component.GenomeData;
import com.akf.garden.component.RibbonData;
import com.akf.garden.core.appearance.Phenotype;
import com.akf.garden.core.appearance.VarietyKey;
import com.akf.garden.core.goal.Goal;
import com.akf.garden.core.show.Ribbon;
import com.akf.garden.core.show.ShowScoring.Division;
import com.akf.garden.core.show.ThemePicker;
import com.akf.garden.data.GardenColors;
import com.akf.garden.data.ShowThemes;
import com.akf.garden.item.FlowerText;
import com.akf.garden.item.GoalTagItem;
import com.akf.garden.network.NoticeS2C;
import com.akf.garden.network.ShowInfoS2C;
import com.akf.garden.registry.ModBlocks;
import com.akf.garden.registry.ModDataComponents;
import com.akf.garden.registry.ModItems;
import com.akf.garden.state.AlmanacState;
import com.akf.garden.state.ShowState;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * 品評会（設計書 7章）：回の予定とお題、看板、申し込み、結果を出すこと。申し込んだ時にその場で点数を出して覚え、回が変わった時に結果を出す。
 * サーバーでだけ呼ぶ。
 */
public final class GardenShow {
	/** 回が変わったかを見る間隔（ティック）。 */
	private static final int CHECK_INTERVAL = 100;
	/** 看板の画面のボタンが使える、看板からの距離。 */
	private static final double USE_DISTANCE = 8;

	private GardenShow() {
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % CHECK_INTERVAL == 0) tick(server);
			if (server.getTickCount() % VillageShow.INTERVAL == 0) VillageShow.tick(server);
		});
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> deliver(handler.getPlayer(), ShowState.get(server).takePending(handler.getPlayer().getUUID())));
	}

	/** その日の回（0 から）。 */
	public static int showOf(int day) {
		return Math.max(0, day - 1) / GardenRules.SHOW_INTERVAL_DAYS;
	}

	/** 品評会の日まであと何日（品評会の日なら 0）。 */
	public static int daysLeft(int show, int day) {
		return Math.max(0, (show + 1) * GardenRules.SHOW_INTERVAL_DAYS - day);
	}

	/**
	 * 回が変わっていれば結果を出し、新しい回を始める。品評会を切っている間（{@link GardenRules#SHOW_ENABLED}）は何もしない
	 * （入に戻すと、その日の回から始まる。申し込みが残っていれば、その回の結果を1回だけ出す。設計書 7.4）。
	 */
	public static void tick(MinecraftServer server) {
		if (!GardenRules.SHOW_ENABLED) return;
		ShowState state = ShowState.get(server);
		int now = showOf(GardenAlmanac.day(server));
		if (state.show() < 0) start(server, now);
		else if (now > state.show()) {
			judge(server);
			start(server, now);
		}
	}

	/** すぐ結果を出して、次の回を始める（{@code /akgarden show judge}）。 */
	public static void judgeNow(MinecraftServer server) {
		ShowState state = ShowState.get(server);
		judge(server);
		start(server, Math.max(state.show() + 1, showOf(GardenAlmanac.day(server))));
	}

	/** 新しい回を始め、お題を選んで知らせる。 */
	public static void start(MinecraftServer server, int show) {
		ShowState state = ShowState.get(server);
		ShowThemes.Theme theme = ThemePicker.pick(ShowThemes.all(), ShowThemes.Theme::difficulty, t -> t.id().toString(), show, state.theme(),
				Randoms.of(server.overworld().getRandom()));
		state.start(show, theme == null ? "" : theme.id().toString());
		Component message = Component.translatable("show.ak_garden.started", show + 1, themeName(theme),
				daysLeft(show, GardenAlmanac.day(server))).withStyle(ChatFormatting.GOLD);
		for (ServerPlayer p : server.getPlayerList().getPlayers()) NoticeS2C.send(p, null, message, NoticeS2C.SOUND_NONE);
	}

	/** 今の回のお題（無ければ {@code null}）。 */
	public static ShowThemes.Theme currentTheme(MinecraftServer server) {
		return ShowThemes.byId(ShowState.get(server).theme());
	}

	private static Component themeName(ShowThemes.Theme theme) {
		return theme == null ? Component.translatable("show.ak_garden.no_theme") : theme.name();
	}

	/** 今の回の結果を出す：部門ごとに順位を付け、基準点で賞を決め、知らせてリボンを渡す（つないでいない人は次につないだ時）。 */
	static void judge(MinecraftServer server) {
		ShowState state = ShowState.get(server);
		List<ShowState.Entry> entries = state.takeEntries();
		if (entries.isEmpty()) return;
		Map<String, List<ShowState.Entry>> byDivision = new LinkedHashMap<>();
		for (ShowState.Entry e : entries) byDivision.computeIfAbsent(e.division(), d -> new ArrayList<>()).add(e);
		Map<UUID, List<ShowState.Result>> byPlayer = new LinkedHashMap<>();
		AlmanacState almanac = AlmanacState.get(server);
		for (List<ShowState.Entry> list : byDivision.values()) {
			list.sort(Comparator.comparingInt(ShowState.Entry::score).reversed());
			for (int i = 0; i < list.size(); i++) {
				ShowState.Entry e = list.get(i);
				int rank = 1;
				while (rank - 1 < i && list.get(rank - 1).score() > e.score()) rank++;
				Ribbon ribbon = GardenRules.RIBBONS.of(e.score(), almanac.of(e.player()).varieties().size());
				String theme = e.division().equals(Division.THEME.id()) ? state.theme() : "";
				byPlayer.computeIfAbsent(e.player(), p -> new ArrayList<>())
						.add(new ShowState.Result(e.player(), state.show(), e.division(), e.score(), ribbon.id(), rank, list.size(), theme, e.village()));
			}
		}
		byPlayer.forEach((player, results) -> {
			state.setLastResults(player, results);
			ServerPlayer online = server.getPlayerList().getPlayer(player);
			if (online != null) deliver(online, results);
			else results.forEach(state::addPending);
		});
		VillageShow.celebrate(server, byPlayer);
	}

	/** 結果を知らせ、リボンを渡し、進捗に知らせる。 */
	static void deliver(ServerPlayer player, List<ShowState.Result> results) {
		for (ShowState.Result r : results) {
			Ribbon ribbon = Ribbon.byId(r.ribbon());
			if (ribbon == null) continue;
			// 結果は会話の欄に（出すかはクライアントだけの設定、設計書 8.4）
			NoticeS2C.send(player, null, resultLine(r).withStyle(ChatFormatting.GOLD), NoticeS2C.SOUND_NONE);
			if (ribbon != Ribbon.EFFORT) {
				GardenAlmanac.diary(player.level().getServer(), player.getUUID(), GardenAlmanac.DIARY_SHOW, r.division(), r.ribbon());
			}
			ShowThemes.Theme theme = r.theme().isEmpty() ? null : ShowThemes.byId(r.theme());
			ItemStack stack = new ItemStack(ribbonItem(ribbon));
			stack.set(ModDataComponents.RIBBON, ribbonData(r, theme));
			FlowerActions.give(player, stack, player.level(), player.blockPosition());
			TradeCompat.prize(player, ribbon, r.village());
			if (ribbon == Ribbon.GOLD) {
				// 部門で初めての金賞なら、トロフィーも渡す（設計書 7.5）
				TrophyBlock trophy = ModBlocks.trophyFor(r.division());
				if (trophy != null && ShowState.get(player.level().getServer()).awardTrophy(player.getUUID(), r.division())) {
					FlowerActions.give(player, new ItemStack(trophy), player.level(), player.blockPosition());
					player.sendSystemMessage(Component.translatable("show.ak_garden.trophy",
							Component.translatable("show.ak_garden.division." + r.division())).withStyle(ChatFormatting.LIGHT_PURPLE));
				}
				GardenAlmanac.event(player.level().getServer(), player.getUUID(), GardenAlmanac.SHOW_GOLD);
				if (r.division().equals(Division.THEME.id())) GardenAlmanac.event(player.level().getServer(), player.getUUID(), GardenAlmanac.THEME_GOLD);
				if (r.village()) GardenAlmanac.event(player.level().getServer(), player.getUUID(), GardenAlmanac.VILLAGE_GOLD);
			}
		}
	}

	/** リボンの付加情報。お題の部なら、お題の名前と絵柄・色も入れる（設計書 7.5）。 */
	static RibbonData ribbonData(ShowState.Result r, ShowThemes.Theme theme) {
		if (theme == null) return new RibbonData(r.show() + 1, r.division(), r.score(), Optional.empty(), Optional.empty(), Optional.empty());
		return new RibbonData(r.show() + 1, r.division(), r.score(), Optional.of(theme.name()), Optional.of(theme.ribbonEmblem()),
				Optional.of(theme.ribbonColor()));
	}

	/** 「第2回 庭の部：銀賞 62点（3人中 1位）」。 */
	public static MutableComponent resultLine(ShowState.Result r) {
		return Component.translatable("show.ak_garden.result", r.show() + 1, Component.translatable("show.ak_garden.division." + r.division()),
				Component.translatable("show.ak_garden.ribbon." + r.ribbon()), r.score(), r.total(), r.rank());
	}

	public static Item ribbonItem(Ribbon ribbon) {
		return switch (ribbon) {
			case GOLD -> ModItems.GOLD_RIBBON;
			case SILVER -> ModItems.SILVER_RIBBON;
			case BRONZE -> ModItems.BRONZE_RIBBON;
			case EFFORT -> ModItems.EFFORT_RIBBON;
		};
	}

	// ---- 看板

	/** 看板を立てた：その人の今の看板にする（前の看板は使えなくなる）。 */
	public static void registerSign(ServerPlayer player, BlockPos pos) {
		ShowState.get(player.level().getServer()).setSign(player.getUUID(), GlobalPos.of(player.level().dimension(), pos));
	}

	/** 持ち主の今の看板か。 */
	public static boolean isActive(ServerLevel level, BlockPos pos, UUID owner) {
		if (owner == null) return false;
		GlobalPos sign = ShowState.get(level.getServer()).signs().get(owner);
		return sign != null && sign.dimension().equals(level.dimension()) && sign.pos().equals(pos);
	}

	/** 同じ次元の、ほかの人の今の看板（庭の範囲が重なった時に、近い方の看板の庭に数えるため）。 */
	static List<BlockPos> otherSigns(ServerLevel level, UUID owner) {
		List<BlockPos> out = new ArrayList<>();
		ShowState.get(level.getServer()).signs().forEach((player, pos) -> {
			if (!player.equals(owner) && pos.dimension().equals(level.dimension())) out.add(pos.pos());
		});
		return out;
	}

	/** 看板の画面を開く（中身を送る）。 */
	public static void openSign(ServerPlayer player, BlockPos pos) {
		if (!(player.level().getBlockEntity(pos) instanceof ShowSignBlockEntity sign)) return;
		if (!GardenRules.SHOW_ENABLED) {
			// 品評会を切っている：看板は飾りとして使える（設計書 7.4）
			player.sendOverlayMessage(Component.translatable("message.ak_garden.show.closed").withStyle(ChatFormatting.YELLOW));
			return;
		}
		ServerLevel level = player.level();
		MinecraftServer server = level.getServer();
		ShowState state = ShowState.get(server);
		if (state.show() < 0) tick(server);
		boolean owner = player.getUUID().equals(sign.owner());
		boolean active = isActive(level, pos, sign.owner());
		int day = GardenAlmanac.day(server);
		ShowThemes.Theme theme = currentTheme(server);
		ShowInfoS2C.Header header = new ShowInfoS2C.Header(pos, owner, active, state.show() + 1, daysLeft(state.show(), day),
				VillageShow.isVillageSign(level, pos));
		ShowInfoS2C.ThemeView themeView = theme == null ? new ShowInfoS2C.ThemeView(Optional.empty(), Goal.ANY, "")
				: new ShowInfoS2C.ThemeView(Optional.of(theme.name()), theme.goal(), theme.biome() == null ? "" : theme.biome());
		List<ShowInfoS2C.EntryView> entries = new ArrayList<>();
		for (ShowState.Entry e : state.entries()) if (e.player().equals(player.getUUID())) entries.add(new ShowInfoS2C.EntryView(e.division(), e.score()));
		List<ShowInfoS2C.StandView> stands = new ArrayList<>();
		if (owner && active) {
			for (DisplayStandBlockEntity stand : ShowJudge.stands(level, pos)) {
				stands.add(new ShowInfoS2C.StandView(stand.getBlockPos(), describe(stand), false));
			}
			for (FlowerVaseBlockEntity vase : ShowJudge.vases(level, pos)) {
				stands.add(new ShowInfoS2C.StandView(vase.getBlockPos(), describe(vase), true));
			}
		}
		List<Component> results = new ArrayList<>();
		for (ShowState.Result r : state.lastResults(player.getUUID())) results.add(resultLine(r));
		ServerPlayNetworking.send(player, new ShowInfoS2C(header, themeView, entries, stands, results));
	}

	/** 花瓶の行：「花瓶：そろいの花束（5本・点 45）」。 */
	private static Component describe(FlowerVaseBlockEntity vase) {
		BouquetData flowers = vase.flowers();
		return Component.translatable("screen.ak_garden.show.vase", Component.translatable("item.ak_garden.bouquet." + Bouquets.style(flowers).id()),
				flowers.flowers().size(), Bouquets.score(flowers));
	}

	private static Component describe(DisplayStandBlockEntity stand) {
		GenomeData genome = stand.genome();
		if (genome == null || stand.flowerBlock() == null) return Component.literal("-");
		return FlowerText.describe(VarietyKey.of(stand.flowerBlock().strainId(), Phenotype.of(genome.genome()), GardenColors.get()));
	}

	/** 看板の画面のボタン（設計書 7.2・7.5）。 */
	public static void action(ServerPlayer player, BlockPos signPos, String action, BlockPos standPos) {
		ServerLevel level = player.level();
		if (!(level.getBlockEntity(signPos) instanceof ShowSignBlockEntity sign)) return;
		if (!GardenRules.SHOW_ENABLED) {
			tell(player, "closed");
			return;
		}
		if (player.distanceToSqr(Vec3.atCenterOf(signPos)) > USE_DISTANCE * USE_DISTANCE) {
			tell(player, "too_far");
			return;
		}
		MinecraftServer server = level.getServer();
		if (action.equals("copy_theme")) {
			copyTheme(player, currentTheme(server));
			openSign(player, signPos);
			return;
		}
		if (!player.getUUID().equals(sign.owner())) {
			tell(player, "not_owner");
			return;
		}
		if (!isActive(level, signPos, sign.owner())) {
			tell(player, "inactive");
			return;
		}
		Division division = Division.byId(action);
		if (division == null) return;
		int score;
		if (division == Division.BOUQUET) {
			if (standPos.distSqr(signPos) > (double) GardenRules.SHOW_STAND_RANGE * GardenRules.SHOW_STAND_RANGE
					|| !(level.getBlockEntity(standPos) instanceof FlowerVaseBlockEntity vase) || (score = ShowJudge.bouquet(vase)) < 0) {
				tell(player, "no_vase");
				return;
			}
		} else if (division == Division.GARDEN) {
			score = ShowJudge.garden(level, signPos, player.getUUID(), otherSigns(level, player.getUUID()));
			if (score < 0) {
				tell(player, "no_bloom");
				return;
			}
		} else {
			if (standPos.distSqr(signPos) > (double) GardenRules.SHOW_STAND_RANGE * GardenRules.SHOW_STAND_RANGE
					|| !(level.getBlockEntity(standPos) instanceof DisplayStandBlockEntity stand) || stand.genome() == null) {
				tell(player, "no_plant");
				return;
			}
			if (division == Division.THEME && currentTheme(server) == null) {
				tell(player, "no_theme");
				return;
			}
			score = division == Division.SINGLE ? ShowJudge.single(stand) : ShowJudge.theme(stand, currentTheme(server));
		}
		enter(player, division, score, VillageShow.isVillageSign(level, signPos));
		openSign(player, signPos);
	}

	/** 申し込む（点数の高い方を残す）。 */
	public static void enter(ServerPlayer player, Division division, int score) {
		enter(player, division, score, false);
	}

	/** 申し込む（点数の高い方を残す）。{@code village} は村の看板からの申し込みか（設計書 7.4.2）。 */
	public static void enter(ServerPlayer player, Division division, int score, boolean village) {
		ShowState state = ShowState.get(player.level().getServer());
		if (state.show() < 0) tick(player.level().getServer());
		ShowState.Entry before = state.entry(player.getUUID(), division.id());
		Component name = Component.translatable("show.ak_garden.division." + division.id());
		if (state.enter(new ShowState.Entry(player.getUUID(), player.getGameProfile().name(), division.id(), score, village))) {
			player.sendSystemMessage(Component.translatable("message.ak_garden.show.entered", name, score).withStyle(ChatFormatting.GREEN));
		} else {
			player.sendSystemMessage(Component.translatable("message.ak_garden.show.kept", name, score, before.score()).withStyle(ChatFormatting.YELLOW));
		}
	}

	/** 手に持った目標の札に、お題を写す。 */
	static void copyTheme(ServerPlayer player, ShowThemes.Theme theme) {
		if (theme == null) {
			tell(player, "no_theme");
			return;
		}
		for (InteractionHand hand : InteractionHand.values()) {
			ItemStack stack = player.getItemInHand(hand);
			if (stack.getItem() instanceof GoalTagItem) {
				if (theme.goal().isEmpty()) stack.remove(ModDataComponents.GOAL);
				else stack.set(ModDataComponents.GOAL, theme.goal());
				tell(player, "copied");
				return;
			}
		}
		tell(player, "no_goal_tag");
	}

	private static void tell(ServerPlayer player, String key) {
		player.sendSystemMessage(Component.translatable("message.ak_garden.show." + key).withStyle(ChatFormatting.YELLOW));
	}
}
