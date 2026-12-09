package com.akf.garden.test.client;

import com.akf.garden.client.AlmanacScreen;
import com.akf.garden.client.GoalTagScreen;
import com.akf.garden.client.RegisterVarietyScreen;
import com.akf.garden.network.AlmanacS2C;
import com.akf.garden.state.PlayerAlmanac;
import com.akf.garden.test.AutotestReport;
import com.akf.garden.test.CaseResult;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.InteractionHand;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * Screens of the mod (design 6・5.2): every button inside the window, the tab labels inside their buttons, at several
 * window sizes and GUI scales, in Japanese and English. Screenshots (build/autotest/screenshots) are for a person to look at.
 */
final class ClientScreenCases {
	static final String LANGUAGE = "ja_jp";
	/** Window width, height and GUI scale (0 = auto, the largest that fits). */
	private static final int[][] SIZES = {{854, 480, 0}, {854, 480, 1}, {1280, 720, 0}, {1920, 1080, 0}, {1920, 1080, 4}};
	private static final String[] TABS = {"varieties", "named", "records", "diary", "family", "registry"};

	private ClientScreenCases() {
	}

	/** The almanac: six tabs whose labels fit, every button inside the window, at each size (0.0.25・stage 11). */
	static void almanac(ClientGameTestContext context, CaseResult.Builder result) {
		List<String> problems = new ArrayList<>();
		try {
			for (String language : new String[] {LANGUAGE, "en_us"}) {
				setLanguage(context, language);
				for (int[] size : SIZES) {
					resize(context, size);
					context.setScreen(() -> new AlmanacScreen(sampleAlmanac(), new AlmanacS2C.NextGoalView(AlmanacS2C.NextGoalView.START, "", "", 0, 0), true));
					context.waitTicks(2);
					for (String tab : TABS) {
						context.clickScreenButton("screen.ak_garden.almanac.tab." + tab);
						context.waitTicks(1);
						String where = String.format(Locale.ROOT, "%s %dx%d GUI %s %s", language, size[0], size[1], size[2] == 0 ? "auto" : size[2], tab);
						problems.addAll(layoutProblems(context, where, 6));
						problems.addAll(lineStartProblems(context, where));
						if (language.equals(LANGUAGE) && (size == SIZES[0] || (size == SIZES[4] && tab.equals("varieties")))) {
							screenshot(context, result, String.format(Locale.ROOT, "almanac_%s_%dx%d_gui%d", tab, size[0], size[1], size[2]));
						}
					}
				}
			}
		} finally {
			restore(context);
		}
		if (!problems.isEmpty()) throw new AssertionError(problems.size() + " layout problems: " + String.join(" / ", problems.subList(0, Math.min(8, problems.size()))));
	}

	/**
	 * The almanac's scroll bar (0.0.29・0.0.35): the wheel moves one line, pressing the groove moves the thumb's middle there,
	 * dragging the thumb follows the mouse and stops at both ends, and the wide hit area (up to the almanac's right edge) works.
	 * The mouse events are sent within one client task, so the per-frame poll of the real (SDL) button does not cut the drag.
	 */
	static void almanacScrollBar(ClientGameTestContext context, CaseResult.Builder result) {
		try {
			setLanguage(context, LANGUAGE);
			resize(context, SIZES[0]);
			context.setScreen(() -> new AlmanacScreen(sampleAlmanac(), new AlmanacS2C.NextGoalView(AlmanacS2C.NextGoalView.START, "", "", 0, 0), true));
			context.waitTicks(2);
			context.clickScreenButton("screen.ak_garden.almanac.tab.named");
			context.waitTicks(1);
			String problem = context.computeOnClient(client -> {
				try {
					return scrollBarProblem((AlmanacScreen) client.gui.screen());
				} catch (ReflectiveOperationException e) {
					return "reflection: " + e;
				}
			});
			if (problem != null) throw new AssertionError(problem);
		} finally {
			restore(context);
		}
	}

	private static String scrollBarProblem(AlmanacScreen screen) throws ReflectiveOperationException {
		int max = call(screen, "maxScroll");
		if (max < 4) return "the named tab is too short to scroll: max " + max;
		int barX = call(screen, "barX"), barTop = call(screen, "barTop"), barH = call(screen, "barHeight");
		int right = (screen.width - 312) / 2 + 312;
		var scroll = AlmanacScreen.class.getDeclaredField("scroll");
		scroll.setAccessible(true);
		java.util.function.IntSupplier at = () -> {
			try {
				return scroll.getInt(screen);
			} catch (IllegalAccessException e) {
				throw new IllegalStateException(e);
			}
		};
		var left = new net.minecraft.client.input.MouseButtonInfo(0, 0);

		screen.mouseScrolled(barX, barTop, 0, -1);
		if (at.getAsInt() != 1) return "the wheel moved to " + at.getAsInt();
		screen.mouseScrolled(barX, barTop, 0, 1);
		if (at.getAsInt() != 0) return "the wheel back moved to " + at.getAsInt();

		// Press the groove near the bottom: the thumb's middle goes there (the end).
		screen.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(barX + 1, barTop + barH - 1, left), false);
		screen.mouseReleased(new net.minecraft.client.input.MouseButtonEvent(barX + 1, barTop + barH - 1, left));
		if (at.getAsInt() != max) return "pressing the bottom of the groove moved to " + at.getAsInt() + " of " + max;

		// Drag the thumb far above the bar: it stops at the top.
		int ty = call(screen, "thumbY");
		screen.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(barX + 1, ty + 1, left), false);
		screen.mouseDragged(new net.minecraft.client.input.MouseButtonEvent(barX + 1, ty - 500, left), 0, -500);
		screen.mouseReleased(new net.minecraft.client.input.MouseButtonEvent(barX + 1, ty - 500, left));
		if (at.getAsInt() != 0) return "dragging the thumb up moved to " + at.getAsInt();

		// Drag the thumb halfway down: about the middle.
		int th = call(screen, "thumbHeight");
		ty = call(screen, "thumbY");
		double half = (barH - th) / 2.0;
		screen.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(barX + 1, ty + 1, left), false);
		screen.mouseDragged(new net.minecraft.client.input.MouseButtonEvent(barX + 1, ty + 1 + half, left), 0, half);
		screen.mouseReleased(new net.minecraft.client.input.MouseButtonEvent(barX + 1, ty + 1 + half, left));
		if (Math.abs(at.getAsInt() - max / 2.0) > 1) return "dragging the thumb halfway moved to " + at.getAsInt() + " of " + max;
		// After releasing, moving the mouse does nothing.
		int stay = at.getAsInt();
		screen.mouseDragged(new net.minecraft.client.input.MouseButtonEvent(barX + 1, barTop, left), 0, -half);
		if (at.getAsInt() != stay) return "the thumb moved after the button was released";

		// The wide hit area: the almanac's right edge, at the top of the groove.
		screen.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(right - 1, barTop, left), false);
		screen.mouseReleased(new net.minecraft.client.input.MouseButtonEvent(right - 1, barTop, left));
		if (at.getAsInt() != 0) return "pressing at the almanac's right edge moved to " + at.getAsInt();
		return null;
	}

	private static int call(AlmanacScreen screen, String method) throws ReflectiveOperationException {
		var m = AlmanacScreen.class.getDeclaredMethod(method);
		m.setAccessible(true);
		return (int) m.invoke(screen);
	}

	/** The goal tag screen and the variety registration screen fit the window (stage 5・6). */
	static void otherScreens(ClientGameTestContext context, TestSingleplayerContext world, CaseResult.Builder result) {
		List<String> problems = new ArrayList<>();
		// The goal tag screen closes when the tag is not in the hand.
		world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().forEach(p ->
				p.setItemInHand(InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(com.akf.garden.registry.ModItems.GOAL_TAG))));
		context.waitTicks(3);
		try {
			setLanguage(context, LANGUAGE);
			Object[][] screens = {{"goal_tag", (Supplier<Screen>) () -> new GoalTagScreen(InteractionHand.MAIN_HAND, null)},
					{"register_variety", (Supplier<Screen>) () -> new RegisterVarietyScreen(null)}};
			for (Object[] s : screens) {
				for (int[] size : SIZES) {
					resize(context, size);
					@SuppressWarnings("unchecked") Supplier<Screen> make = (Supplier<Screen>) s[1];
					context.setScreen(make::get);
					context.waitTicks(2);
					problems.addAll(layoutProblems(context, String.format(Locale.ROOT, "%s %dx%d GUI %s", s[0], size[0], size[1], size[2] == 0 ? "auto" : size[2]), 0));
					if (size == SIZES[0] || size == SIZES[4]) screenshot(context, result, String.format(Locale.ROOT, "%s_%dx%d_gui%d", s[0], size[0], size[1], size[2]));
				}
			}
		} finally {
			restore(context);
			world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().forEach(p -> p.setItemInHand(InteractionHand.MAIN_HAND,
					net.minecraft.world.item.ItemStack.EMPTY)));
		}
		if (!problems.isEmpty()) throw new AssertionError(problems.size() + " layout problems: " + String.join(" / ", problems.subList(0, Math.min(8, problems.size()))));
	}

	/**
	 * Screens opened the real way from the server (stage 5・6・8): the breeding bed and the seed shelf (menus), the show
	 * sign (ShowInfoS2C) and the almanac (AlmanacS2C, filled). Each fits the window at every size.
	 */
	static void blockScreens(ClientGameTestContext context, TestSingleplayerContext world, CaseResult.Builder result) {
		List<String> problems = new ArrayList<>();
		String[] names = {"breeding_bed", "seed_shelf", "show_sign", "almanac_from_server"};
		Class<?>[] screens = {com.akf.garden.client.BreedingBedScreen.class, com.akf.garden.client.SeedShelfScreen.class,
				com.akf.garden.client.ShowScreen.class, AlmanacScreen.class};
		try {
			setLanguage(context, LANGUAGE);
			for (int i = 0; i < names.length; i++) {
				int which = i;
				world.getServer().runOnServer(server -> openOnServer(server, which));
				Class<?> type = screens[i];
				context.waitFor(client -> type.isInstance(client.gui.screen()), 100);
				for (int[] size : SIZES) {
					resize(context, size);
					String where = String.format(Locale.ROOT, "%s %dx%d GUI %s", names[i], size[0], size[1], size[2] == 0 ? "auto" : size[2]);
					problems.addAll(layoutProblems(context, where, 0));
					problems.addAll(panelProblems(context, where));
					if (size == SIZES[0] || size == SIZES[4]) screenshot(context, result, String.format(Locale.ROOT, "%s_%dx%d_gui%d", names[i], size[0], size[1], size[2]));
				}
				context.setScreen(() -> null);
				resize(context, SIZES[0]);
			}
		} finally {
			restore(context);
			world.getServer().runOnServer(server -> {
				var player = server.getPlayerList().getPlayers().getFirst();
				com.akf.garden.almanac.GardenAlmanac.clear(player);
				player.closeContainer();
			});
		}
		if (!problems.isEmpty()) throw new AssertionError(problems.size() + " layout problems: " + String.join(" / ", problems.subList(0, Math.min(8, problems.size()))));
	}

	/** Puts the block next to the player and opens its screen: 0 bed, 1 shelf, 2 show sign, 3 almanac. */
	private static void openOnServer(net.minecraft.server.MinecraftServer server, int which) {
		var player = server.getPlayerList().getPlayers().getFirst();
		var level = player.level();
		var pos = player.blockPosition().offset(2, 0, which);
		switch (which) {
			case 0 -> {
				level.setBlockAndUpdate(pos, com.akf.garden.registry.ModBlocks.BREEDING_BED.defaultBlockState());
				var bed = (com.akf.garden.block.BreedingBedBlockEntity) level.getBlockEntity(pos);
				bed.setItem(0, plant(com.akf.garden.registry.ModItems.TULIP_PLANT, "RybD-SLlPn-000001"));
				bed.setItem(1, plant(com.akf.garden.registry.ModItems.TULIP_PLANT, "rYbD-sLlPn-000001"));
				bed.setItem(com.akf.garden.block.BreedingBedBlockEntity.MULCH_SLOT, new net.minecraft.world.item.ItemStack(com.akf.garden.registry.ModItems.MULCH, 3));
				player.openMenu(bed);
			}
			case 1 -> {
				level.setBlockAndUpdate(pos, com.akf.garden.registry.ModBlocks.SEED_SHELF.defaultBlockState());
				var shelf = (com.akf.garden.block.SeedShelfBlockEntity) level.getBlockEntity(pos);
				String[] genomes = {"RybD-SLlPn-000001", "rYbD-sLlPn-000001", "rybD-SLLPn-000001", "RYbD-SllPn-000001"};
				for (int i = 0; i < genomes.length; i++) shelf.setItem(i, plant(com.akf.garden.registry.ModItems.TULIP_SEEDS, genomes[i]));
				player.openMenu(shelf);
			}
			case 2 -> {
				level.setBlockAndUpdate(pos, com.akf.garden.registry.ModBlocks.SHOW_SIGN.defaultBlockState());
				((com.akf.garden.block.ShowSignBlockEntity) level.getBlockEntity(pos)).setOwner(player.getUUID());
				com.akf.garden.show.GardenShow.openSign(player, pos);
			}
			default -> {
				com.akf.garden.almanac.GardenAlmanac.fill(player);
				com.akf.garden.almanac.GardenAlmanac.open(player);
			}
		}
	}

	private static net.minecraft.world.item.ItemStack plant(net.minecraft.world.item.Item item, String genome) {
		var stack = new net.minecraft.world.item.ItemStack(item);
		stack.set(com.akf.garden.registry.ModDataComponents.GENOME,
				com.akf.garden.component.GenomeData.of(com.akf.garden.core.genome.GenomeNotation.parseGenome(genome)));
		return stack;
	}

	/** A container screen whose panel is not inside the window. */
	private static List<String> panelProblems(ClientGameTestContext context, String where) {
		return context.computeOnClient(client -> {
			List<String> out = new ArrayList<>();
			if (!(client.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> screen)) return out;
			try {
				int[] v = new int[4];
				String[] fields = {"leftPos", "topPos", "imageWidth", "imageHeight"};
				for (int i = 0; i < 4; i++) {
					var f = net.minecraft.client.gui.screens.inventory.AbstractContainerScreen.class.getDeclaredField(fields[i]);
					f.setAccessible(true);
					v[i] = f.getInt(screen);
				}
				if (v[0] < 0 || v[1] < 0 || v[0] + v[2] > screen.width || v[1] + v[3] > screen.height) {
					out.add(String.format(Locale.ROOT, "%s: the panel (%d,%d %dx%d) is outside the window %dx%d", where, v[0], v[1], v[2], v[3], screen.width, screen.height));
				}
				// The title and the "Inventory" label must not lie on a slot or a button.
				Class<?> c = net.minecraft.client.gui.screens.inventory.AbstractContainerScreen.class;
				String[][] labels = {{"titleLabelX", "titleLabelY", "title"}, {"inventoryLabelX", "inventoryLabelY", "playerInventoryTitle"}};
				for (String[] l : labels) {
					var fx = c.getDeclaredField(l[0]);
					var fy = c.getDeclaredField(l[1]);
					fx.setAccessible(true);
					fy.setAccessible(true);
					net.minecraft.network.chat.Component text;
					if (l[2].equals("title")) {
						text = screen.getTitle();
					} else {
						var ft = c.getDeclaredField(l[2]);
						ft.setAccessible(true);
						text = (net.minecraft.network.chat.Component) ft.get(screen);
					}
					int x = v[0] + fx.getInt(screen), y = v[1] + fy.getInt(screen), w = client.font.width(text), h = client.font.lineHeight - 1;
					for (var slot : screen.getMenu().slots) {
						int sx = v[0] + slot.x - 1, sy = v[1] + slot.y - 1;
						if (x < sx + 18 && sx < x + w && y < sy + 18 && sy < y + h) {
							out.add(String.format(Locale.ROOT, "%s: the label \"%s\" lies on a slot at %d,%d", where, text.getString(), slot.x, slot.y));
							break;
						}
					}
					for (var child : screen.children()) {
						if (!(child instanceof AbstractWidget wd) || !wd.isVisible()) continue;
						if (x < wd.getX() + wd.getWidth() && wd.getX() < x + w && y < wd.getY() + wd.getHeight() && wd.getY() < y + h) {
							out.add(String.format(Locale.ROOT, "%s: the label \"%s\" lies on the button \"%s\"", where, text.getString(), wd.getMessage().getString()));
						}
					}
				}
			} catch (ReflectiveOperationException e) {
				throw new RuntimeException(e);
			}
			return out;
		});
	}

	/** The config screen (YACL), for a person to look at. */
	static void configScreenshot(ClientGameTestContext context, CaseResult.Builder result) {
		try {
			setLanguage(context, LANGUAGE);
			context.setScreen(() -> com.akf.garden.client.config.ConfigScreen.create(null));
			context.waitTicks(3);
			screenshot(context, result, "config_854x480");
		} finally {
			restore(context);
		}
	}

	/**
	 * Visible widgets outside the window, and (for the first {@code labelled} buttons) labels wider than the button.
	 */
	private static List<String> layoutProblems(ClientGameTestContext context, String where, int labelled) {
		return context.computeOnClient(client -> {
			List<String> out = new ArrayList<>();
			Screen screen = client.gui.screen();
			if (screen == null) {
				out.add(where + ": no screen");
				return out;
			}
			int buttons = 0;
			for (var child : screen.children()) {
				if (!(child instanceof AbstractWidget w) || !w.isVisible()) continue;
				String name = w.getMessage().getString();
				if (w.getX() < 0 || w.getY() < 0 || w.getX() + w.getWidth() > screen.width || w.getY() + w.getHeight() > screen.height) {
					out.add(String.format(Locale.ROOT, "%s: \"%s\" is outside the window (%d,%d %dx%d in %dx%d)", where, name, w.getX(), w.getY(),
							w.getWidth(), w.getHeight(), screen.width, screen.height));
				}
				if (w instanceof Button && buttons++ < labelled && client.font.width(w.getMessage()) > w.getWidth() - 4) {
					out.add(String.format(Locale.ROOT, "%s: the label \"%s\" (%d) does not fit its button (%d)", where, name, client.font.width(w.getMessage()), w.getWidth()));
				}
			}
			return out;
		});
	}

	/** Lines of the almanac that start with "、", "。" and the like (Japanese line breaking). "？" is left out: it marks a named variety not found yet. */
	private static List<String> lineStartProblems(ClientGameTestContext context, String where) {
		return context.computeOnClient(client -> {
			List<String> out = new ArrayList<>();
			try {
				var field = AlmanacScreen.class.getDeclaredField("lines");
				field.setAccessible(true);
				for (Object line : (List<?>) field.get(client.gui.screen())) {
					var text = line.getClass().getDeclaredMethod("text");
					text.setAccessible(true);
					StringBuilder b = new StringBuilder();
					((net.minecraft.util.FormattedCharSequence) text.invoke(line)).accept((i, style, cp) -> {
						b.appendCodePoint(cp);
						return true;
					});
					if (!b.isEmpty() && "、。，．・：；）」』】〕〉》".indexOf(b.codePointAt(0)) >= 0) out.add(where + ": a line starts with \"" + b + "\"");
				}
			} catch (ReflectiveOperationException e) {
				throw new RuntimeException(e);
			}
			return out;
		});
	}

	private static PlayerAlmanac sampleAlmanac() {
		PlayerAlmanac almanac = new PlayerAlmanac();
		String[] colors = {"red", "orange", "yellow", "white", "pink", "purple", "blue"};
		for (String strain : new String[] {"tulip", "daisy", "bell", "rose"}) {
			for (int i = 0; i < colors.length; i++) {
				almanac.recordBloom(strain + "/" + colors[i] + "/normal/" + (i % 2 == 0 ? "single" : "double") + "/medium/plain/none", 1 + i, i);
			}
		}
		return almanac;
	}

	private static void resize(ClientGameTestContext context, int[] size) {
		context.getInput().resizeWindow(size[0], size[1]);
		context.runOnClient(client -> {
			client.options.guiScale().set(size[2]);
			client.resizeGui();
		});
		context.waitTicks(2);
	}

	private static void restore(ClientGameTestContext context) {
		context.setScreen(() -> null);
		resize(context, new int[] {854, 480, 0});
	}

	static void setLanguage(ClientGameTestContext context, String code) {
		if (code.equals(context.computeOnClient(client -> client.getLanguageManager().getSelected()))) return;
		var reload = context.computeOnClient(client -> {
			client.getLanguageManager().setSelected(code);
			client.options.languageCode = code;
			return client.reloadResourcePacks();
		});
		context.waitFor(client -> reload.isDone(), 2400);
		// The loading overlay fades out after the reload and takes the input until it is gone.
		context.waitFor(client -> client.gui.overlay() == null, 2400);
		context.waitTicks(5);
	}

	static void screenshot(ClientGameTestContext context, CaseResult.Builder result, String name) {
		String file = name.replaceAll("[^A-Za-z0-9_.-]", "_");
		// The mouse in the middle of the window would show a tooltip over the screen.
		context.getInput().setCursorPos(1, 1);
		context.runOnClient(client -> client.gui.toastManager().clear());
		context.waitTicks(1);
		Path taken = context.takeScreenshot(file);
		Path target = AutotestReport.directory().resolve("screenshots").resolve(file + ".png");
		try {
			Files.createDirectories(target.getParent());
			Files.copy(taken, target, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			throw new RuntimeException("Could not copy the screenshot " + taken, e);
		}
		result.screenshot("screenshots/" + file + ".png");
	}
}
