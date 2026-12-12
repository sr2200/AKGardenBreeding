package com.akf.garden.client;

import com.akf.garden.item.FlowerText;
import com.akf.garden.item.GoalTagItem;
import com.akf.garden.network.ShowActionC2S;
import com.akf.garden.network.ShowInfoS2C;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.InteractionHand;

import java.util.List;

/**
 * 品評会の看板の画面（設計書 7.5）。サーバーから届いた中身（{@link ShowInfoS2C}）を見せ、ボタンで {@link ShowActionC2S} を送る。
 * 申し込みの点数もサーバーが出す（表示だけ）。
 */
public class ShowScreen extends Screen {
	/** 幅と、いちばん大きい時の高さ。画面が低い時（GUI の高さ 240 など）は低くする。 */
	private static final int W = 300, H = 262;
	/** 鉢植え台の1行の高さ、前の回の結果の高さ（見出しと3行）。 */
	private static final int STAND_ROW = 18, RESULTS_H = 41;
	private static final int TEXT = 0xFF3A2A18, DIM = 0xFF7A6A58, GOLD = 0xFF9A6A00, PAPER = 0xFFF3E9D2, EDGE = 0xFF6B4A2B;
	private static final int MAX_STANDS = 4;
	/** 部門（自分の申し込みの欄に、2つずつ2行で出す）。 */
	private static final String[] DIVISIONS = {"single", "garden", "theme", "bouquet"};

	private final ShowInfoS2C info;
	private int standsY;

	public ShowScreen(ShowInfoS2C info) {
		super(Component.translatable("screen.ak_garden.show.title"));
		this.info = info;
	}

	private int left() {
		return (width - W) / 2;
	}

	private int top() {
		return Math.max(0, (height - h()) / 2);
	}

	/** 画面の高さ。画面が低い時は、上下 2 ずつあけて入る高さにする。 */
	private int h() {
		return Math.min(H, height - 4);
	}

	/** 並べる鉢植え台の数。画面が低い時は、前の回の結果まで入る数にする（台の数は見出しに出る）。 */
	private int visibleStands() {
		int room = h() - 4 - (standsY - top()) - 4 - (info.results().isEmpty() ? 0 : RESULTS_H);
		return Math.max(1, Math.min(MAX_STANDS, room / STAND_ROW));
	}

	private boolean canEnter() {
		return info.header().owner() && info.header().active();
	}

	private boolean holdingGoalTag() {
		if (minecraft == null || minecraft.player == null) return false;
		for (InteractionHand hand : InteractionHand.values()) if (minecraft.player.getItemInHand(hand).getItem() instanceof GoalTagItem) return true;
		return false;
	}

	private void send(String action, BlockPos stand) {
		ClientPlayNetworking.send(new ShowActionC2S(info.header().sign(), action, stand));
	}

	@Override
	protected void init() {
		int x = left(), y = top();
		Button garden = addRenderableWidget(Button.builder(Component.translatable("screen.ak_garden.show.enter_garden"),
				b -> send("garden", info.header().sign())).bounds(x + 8, y + 96, 140, 16).build());
		garden.active = canEnter();
		Button copy = addRenderableWidget(Button.builder(Component.translatable("screen.ak_garden.show.copy_theme"),
				b -> send("copy_theme", info.header().sign())).bounds(x + 152, y + 96, 140, 16).build());
		copy.active = info.theme().name().isPresent() && holdingGoalTag();
		standsY = y + 128;
		List<ShowInfoS2C.StandView> stands = info.stands();
		for (int i = 0; i < Math.min(visibleStands(), stands.size()); i++) {
			ShowInfoS2C.StandView stand = stands.get(i);
			int ry = standsY + i * STAND_ROW;
			if (stand.vase()) {
				// 花瓶の行は花束の部だけ（設計書 7.1）
				addRenderableWidget(Button.builder(Component.translatable("screen.ak_garden.show.enter_bouquet"), b -> send("bouquet", stand.pos()))
						.bounds(x + W - 58, ry, 50, 16).build()).active = canEnter();
				continue;
			}
			addRenderableWidget(Button.builder(Component.translatable("screen.ak_garden.show.enter_single"), b -> send("single", stand.pos()))
					.bounds(x + W - 112, ry, 50, 16).build()).active = canEnter();
			Button theme = addRenderableWidget(Button.builder(Component.translatable("screen.ak_garden.show.enter_theme"), b -> send("theme", stand.pos()))
					.bounds(x + W - 58, ry, 50, 16).build());
			theme.active = canEnter() && info.theme().name().isPresent();
		}
		addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose()).bounds(x + W - 78, y + h() - 22, 70, 16).build());
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g) {
		super.extractBackground(g);
		g.fill(left() - 1, top() - 1, left() + W + 1, top() + h() + 1, EDGE);
		g.fill(left(), top(), left() + W, top() + h(), PAPER);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		super.extractRenderState(g);
		int x = left() + 8, y = top() + 6;
		ShowInfoS2C.Header h = info.header();
		Component when = h.daysLeft() == 0 ? Component.translatable("screen.ak_garden.show.today")
				: Component.translatable("screen.ak_garden.show.days_left", h.daysLeft());
		MutableComponent header = Component.translatable("screen.ak_garden.show.header", h.show(), when);
		if (h.village()) header.append("  ").append(Component.translatable("screen.ak_garden.show.village"));
		g.text(font, header, x, y, GOLD, false);
		y += 14;
		Component themeName = info.theme().name().map(c -> (Component) c).orElse(Component.translatable("show.ak_garden.no_theme"));
		g.text(font, Component.translatable("screen.ak_garden.show.theme", themeName), x, y, TEXT, false);
		y += 11;
		if (info.theme().name().isPresent()) {
			MutableComponent goal = GoalTagItem.describe(info.theme().goal()).copy();
			if (!info.theme().goal().strengthen().isEmpty()) goal.append("  ").append(GoalTagItem.strengthen(info.theme().goal()));
			if (!info.theme().biome().isEmpty()) goal.append("  ").append(Component.translatable("screen.ak_garden.show.biome", FlowerText.biome(info.theme().biome())));
			g.text(font, font.plainSubstrByWidth(goal.getString(), W - 24), x + 10, y, DIM, false);
		}
		y += 15;
		g.text(font, Component.translatable("screen.ak_garden.show.my_entries"), x, y, TEXT, false);
		y += 11;
		for (int row = 0; row < DIVISIONS.length; row += 2) {
			StringBuilder line = new StringBuilder();
			for (int k = row; k < Math.min(row + 2, DIVISIONS.length); k++) {
				String d = DIVISIONS[k];
				int score = -1;
				for (ShowInfoS2C.EntryView e : info.entries()) if (e.division().equals(d)) score = e.score();
				if (!line.isEmpty()) line.append("   ");
				line.append(Component.translatable("show.ak_garden.division." + d).getString()).append(": ")
						.append(score < 0 ? Component.translatable("screen.ak_garden.show.not_entered").getString() : score + "");
			}
			g.text(font, line.toString(), x + 10, y, DIM, false);
			y += 11;
		}
		y += 2;
		Component note = !h.owner() ? Component.translatable("screen.ak_garden.show.not_owner")
				: !h.active() ? Component.translatable("screen.ak_garden.show.inactive") : Component.translatable("screen.ak_garden.show.help");
		g.text(font, font.plainSubstrByWidth(note.getString(), W - 16), x, y, h.owner() && h.active() ? DIM : 0xFFA02020, false);

		g.text(font, Component.translatable("screen.ak_garden.show.stands", info.stands().size()), x, standsY - 12, TEXT, false);
		for (int i = 0; i < Math.min(visibleStands(), info.stands().size()); i++) {
			String text = font.plainSubstrByWidth(info.stands().get(i).description().getString(), W - 130);
			g.text(font, text, x + 4, standsY + i * STAND_ROW + 4, DIM, false);
		}
		if (info.stands().isEmpty()) g.text(font, Component.translatable("screen.ak_garden.show.no_stands"), x + 4, standsY + 4, DIM, false);

		int ry = standsY + visibleStands() * STAND_ROW + 4;
		if (!info.results().isEmpty()) {
			g.text(font, Component.translatable("screen.ak_garden.show.last_results"), x, ry, TEXT, false);
			for (int i = 0; i < Math.min(3, info.results().size()); i++) {
				g.text(font, font.plainSubstrByWidth(info.results().get(i).getString(), W - 100), x + 10, ry + 11 + i * 10, DIM, false);
			}
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
