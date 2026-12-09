package com.akf.garden.command;

import com.akf.garden.almanac.GardenAlmanac;
import com.akf.garden.block.BreedFlowerBlock;
import com.akf.garden.block.BreedFlowerBlockEntity;
import com.akf.garden.block.BreedingBedBlockEntity;
import com.akf.garden.block.FlowerActions;
import com.akf.garden.block.FlowerStage;
import com.akf.garden.breeding.FlowerFitness;
import com.akf.garden.breeding.GardenRules;
import com.akf.garden.breeding.NaturalCrossing;
import com.akf.garden.breeding.Pollination;
import com.akf.garden.breeding.Randoms;
import com.akf.garden.component.GenomeData;
import com.akf.garden.config.ConfigManager;
import com.akf.garden.config.ServerConfig;
import com.akf.garden.core.appearance.Phenotype;
import com.akf.garden.core.appearance.VarietyKey;
import com.akf.garden.core.fitness.Environment;
import com.akf.garden.core.fitness.Fitness;
import com.akf.garden.core.fitness.LastBloom;
import com.akf.garden.core.genome.GenomeNotation;
import com.akf.garden.core.kinship.Ancestor;
import com.akf.garden.core.kinship.Ancestors;
import com.akf.garden.core.kinship.Lineage;
import com.akf.garden.data.GardenColors;
import com.akf.garden.env.EnvironmentReader;
import com.akf.garden.item.FlowerText;
import com.akf.garden.registry.ModDataComponents;
import com.akf.garden.registry.ModStrains;
import com.akf.garden.state.RegistryState;
import com.akf.garden.state.ShowState;
import com.akf.garden.show.GardenShow;
import com.akf.garden.data.ShowThemes;
import com.akf.garden.strain.Strain;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * {@code /akgarden}（管理者用、設計書 12.1）。確かめ用の {@code give}・{@code inspect}・{@code grow}。
 *
 * <pre>
 *   /akgarden give &lt;系統&gt; plant|seeds &lt;遺伝子&gt;   例：/akgarden give tulip plant RYbD-sLLPn-111111/rybd-SLlPn-111111
 *   /akgarden inspect                            見ている品種の花の遺伝子・見た目・持ち主・先祖・適合度・環境・近交・家系
 *   /akgarden grow                               見ている品種の花を1段進める（受粉した「咲き」は「種」に）
 *   /akgarden cross                              見ている「咲き」の花で、自然な掛け合わせを1回試す（抽選なし）
 *   /akgarden bed finish                         見ている育種の苗床の世代を、すぐ最後まで進める
 *   /akgarden almanac fill|clear [プレイヤー]      図鑑を埋める・消す
 *   /akgarden registry list|remove &lt;登録番号&gt;     登録品種の一覧・名簿から消す
 *   /akgarden show judge|info|theme &lt;お題&gt;        品評会の結果をすぐ出す・今の回を見る・お題を変える
 *   /akgarden reload                             設定ファイル（config/ak_garden.json）を読み直す
 * </pre>
 */
public final class GardenCommand {
	private GardenCommand() {
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("akgarden")
				.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
				.then(Commands.literal("give")
						.then(Commands.argument("strain", StringArgument.word())
								.suggests(SuggestionProviders.serverOnly((server, c, b) -> SuggestionContext.suggest(ModStrains.all().stream().map(Strain::id), b)))
								.then(Commands.literal("plant")
										.then(Commands.argument("genome", StringArgument.greedyString())
												.executes(c -> give(c, false))))
								.then(Commands.literal("seeds")
										.then(Commands.argument("genome", StringArgument.greedyString())
												.executes(c -> give(c, true))))))
				.then(Commands.literal("inspect")
						.executes(GardenCommand::inspect))
				.then(Commands.literal("grow")
						.executes(GardenCommand::grow))
				.then(Commands.literal("cross")
						.executes(GardenCommand::cross))
				.then(Commands.literal("bed")
						.then(Commands.literal("finish")
								.executes(GardenCommand::bedFinish)))
				.then(Commands.literal("almanac")
						.then(Commands.literal("fill")
								.executes(c -> almanac(c, true, c.getSource().getPlayerOrException()))
								.then(Commands.argument("player", EntityArgument.player())
										.executes(c -> almanac(c, true, EntityArgument.getPlayer(c, "player")))))
						.then(Commands.literal("clear")
								.executes(c -> almanac(c, false, c.getSource().getPlayerOrException()))
								.then(Commands.argument("player", EntityArgument.player())
										.executes(c -> almanac(c, false, EntityArgument.getPlayer(c, "player"))))))
				.then(Commands.literal("registry")
						.then(Commands.literal("list")
								.executes(GardenCommand::registryList))
						.then(Commands.literal("remove")
								.then(Commands.argument("id", IntegerArgument.integer(1))
										.executes(GardenCommand::registryRemove))))
				.then(Commands.literal("show")
						.then(Commands.literal("judge")
								.executes(GardenCommand::showJudge))
						.then(Commands.literal("info")
								.executes(GardenCommand::showInfo))
						.then(Commands.literal("theme")
								.then(Commands.argument("theme", StringArgument.greedyString())
										.suggests(SuggestionProviders.serverOnly((server, c, b) -> SuggestionContext.suggest(ShowThemes.all().stream().map(t -> t.id().toString()), b)))
										.executes(GardenCommand::showTheme))))
				.then(Commands.literal("reload")
						.executes(GardenCommand::reload)));
	}

	/** 設定ファイルを読み直す（設計書 8.1）。データパックは {@code /reload} で読み直す。 */
	private static int reload(CommandContext<CommandSourceStack> c) {
		ServerConfig.reload(c.getSource().getServer());
		c.getSource().sendSuccess(() -> Component.translatable("command.ak_garden.reload", ConfigManager.path().getFileName().toString()), true);
		return 1;
	}

	private static int showJudge(CommandContext<CommandSourceStack> c) {
		GardenShow.judgeNow(c.getSource().getServer());
		c.getSource().sendSuccess(() -> Component.translatable("command.ak_garden.show.judged", ShowState.get(c.getSource().getServer()).show() + 1), true);
		return 1;
	}

	private static int showInfo(CommandContext<CommandSourceStack> c) {
		var server = c.getSource().getServer();
		GardenShow.tick(server);
		ShowState state = ShowState.get(server);
		ShowThemes.Theme theme = GardenShow.currentTheme(server);
		Component themeName = theme == null ? Component.translatable("show.ak_garden.no_theme") : theme.name();
		c.getSource().sendSuccess(() -> Component.translatable("command.ak_garden.show.info", state.show() + 1, themeName,
				GardenShow.daysLeft(state.show(), GardenAlmanac.day(server)), state.entries().size()), false);
		for (ShowState.Entry e : state.entries()) {
			c.getSource().sendSuccess(() -> Component.translatable("command.ak_garden.show.entry", e.name(),
					Component.translatable("show.ak_garden.division." + e.division()), e.score()), false);
		}
		return 1;
	}

	private static int showTheme(CommandContext<CommandSourceStack> c) {
		String id = StringArgument.getString(c, "theme");
		ShowThemes.Theme theme = ShowThemes.byId(id);
		if (theme == null) {
			c.getSource().sendFailure(Component.translatable("command.ak_garden.show.unknown_theme", id));
			return 0;
		}
		GardenShow.tick(c.getSource().getServer());
		ShowState.get(c.getSource().getServer()).setTheme(id);
		c.getSource().sendSuccess(() -> Component.translatable("command.ak_garden.show.theme_set", theme.name()), true);
		return 1;
	}

	private static int almanac(CommandContext<CommandSourceStack> c, boolean fill, ServerPlayer target) {
		if (fill) GardenAlmanac.fill(target);
		else GardenAlmanac.clear(target);
		Component name = target.getDisplayName();
		c.getSource().sendSuccess(() -> Component.translatable(fill ? "command.ak_garden.almanac.filled" : "command.ak_garden.almanac.cleared", name), true);
		return 1;
	}

	private static int registryList(CommandContext<CommandSourceStack> c) {
		RegistryState registry = RegistryState.get(c.getSource().getServer());
		if (registry.all().isEmpty()) {
			c.getSource().sendSuccess(() -> Component.translatable("command.ak_garden.registry.empty"), false);
			return 0;
		}
		for (RegistryState.Entry e : registry.all()) {
			c.getSource().sendSuccess(() -> Component.translatable("command.ak_garden.registry.line", e.id(), e.name(), e.creatorName(), e.variety()), false);
		}
		return registry.all().size();
	}

	private static int registryRemove(CommandContext<CommandSourceStack> c) {
		int id = IntegerArgument.getInteger(c, "id");
		RegistryState registry = RegistryState.get(c.getSource().getServer());
		RegistryState.Entry e = registry.byId(id);
		if (e == null || !registry.remove(id)) {
			c.getSource().sendFailure(Component.translatable("command.ak_garden.registry.unknown", id));
			return 0;
		}
		GardenAlmanac.broadcastRegistry(c.getSource().getServer());
		c.getSource().sendSuccess(() -> Component.translatable("command.ak_garden.registry.removed", id, e.name()), true);
		return 1;
	}

	private static int give(CommandContext<CommandSourceStack> c, boolean seeds) throws CommandSyntaxException {
		ServerPlayer player = c.getSource().getPlayerOrException();
		Strain strain = ModStrains.byId(StringArgument.getString(c, "strain"));
		if (strain == null) {
			c.getSource().sendFailure(Component.translatable("command.ak_garden.unknown_strain", StringArgument.getString(c, "strain")));
			return 0;
		}
		GenomeData genome;
		try {
			genome = GenomeData.of(GenomeNotation.parseGenome(StringArgument.getString(c, "genome")));
		} catch (IllegalArgumentException e) {
			c.getSource().sendFailure(Component.translatable("command.ak_garden.bad_genome", e.getMessage()));
			return 0;
		}
		ItemStack stack = new ItemStack(seeds ? strain.seeds() : strain.plant());
		stack.set(ModDataComponents.GENOME, genome);
		Component name = stack.getHoverName();
		FlowerActions.give(player, stack, player.level(), player.blockPosition());
		c.getSource().sendSuccess(() -> Component.translatable("command.ak_garden.given", name, GenomeNotation.format(genome.genome())), false);
		return 1;
	}

	/** 見ている品種の花の場所。見ていなければ {@code null}（失敗を知らせる）。 */
	private static BlockPos lookedFlower(CommandContext<CommandSourceStack> c, ServerPlayer player) {
		HitResult hit = player.pick(6.0, 1.0f, false);
		if (hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK) {
			BlockPos pos = blockHit.getBlockPos();
			if (player.level().getBlockState(pos).getBlock() instanceof BreedFlowerBlock
					&& player.level().getBlockEntity(pos) instanceof BreedFlowerBlockEntity flower && flower.genome() != null) {
				return pos;
			}
		}
		c.getSource().sendFailure(Component.translatable("command.ak_garden.not_a_flower"));
		return null;
	}

	private static int grow(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ServerPlayer player = c.getSource().getPlayerOrException();
		BlockPos pos = lookedFlower(c, player);
		if (pos == null) return 0;
		ServerLevel level = player.level();
		FlowerStage stage = level.getBlockState(pos).getValue(BreedFlowerBlock.STAGE);
		if (stage.isGrowing()) {
			if (!FlowerActions.grow(level, pos)) {
				c.getSource().sendFailure(Component.translatable("command.ak_garden.did_not_bloom"));
				return 0;
			}
		} else if (!FlowerActions.ripen(level, pos)) {
			c.getSource().sendFailure(Component.translatable("command.ak_garden.cannot_grow", stage.getSerializedName()));
			return 0;
		}
		String now = level.getBlockState(pos).getValue(BreedFlowerBlock.STAGE).getSerializedName();
		c.getSource().sendSuccess(() -> Component.translatable("command.ak_garden.grown", now), false);
		return 1;
	}

	private static int cross(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ServerPlayer player = c.getSource().getPlayerOrException();
		BlockPos pos = lookedFlower(c, player);
		if (pos == null) return 0;
		if (!NaturalCrossing.cross(player.level(), pos, Randoms.of(player.level().getRandom()))) {
			c.getSource().sendFailure(Component.translatable("command.ak_garden.cross_failed"));
			return 0;
		}
		c.getSource().sendSuccess(() -> Component.translatable("command.ak_garden.crossed"), false);
		return 1;
	}

	private static int bedFinish(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ServerPlayer player = c.getSource().getPlayerOrException();
		HitResult hit = player.pick(6.0, 1.0f, false);
		if (!(hit instanceof BlockHitResult blockHit) || hit.getType() != HitResult.Type.BLOCK
				|| !(player.level().getBlockEntity(blockHit.getBlockPos()) instanceof BreedingBedBlockEntity bed)) {
			c.getSource().sendFailure(Component.translatable("command.ak_garden.not_a_bed"));
			return 0;
		}
		if (!bed.finishNow()) {
			c.getSource().sendFailure(Component.translatable("command.ak_garden.bed_not_running"));
			return 0;
		}
		c.getSource().sendSuccess(() -> Component.translatable("command.ak_garden.bed_finished"), false);
		return 1;
	}

	private static int inspect(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ServerPlayer player = c.getSource().getPlayerOrException();
		BlockPos pos = lookedFlower(c, player);
		if (pos == null) return 0;
		BreedFlowerBlock block = (BreedFlowerBlock) player.level().getBlockState(pos).getBlock();
		BreedFlowerBlockEntity flower = (BreedFlowerBlockEntity) player.level().getBlockEntity(pos);
		GenomeData genome = flower.genome();
		VarietyKey key = VarietyKey.of(block.strainId(), Phenotype.of(genome.genome()), GardenColors.get());
		String owner = flower.owner() == null ? "-" : nameOf(c.getSource(), flower.owner());
		CommandSourceStack source = c.getSource();
		source.sendSuccess(() -> Component.translatable("command.ak_garden.inspect.genome",
				Component.literal(GenomeNotation.format(genome.genome())).withStyle(ChatFormatting.AQUA)), false);
		source.sendSuccess(() -> Component.translatable("command.ak_garden.inspect.look", FlowerText.describe(key), key.toString()), false);
		source.sendSuccess(() -> Component.translatable("command.ak_garden.inspect.info",
				player.level().getBlockState(pos).getValue(BreedFlowerBlock.STAGE).getSerializedName(), owner,
				genome.visibleGeneration(), genome.totalGeneration(), genome.hiddenGenerations()), false);
		Ancestors ancestors = genome.ancestors();
		source.sendSuccess(() -> Component.translatable("command.ak_garden.inspect.family",
				Long.toHexString(genome.plantId()), ancestorText(ancestors.father()), ancestorText(ancestors.mother())), false);
		if (Phenotype.isSport(genome.genome())) {
			source.sendSuccess(() -> Component.translatable("command.ak_garden.inspect.sport").withStyle(ChatFormatting.LIGHT_PURPLE), false);
		}
		if (flower.pollen() != null) {
			Ancestor father = Pollination.ancestorOf(flower.pollen().strain(), flower.pollen().father());
			source.sendSuccess(() -> Component.translatable("command.ak_garden.inspect.pollinated", ancestorText(father)), false);
		}
		ServerLevel level = player.level();
		Environment env = EnvironmentReader.read(level, pos);
		Environment.Factors factors = EnvironmentReader.factors(level, pos);
		Fitness fitness = FlowerFitness.refresh(level, pos, flower);
		source.sendSuccess(() -> Component.translatable("command.ak_garden.inspect.fitness",
				FlowerText.fitness(fitness.value()), FlowerText.misfits(fitness)), false);
		source.sendSuccess(() -> Component.translatable("command.ak_garden.inspect.environment",
				env.heat(), env.cold(), env.dry(), env.wet(), env.light(),
				Component.translatable("command.ak_garden.soil." + factors.soil().name().toLowerCase(java.util.Locale.ROOT)),
				yesNo(factors.waterNearby()), yesNo(factors.greenhouse()),
				FlowerText.biome(EnvironmentReader.biomeId(level, pos))), false);
		source.sendSuccess(() -> Component.translatable("command.ak_garden.inspect.blood",
				genome.inbreeding(), FlowerText.lineage(genome.lineage()),
				flower.seedRounds(), GardenRules.SEED_ROUNDS), false);
		if (flower.bloomAge() >= 0) {
			int lifespan = com.akf.garden.block.BreedFlowerBlock.lifespanRolls(level, flower);
			source.sendSuccess(() -> Component.translatable("command.ak_garden.inspect.lifespan", flower.bloomAge(), lifespan), false);
		}
		LastBloom bloom = genome.lastBloom();
		if (bloom != null) {
			source.sendSuccess(() -> Component.translatable("command.ak_garden.inspect.bloom",
					FlowerText.biome(bloom.biome()), bloom.fitness(), bloom.streak().visible(), bloom.streak().total()), false);
			if (bloom.isLandVariety(GardenRules.LAND)) source.sendSuccess(() -> FlowerText.landVariety(bloom.biome()), false);
		}
		return 1;
	}

	private static Component yesNo(boolean value) {
		return Component.translatable(value ? "command.ak_garden.yes" : "command.ak_garden.no");
	}

	private static String ancestorText(Ancestor a) {
		if (a == null) return "-";
		return a.variety() + " #" + Long.toHexString(a.plantId()) + (a.sport() ? " *" : "");
	}

	private static String nameOf(CommandSourceStack source, java.util.UUID uuid) {
		ServerPlayer online = source.getServer().getPlayerList().getPlayer(uuid);
		return online != null ? online.getGameProfile().name() : uuid.toString();
	}
}
