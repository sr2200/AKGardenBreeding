package com.akf.garden.test.client;

import com.akf.garden.almanac.GardenAlmanac;
import com.akf.garden.block.BreedFlowerBlock;
import com.akf.garden.block.BreedingBedBlockEntity;
import com.akf.garden.block.DisplayStandBlock;
import com.akf.garden.block.FlowerActions;
import com.akf.garden.block.FlowerStage;
import com.akf.garden.block.ShowSignBlockEntity;
import com.akf.garden.client.AlmanacScreen;
import com.akf.garden.client.BreedingBedScreen;
import com.akf.garden.client.ShowScreen;
import com.akf.garden.component.GenomeData;
import com.akf.garden.core.appearance.Traits.Form;
import com.akf.garden.core.genome.GenomeNotation;
import com.akf.garden.core.goal.Goal;
import com.akf.garden.registry.ModBlocks;
import com.akf.garden.registry.ModDataComponents;
import com.akf.garden.registry.ModItems;
import com.akf.garden.show.GardenShow;
import com.akf.garden.test.AutotestReport;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Screenshots for the download page (Docs/release/post-draft.md), taken by shots.bat (runClientGameTestShots, system
 * property {@code ak.autotest.shots}; the other client cases do not run then). A normal world with a fixed seed: a
 * flower garden (five rows of blooming flowers of four strains on flowerbed soil) built on flattened ground at spawn,
 * with a breeding bed, a seed shelf, a display stand and a show sign beside it. The images (1920x1080, Japanese) go to
 * {@code ak.shots.dir}:
 * <ul>
 * <li>garden.png: the garden from above at an angle
 * <li>almanac.png: the almanac (filled), the first tab
 * <li>breeding_bed.png: the breeding bed running, with three parents, mulch and a goal tag
 * <li>show.png: the show sign's screen
 * </ul>
 */
final class PostScreenshots {
	/** World seed (the same as AK Trade Expansion's screenshots: plains around spawn). */
	private static final String SEED = "20261114";
	private static final int WIDTH = 1920;
	private static final int HEIGHT = 1080;
	/** Half the size of the flattened ground around the garden. */
	private static final int CLEAR = 14;

	/** One row of the garden: the strain's block and the genomes (one set, so pure lines) that repeat along it. */
	private record Row(BreedFlowerBlock block, String... genomes) {
	}

	private static final List<Row> ROWS = List.of(
			new Row(ModBlocks.TULIP, "RybD-SLlPn", "RYbD-SLlPn", "rYbD-SLlPn", "rybD-SLlPn", "Rybd-SLlPn", "RyBD-sLlpn"),
			new Row(ModBlocks.DAISY, "rYbD-SLLPn", "rybD-SLlPn", "ryBD-SLlPn", "Rybd-SllPn", "RyBD-SLlpn"),
			new Row(ModBlocks.ROSE, "RybD-sLLPn", "Rybd-sLLPn", "rybD-sLLPn", "RYbD-sLLpn", "RyBD-sLLPn"),
			new Row(ModBlocks.BELL, "rybD-SllPn", "RyBD-SLLPn", "ryBD-SLlPn", "RyBd-SLlPn", "RybD-SLLPn"),
			new Row(ModBlocks.TULIP, "RyBD-sLlPn", "Rybd-sLlpn", "rYbD-sLlPn", "RYbD-sLlpn", "rybD-sLlPn", "ryBD-sLlPn"));
	/** Adaptation genes of every flower in the garden (a little hardy, nothing else: the plains suit it). */
	private static final String ADAPT = "000001";

	private PostScreenshots() {
	}

	/** The garden's center on the ground (the soil's height) and the row of blocks beside it. */
	private record Garden(BlockPos center, BlockPos bed, BlockPos shelf, BlockPos stand, BlockPos sign) {
	}

	static void run(ClientGameTestContext context) {
		Path dir = Path.of(System.getProperty("ak.shots.dir", AutotestReport.directory().resolve("post-screenshots").toString()));
		List<String> failed = new ArrayList<>();
		ClientScreenCases.setLanguage(context, ClientScreenCases.LANGUAGE);
		// Before the world: the integrated server takes its view distance from here when it starts.
		context.runOnClient(client -> {
			client.options.renderDistance().set(8);
			client.options.bobView().set(false);
		});
		TestSingleplayerContext world = context.worldBuilder().adjustSettings(PostScreenshots::normalWorld).create();
		try {
			context.getInput().resizeWindow(WIDTH, HEIGHT);
			context.runOnClient(client -> {
				client.options.guiScale().set(0);
				client.resizeGui();
				// No hotbar or chat in the pictures (screens are still drawn).
				if (!client.gui.hud.isHidden()) client.gui.hud.toggle();
			});
			world.getServer().runCommand("time set 6000");
			world.getServer().runCommand("weather clear");
			Garden garden = world.getServer().computeOnServer(PostScreenshots::buildGarden);
			AutotestReport.LOGGER.info("SHOTS garden at {}", garden.center());

			shot(failed, "garden", () -> gardenShot(context, world, garden, dir));
			shot(failed, "almanac", () -> almanacShot(context, world, garden, dir));
			shot(failed, "breeding_bed", () -> bedShot(context, world, garden, dir));
			shot(failed, "show", () -> showShot(context, world, garden, dir));
		} finally {
			context.setScreen(() -> null);
			context.runOnClient(client -> {
				if (client.gui.hud.isHidden()) client.gui.hud.toggle();
			});
			world.close();
			context.getInput().resizeWindow(854, 480);
			context.runOnClient(client -> {
				client.options.guiScale().set(0);
				client.options.renderDistance().set(5);
				client.resizeGui();
			});
		}
		if (!failed.isEmpty()) throw new AssertionError("screenshots not taken: " + failed + " (see the log)");
	}

	private interface Shot {
		void take() throws Exception;
	}

	private static void shot(List<String> failed, String name, Shot shot) {
		try {
			shot.take();
		} catch (Throwable t) {
			AutotestReport.LOGGER.error("Screenshot {} failed", name, t);
			failed.add(name);
		}
	}

	private static void normalWorld(WorldCreationUiState creator) {
		var preset = creator.getSettings().worldgenLoadContext().lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.NORMAL);
		creator.setWorldType(new WorldCreationUiState.WorldTypeEntry(preset));
		creator.setSeed(SEED);
		creator.setGenerateStructures(true);
	}

	// ---- the world

	/**
	 * Flattens the ground around spawn (grass on dirt, the air above cleared), lays five rows of flowerbed soil with
	 * dirt paths between, plants a blooming flower on every soil block, and puts the garden blocks south of the rows.
	 */
	private static Garden buildGarden(MinecraftServer server) {
		ServerLevel level = server.overworld();
		// The player's own flowers: the show's garden division counts them.
		java.util.UUID owner = player(server).getUUID();
		BlockPos spawn = level.getRespawnData().pos();
		int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spawn.getX(), spawn.getZ());
		BlockPos center = new BlockPos(spawn.getX(), y, spawn.getZ());
		for (int dx = -CLEAR; dx <= CLEAR; dx++) {
			for (int dz = -CLEAR; dz <= CLEAR; dz++) {
				BlockPos column = center.offset(dx, 0, dz);
				for (int dy = -4; dy <= 16; dy++) {
					Block block = dy < -1 ? Blocks.DIRT : dy == -1 ? Blocks.GRASS_BLOCK : Blocks.AIR;
					level.setBlock(column.above(dy), block.defaultBlockState(), Block.UPDATE_CLIENTS);
				}
			}
		}
		// Rows of soil at z = -4, -2, 0, 2, 4 (relative), dirt paths between, x from -6 to 6.
		for (int r = 0; r < ROWS.size(); r++) {
			Row row = ROWS.get(r);
			int dz = -4 + r * 2;
			for (int dx = -6; dx <= 6; dx++) {
				BlockPos soil = center.offset(dx, -1, dz);
				level.setBlockAndUpdate(soil, ModBlocks.FLOWERBED_SOIL.defaultBlockState());
				String genes = row.genomes()[Math.floorMod(dx + r, row.genomes().length)] + "-" + ADAPT;
				GenomeData genome = GenomeData.of(GenomeNotation.parseGenome(genes));
				if (FlowerActions.plant(level, soil.above(), row.block(), genome, FlowerStage.BUD, owner)) {
					FlowerActions.grow(level, soil.above());
				} else {
					AutotestReport.LOGGER.warn("SHOTS could not plant {} at {}", genes, soil.above());
				}
				if (r < ROWS.size() - 1) level.setBlockAndUpdate(soil.south(), Blocks.DIRT_PATH.defaultBlockState());
			}
		}
		// A path around the rows, and the garden blocks south of it.
		for (int dx = -8; dx <= 8; dx++) {
			for (int dz = -6; dz <= 6; dz++) {
				if (Math.abs(dx) <= 6 && Math.abs(dz) <= 4) continue;
				if (Math.abs(dx) == 8 || Math.abs(dz) == 6 || Math.abs(dx) == 7 || Math.abs(dz) == 5) {
					level.setBlockAndUpdate(center.offset(dx, -1, dz), Blocks.DIRT_PATH.defaultBlockState());
				}
			}
		}
		BlockPos bed = center.offset(-3, 0, 7);
		BlockPos shelf = center.offset(-1, 0, 7);
		BlockPos stand = center.offset(1, 0, 7);
		BlockPos sign = center.offset(3, 0, 7);
		level.setBlockAndUpdate(bed, ModBlocks.BREEDING_BED.defaultBlockState());
		level.setBlockAndUpdate(shelf, ModBlocks.SEED_SHELF.defaultBlockState());
		level.setBlockAndUpdate(stand, ModBlocks.DISPLAY_STAND.defaultBlockState());
		DisplayStandBlock.place(level, stand, plant(ModItems.ROSE_PLANT, "RyBD-sLLpn-" + ADAPT));
		level.setBlockAndUpdate(sign, ModBlocks.SHOW_SIGN.defaultBlockState());
		for (int dx : new int[] {-8, 8}) {
			for (int dz : new int[] {-6, 6}) {
				level.setBlockAndUpdate(center.offset(dx, 0, dz), Blocks.OAK_FENCE.defaultBlockState());
				level.setBlockAndUpdate(center.offset(dx, 1, dz), Blocks.LANTERN.defaultBlockState());
			}
		}
		return new Garden(center, bed, shelf, stand, sign);
	}

	private static ItemStack plant(Item item, String genome) {
		ItemStack stack = new ItemStack(item);
		stack.set(ModDataComponents.GENOME, GenomeData.of(GenomeNotation.parseGenome(genome)));
		return stack;
	}

	// ---- the shots

	private static void gardenShot(ClientGameTestContext context, TestSingleplayerContext world, Garden garden, Path dir) {
		BlockPos c = garden.center();
		Vec3 target = new Vec3(c.getX() + 0.5, c.getY() + 0.3, c.getZ() + 0.5);
		Vec3 eye = new Vec3(c.getX() + 6.5, c.getY() + 5.0, c.getZ() + 10.5);
		view(context, world, eye, target);
		save(context, dir, "garden");
	}

	private static void almanacShot(ClientGameTestContext context, TestSingleplayerContext world, Garden garden, Path dir) {
		standByBlocks(context, world, garden);
		world.getServer().runOnServer(server -> {
			ServerPlayer player = player(server);
			GardenAlmanac.fill(player);
			GardenAlmanac.open(player);
		});
		context.waitFor(client -> client.gui.screen() instanceof AlmanacScreen, 100);
		context.waitTicks(10);
		save(context, dir, "almanac");
		context.setScreen(() -> null);
	}

	private static void bedShot(ClientGameTestContext context, TestSingleplayerContext world, Garden garden, Path dir) {
		standByBlocks(context, world, garden);
		world.getServer().runOnServer(server -> {
			ServerPlayer player = player(server);
			var bed = (BreedingBedBlockEntity) player.level().getBlockEntity(garden.bed());
			bed.setItem(0, plant(ModItems.TULIP_PLANT, "RyBD-sLlPn-" + ADAPT + "/RybD-SLlPn-" + ADAPT));
			bed.setItem(1, plant(ModItems.TULIP_PLANT, "ryBD-sLlpn-" + ADAPT + "/RybD-sLlPn-" + ADAPT));
			bed.setItem(2, plant(ModItems.TULIP_PLANT, "RybD-SLlPn-" + ADAPT));
			bed.setItem(BreedingBedBlockEntity.MULCH_SLOT, new ItemStack(ModItems.MULCH, 6));
			ItemStack goal = new ItemStack(ModItems.GOAL_TAG);
			goal.set(ModDataComponents.GOAL, Goal.ANY.withColor("purple").withForm(Form.DOUBLE));
			bed.setItem(BreedingBedBlockEntity.GOAL_SLOT, goal);
			if (!bed.tryStart()) AutotestReport.LOGGER.warn("SHOTS the breeding bed did not start: {}", bed.status());
			player.openMenu(bed);
		});
		context.waitFor(client -> client.gui.screen() instanceof BreedingBedScreen, 100);
		context.waitTicks(10);
		save(context, dir, "breeding_bed");
		world.getServer().runOnServer(server -> player(server).closeContainer());
		context.waitTicks(5);
	}

	private static void showShot(ClientGameTestContext context, TestSingleplayerContext world, Garden garden, Path dir) {
		standByBlocks(context, world, garden);
		world.getServer().runOnServer(server -> {
			ServerPlayer player = player(server);
			((ShowSignBlockEntity) player.level().getBlockEntity(garden.sign())).setOwner(player.getUUID());
			GardenShow.registerSign(player, garden.sign());
			GardenShow.tick(server);
			// Entered in the single plant (the stand beside the sign) and the garden divisions: the screen shows scores.
			GardenShow.action(player, garden.sign(), "single", garden.stand());
			GardenShow.action(player, garden.sign(), "garden", null);
			GardenShow.openSign(player, garden.sign());
		});
		context.waitFor(client -> client.gui.screen() instanceof ShowScreen, 100);
		context.waitTicks(10);
		save(context, dir, "show");
		context.setScreen(() -> null);
	}

	/** Survival, standing south of the garden blocks and looking north over the garden (the screens' background). */
	private static void standByBlocks(ClientGameTestContext context, TestSingleplayerContext world, Garden garden) {
		BlockPos c = garden.center();
		world.getServer().runCommand("gamemode survival @a");
		world.getServer().runCommand(String.format(Locale.ROOT, "tp @a %.2f %d %.2f 180 25", c.getX() + 0.5, c.getY(), c.getZ() + 9.5));
		context.waitTicks(10);
		waitForChunks(world);
		context.waitTicks(10);
	}

	/** Spectator at {@code eye} looking at {@code target}, chunks drawn. */
	private static void view(ClientGameTestContext context, TestSingleplayerContext world, Vec3 eye, Vec3 target) {
		world.getServer().runCommand("gamemode spectator @a");
		Vec3 d = target.subtract(eye);
		float yaw = (float) (Math.toDegrees(Math.atan2(d.z, d.x)) - 90);
		float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
		world.getServer().runCommand(String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f %.2f %.2f", eye.x, eye.y - 1.62, eye.z, yaw, pitch));
		context.waitTicks(10);
		waitForChunks(world);
		context.waitTicks(40);
	}

	/** Waits for the chunks to be drawn; far chunks still generating: take the picture with what is drawn by then. */
	private static void waitForChunks(TestSingleplayerContext world) {
		try {
			world.getConnection().waitForChunksRender(600);
		} catch (AssertionError e) {
			AutotestReport.LOGGER.warn("SHOTS chunks not all drawn: {}", e.getMessage());
		}
	}

	/** Takes a screenshot and copies it to {@code dir/<name>.png}. */
	private static void save(ClientGameTestContext context, Path dir, String name) {
		// The mouse in the middle of the window would show a tooltip over the screen.
		context.getInput().setCursorPos(1, 1);
		context.runOnClient(client -> {
			client.gui.toastManager().clear();
			client.gui.hud.getChat().clearMessages(false);
		});
		context.waitTicks(1);
		Path taken = context.takeScreenshot("post_" + name);
		try {
			Files.createDirectories(dir);
			Files.copy(taken, dir.resolve(name + ".png"), StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			throw new RuntimeException("Could not copy the screenshot " + taken, e);
		}
		AutotestReport.LOGGER.info("SHOTS saved {}", dir.resolve(name + ".png"));
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}
}
