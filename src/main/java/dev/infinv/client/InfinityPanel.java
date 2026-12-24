package dev.infinv.client;

import dev.infinv.Net;
import dev.infinv.Station;
import dev.infinv.mixin.client.HandledScreenAccessor;
import dev.infinv.core.Counts;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/** インベントリや各設備の画面の右側に出るパネル。上部の帯をドラッグすると好きな位置に動かせる。 */
public final class InfinityPanel {
	private static final int CELL = 18;
	private static final int PAD = 5;
	/** つかんで動かすための帯の高さ。 */
	private static final int HEADER = 9;
	/** ドラッグ中でも、ヘッダーと検索欄くらいは画面内に残す。 */
	private static final int MIN_CONTENT = 70;
	private static int scroll;

	private final MinecraftClient client;
	private final HandledScreen<?> screen;
	private final HandledScreenAccessor access;
	private final TextFieldWidget search;
	private boolean swallowRelease;
	private boolean dragging;
	private int dragGrabX;
	private int dragGrabY;

	// 毎フレーム計算し直す(レシピブックを開くと画面がずれるため)
	private boolean visible;
	private int left;
	/** パネル全体(帯も含む)の上端。 */
	private int frameTop;
	/** 帯のすぐ下、タブの並びの上端。 */
	private int top;
	private int width;
	private int height;
	private int columns;
	private int rows;
	private int tabColumns;
	private int searchTop;
	private int gridTop;

	/** パネル上部のボタン。 */
	private record Tab(ItemStack icon, Text label, Runnable action) {
	}

	private InfinityPanel(MinecraftClient client, HandledScreen<?> screen) {
		this.client = client;
		this.screen = screen;
		this.access = (HandledScreenAccessor) screen;
		this.search = new TextFieldWidget(client.textRenderer, 0, 0, 50, 12, Text.translatable("gui.infinv.search"));
		search.setMaxLength(64);
		search.setText(ClientStore.search());
		search.setChangedListener(text -> {
			ClientStore.setSearch(text);
			scroll = 0;
		});
	}

	public static void attach(MinecraftClient client, HandledScreen<?> screen) {
		InfinityPanel panel = new InfinityPanel(client, screen);
		panel.layout();
		Screens.getButtons(screen).add(panel.search);
		ScreenEvents.afterRender(screen).register((s, context, mouseX, mouseY, delta) -> panel.render(context, mouseX, mouseY, delta));
		ScreenMouseEvents.allowMouseClick(screen).register((s, mouseX, mouseY, button) -> !panel.click(mouseX, mouseY, button));
		ScreenMouseEvents.allowMouseRelease(screen).register((s, mouseX, mouseY, button) -> !panel.release(mouseX, mouseY));
		ScreenMouseEvents.allowMouseScroll(screen).register((s, mouseX, mouseY, horizontal, vertical) -> !panel.scroll(mouseX, mouseY, vertical));
		ScreenKeyboardEvents.allowKeyPress(screen).register((s, key, scancode, modifiers) -> {
			// 検索欄に入力中は「E」などで画面が閉じないようにする
			if (panel.visible && panel.search.isFocused() && key != GLFW.GLFW_KEY_ESCAPE) {
				panel.search.keyPressed(key, scancode, modifiers);
				return false;
			}
			return true;
		});
	}

	private List<Tab> tabs() {
		List<Tab> tabs = new ArrayList<>();
		tabs.add(new Tab(new ItemStack(Items.CHEST), Text.translatable("gui.infinv.inventory"), () -> {
			client.player.closeHandledScreen();
			client.setScreen(new InventoryScreen(client.player));
		}));
		tabs.add(new Tab(new ItemStack(Items.HOPPER), Text.translatable("gui.infinv.deposit_all"),
				() -> ClientStore.send(Net.DEPOSIT_ALL)));
		tabs.add(new Tab(new ItemStack(Items.COMPARATOR),
				Text.translatable(ClientStore.sortByCount() ? "gui.infinv.sort_count" : "gui.infinv.sort_id"),
				ClientStore::toggleSort));
		for (Station station : Station.values()) {
			if ((ClientStore.unlocked() & station.bit()) == 0) continue;
			tabs.add(new Tab(new ItemStack(station.icon), Text.translatable("station.infinv." + station.id), () -> {
				// 先に今の画面を閉じて、持っているアイテムやクラフト欄の中身を戻す
				client.player.closeHandledScreen();
				ClientStore.send(Net.OPEN, buf -> buf.writeByte(station.ordinal()));
			}));
		}
		return tabs;
	}

	/** ドラッグしていないときの、標準の位置(今までと同じ計算式)。 */
	private int anchorLeft() {
		return access.infinv$x() + access.infinv$width() + 3;
	}

	private int anchorFrameTop() {
		return Math.max(2, Math.min(access.infinv$y(), screen.height - 190)) - HEADER;
	}

	private static int clampInt(int v, int lo, int hi) {
		return Math.max(lo, Math.min(hi, v));
	}

	private void layout() {
		PanelPosition.loadOnce();
		int anchorLeft = anchorLeft();
		int space = screen.width - anchorLeft - 2 - PAD * 2 - 4;
		columns = Math.min(9, space / CELL);
		visible = columns >= 3;
		search.visible = visible;
		search.active = visible;
		if (!visible) return;

		width = columns * CELL + PAD * 2 + 4;
		tabColumns = columns;

		left = clampInt(anchorLeft + PanelPosition.offsetX, 0, screen.width - width);
		frameTop = clampInt(anchorFrameTop() + PanelPosition.offsetY, 0, screen.height - HEADER - MIN_CONTENT);
		top = frameTop + HEADER;
		recomputeFromTop();
	}

	/** top が決まったあとの、タブ/検索欄/グリッドの位置。ドラッグ中はフレームごとに呼び直す。 */
	private void recomputeFromTop() {
		int tabRows = (tabs().size() + tabColumns - 1) / tabColumns;
		searchTop = top + PAD + tabRows * CELL + 2;
		gridTop = searchTop + 16;
		rows = Math.max(1, Math.min(9, (screen.height - gridTop - PAD - 12) / CELL));
		height = gridTop + rows * CELL + 12 - top;

		search.setX(left + PAD);
		search.setY(searchTop);
		search.setWidth(width - PAD * 2);
	}

	private boolean isLeftMouseDown() {
		return GLFW.glfwGetMouseButton(client.getWindow().getHandle(), GLFW.GLFW_MOUSE_BUTTON_1) == GLFW.GLFW_PRESS;
	}

	private void endDrag() {
		dragging = false;
		PanelPosition.save(left - anchorLeft(), frameTop - anchorFrameTop());
	}

	private int maxScroll() {
		int lines = (ClientStore.view().size() + columns - 1) / columns;
		return Math.max(0, lines - rows);
	}

	private boolean inside(double x, double y) {
		return visible && x >= left && x < left + width && y >= frameTop && y < frameTop + HEADER + height;
	}

	private int tabAt(double x, double y, int count) {
		int col = (int) Math.floor((x - left - PAD) / CELL);
		int row = (int) Math.floor((y - top - PAD) / CELL);
		if (col < 0 || col >= tabColumns || row < 0) return -1;
		int index = row * tabColumns + col;
		return index < count ? index : -1;
	}

	private ClientStore.Entry entryAt(double x, double y) {
		int col = (int) Math.floor((x - left - PAD) / CELL);
		int row = (int) Math.floor((y - gridTop) / CELL);
		if (col < 0 || col >= columns || row < 0 || row >= rows) return null;
		int index = (scroll + row) * columns + col;
		List<ClientStore.Entry> view = ClientStore.view();
		return index < view.size() ? view.get(index) : null;
	}

	private boolean onGrid(double x, double y) {
		return x >= left + PAD && x < left + PAD + columns * CELL && y >= gridTop && y < gridTop + rows * CELL;
	}

	private void render(DrawContext context, int mouseX, int mouseY, float delta) {
		layout();
		if (!visible || client.player.isCreative()) {
			dragging = false;
			return;
		}
		if (dragging) {
			if (isLeftMouseDown()) {
				left = clampInt(mouseX - dragGrabX, 0, screen.width - width);
				frameTop = clampInt(mouseY - dragGrabY, 0, screen.height - HEADER - MIN_CONTENT);
				top = frameTop + HEADER;
				recomputeFromTop();
			} else {
				// release イベントを取りこぼした場合の保険
				endDrag();
			}
		}
		scroll = Math.min(scroll, maxScroll());
		TextRenderer font = client.textRenderer;

		int frameBottom = frameTop + HEADER + height;
		context.fill(left - 1, frameTop - 1, left + width + 1, frameBottom + 1, 0xFF000000);
		context.fill(left, frameTop, left + width, frameBottom, 0xFFC6C6C6);

		boolean headerHover = mouseX >= left && mouseX < left + width && mouseY >= frameTop && mouseY < top;
		context.fill(left, frameTop, left + width, top, dragging || headerHover ? 0xFFE4E4E4 : 0xFFA6A6A6);
		for (int i = 0; i < 3; i++) {
			int gx = left + width / 2 - 10 + i * 8;
			context.fill(gx, frameTop + HEADER / 2 - 1, gx + 5, frameTop + HEADER / 2 + 1, 0xFF4A4A4A);
		}

		List<Tab> tabs = tabs();
		for (int i = 0; i < tabs.size(); i++) {
			int x = left + PAD + (i % tabColumns) * CELL;
			int y = top + PAD + (i / tabColumns) * CELL;
			boolean hover = tabAt(mouseX, mouseY, tabs.size()) == i;
			context.fill(x, y, x + 17, y + 17, hover ? 0xFFFFFFFF : 0xFFA0A0A0);
			context.drawItem(tabs.get(i).icon(), x, y);
		}
		search.render(context, mouseX, mouseY, delta);

		List<ClientStore.Entry> view = ClientStore.view();
		for (int row = 0; row < rows; row++) {
			for (int col = 0; col < columns; col++) {
				int x = left + PAD + col * CELL;
				int y = gridTop + row * CELL;
				context.fill(x, y, x + 17, y + 17, 0xFF8B8B8B);
				int index = (scroll + row) * columns + col;
				if (index >= view.size()) continue;
				ClientStore.Entry entry = view.get(index);
				context.drawItem(entry.stack(), x, y);
				context.drawItemInSlot(font, entry.stack(), x, y);
				drawCount(context, font, Counts.compact(entry.count()), x, y);
				if (mouseX >= x && mouseX < x + CELL && mouseY >= y && mouseY < y + CELL) {
					context.fill(x, y, x + 17, y + 17, 0x60FFFFFF);
				}
			}
		}

		// スクロールバー
		int barX = left + PAD + columns * CELL + 1;
		int barHeight = rows * CELL;
		context.fill(barX, gridTop, barX + 3, gridTop + barHeight, 0xFF555555);
		int max = maxScroll();
		int thumb = Math.max(8, barHeight * rows / (rows + max));
		int thumbY = gridTop + (max == 0 ? 0 : (barHeight - thumb) * scroll / max);
		context.fill(barX, thumbY, barX + 3, thumbY + thumb, 0xFFFFFFFF);

		context.drawText(font, Text.translatable("gui.infinv.types", view.size()),
				left + PAD, gridTop + rows * CELL + 2, 0x404040, false);

		if (!screen.getScreenHandler().getCursorStack().isEmpty()) return;
		int tab = tabAt(mouseX, mouseY, tabs.size());
		if (tab >= 0) {
			context.drawTooltip(font, tabs.get(tab).label(), mouseX, mouseY);
			return;
		}
		ClientStore.Entry hovered = entryAt(mouseX, mouseY);
		if (hovered != null) {
			List<Text> lines = new ArrayList<>(Screen.getTooltipFromItem(client, hovered.stack()));
			lines.add(Text.translatable("gui.infinv.count", Counts.exact(hovered.count())));
			context.drawTooltip(font, lines, mouseX, mouseY);
		}
	}

	private static void drawCount(DrawContext context, TextRenderer font, String text, int x, int y) {
		context.getMatrices().push();
		context.getMatrices().translate(x + 16, y + 16, 200);
		context.getMatrices().scale(0.6f, 0.6f, 1);
		context.drawText(font, text, -font.getWidth(text), -8, 0xFFFFFF, true);
		context.getMatrices().pop();
	}

	/** true を返すと画面本体にはクリックを渡さない。 */
	private boolean click(double mouseX, double mouseY, int button) {
		if (client.player.isCreative()) return false;
		layout();
		if (!inside(mouseX, mouseY)) {
			search.setFocused(false);
			if (screen.getFocused() == search) screen.setFocused(null);
			// Ctrl+クリックで手持ちのスロットを収納
			Slot slot = access.infinv$focusedSlot();
			if (button == 0 && Screen.hasControlDown() && slot != null && slot.hasStack()
					&& slot.inventory == client.player.getInventory()
					&& screen.getScreenHandler().getCursorStack().isEmpty()) {
				int syncId = screen.getScreenHandler().syncId;
				ClientStore.send(Net.DEPOSIT_SLOT, buf -> {
					buf.writeVarInt(syncId);
					buf.writeVarInt(slot.id);
				});
				swallowRelease = true;
				return true;
			}
			return false;
		}

		swallowRelease = true;
		if (button == 0 && mouseY < top) {
			dragging = true;
			dragGrabX = (int) mouseX - left;
			dragGrabY = (int) mouseY - frameTop;
			search.setFocused(false);
			if (screen.getFocused() == search) screen.setFocused(null);
			return true;
		}
		boolean onSearch = search.isMouseOver(mouseX, mouseY);
		search.setFocused(onSearch);
		screen.setFocused(onSearch ? search : null);
		if (onSearch) {
			if (button == 1) search.setText("");
			search.mouseClicked(mouseX, mouseY, 0);
			return true;
		}

		List<Tab> tabs = tabs();
		int tab = tabAt(mouseX, mouseY, tabs.size());
		if (tab >= 0) {
			tabs.get(tab).action().run();
			return true;
		}

		if (!onGrid(mouseX, mouseY) || (button != 0 && button != 1)) return true;
		if (!screen.getScreenHandler().getCursorStack().isEmpty()) {
			ClientStore.send(Net.DEPOSIT_CURSOR, buf -> buf.writeByte(button));
			return true;
		}
		ClientStore.Entry entry = entryAt(mouseX, mouseY);
		if (entry != null) {
			byte mode = Screen.hasShiftDown() ? Net.TAKE_TO_INVENTORY : button == 1 ? Net.TAKE_HALF : Net.TAKE_STACK;
			ClientStore.send(Net.TAKE, buf -> {
				buf.writeVarLong(entry.id());
				buf.writeByte(mode);
			});
		}
		return true;
	}

	private boolean release(double mouseX, double mouseY) {
		boolean wasDragging = dragging;
		if (dragging) endDrag();
		// パネル上で離したとき「画面の外に捨てる」と判定されないようにする
		boolean swallow = wasDragging || swallowRelease || (!client.player.isCreative() && inside(mouseX, mouseY));
		swallowRelease = false;
		return swallow;
	}

	private boolean scroll(double mouseX, double mouseY, double amount) {
		if (client.player.isCreative() || !inside(mouseX, mouseY)) return false;
		scroll = Math.max(0, Math.min(maxScroll(), scroll - (int) Math.signum(amount)));
		return true;
	}
}
