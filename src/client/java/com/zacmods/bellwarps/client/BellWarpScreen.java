package com.zacmods.bellwarps.client;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import com.zacmods.bellwarps.BellWarp;
import com.zacmods.bellwarps.network.BellWarpsPayloads;

/**
 * Lists the player's bells with Warp / Rename / Remove buttons, a page at a time.
 */
public class BellWarpScreen extends Screen {
	private static final int ROW_HEIGHT = 26;
	private static final int LIST_TOP = 40;
	private static final int FOOTER_HEIGHT = 34;
	private static final int MAX_LIST_WIDTH = 380;

	private static final int WHITE = 0xFFFFFFFF;
	private static final int GRAY = 0xFFA0A0A0;
	private static final int GOLD = 0xFFFFC94A;
	private static final int ROW_BG = 0x50000000;
	private static final int ROW_BG_CURRENT = 0x60453A10;

	private List<BellWarp> warps;
	private int currentIndex;
	private int page;

	/** Index of the warp being renamed, or -1. */
	private int renaming = -1;
	/** Index of the warp whose remove button was clicked once, or -1. */
	private int confirmingRemove = -1;
	private EditBox renameBox;
	private String pendingRenameText;

	// Layout values worked out in init()
	private int left;
	private int listWidth;
	private int rowsPerPage;

	public BellWarpScreen(List<BellWarp> warps, int currentIndex) {
		super(Component.translatable("bellwarps.screen.title"));
		this.warps = warps;
		this.currentIndex = currentIndex;
	}

	/** Called when the server sends a fresh list (after a rename or remove). */
	public void updateWarps(List<BellWarp> newWarps, int newCurrentIndex) {
		this.warps = newWarps;
		this.currentIndex = newCurrentIndex;
		this.renaming = -1;
		this.confirmingRemove = -1;
		this.pendingRenameText = null;
		this.rebuildWidgets();
	}

	@Override
	protected void init() {
		this.listWidth = Math.min(MAX_LIST_WIDTH, this.width - 20);
		this.left = (this.width - this.listWidth) / 2;
		this.rowsPerPage = Math.max(1, (this.height - LIST_TOP - FOOTER_HEIGHT - 6) / ROW_HEIGHT);
		this.page = Math.clamp(this.page, 0, pageCount() - 1);
		this.renameBox = null;

		int first = this.page * this.rowsPerPage;
		int last = Math.min(this.warps.size(), first + this.rowsPerPage);
		int right = this.left + this.listWidth;

		for (int index = first; index < last; index++) {
			final int i = index;
			BellWarp warp = this.warps.get(i);
			int y = rowY(i - first) + 3;

			if (i == this.renaming) {
				this.renameBox = new EditBox(this.font, this.left + 4, y, this.listWidth - 120, 20,
						Component.translatable("bellwarps.screen.name"));
				this.renameBox.setMaxLength(BellWarp.MAX_NAME_LENGTH);
				this.renameBox.setValue(this.pendingRenameText != null ? this.pendingRenameText : warp.name());
				this.renameBox.setResponder(value -> this.pendingRenameText = value);
				this.addRenderableWidget(this.renameBox);
				this.setFocused(this.renameBox);

				this.addRenderableWidget(Button.builder(Component.translatable("bellwarps.screen.save"), b -> this.saveRename(warp))
						.pos(right - 112, y).size(52, 20).build());
				this.addRenderableWidget(Button.builder(Component.translatable("bellwarps.screen.cancel"), b -> this.cancelRename())
						.pos(right - 56, y).size(52, 20).build());
				continue;
			}

			boolean isHere = i == this.currentIndex;
			Button go = Button.builder(Component.translatable(isHere ? "bellwarps.screen.here" : "bellwarps.screen.go"), b -> this.warpTo(warp))
					.pos(right - 158, y).size(50, 20).build();
			go.active = !isHere;
			this.addRenderableWidget(go);

			this.addRenderableWidget(Button.builder(Component.translatable("bellwarps.screen.rename"), b -> this.startRename(i))
					.pos(right - 104, y).size(54, 20).build());

			boolean confirming = i == this.confirmingRemove;
			Component removeLabel = confirming
					? Component.translatable("bellwarps.screen.remove.confirm").withStyle(ChatFormatting.RED)
					: Component.translatable("bellwarps.screen.remove");
			this.addRenderableWidget(Button.builder(removeLabel, b -> this.clickRemove(i, warp))
					.pos(right - (confirming ? 46 : 26), y).size(confirming ? 42 : 22, 20)
					.tooltip(Tooltip.create(Component.translatable("bellwarps.screen.remove.tooltip")))
					.build());
		}

		int footerY = this.height - FOOTER_HEIGHT + 7;

		Button prev = Button.builder(Component.literal("<"), b -> this.changePage(-1))
				.pos(this.left, footerY).size(20, 20).build();
		prev.active = this.page > 0;
		this.addRenderableWidget(prev);

		Button next = Button.builder(Component.literal(">"), b -> this.changePage(1))
				.pos(this.left + 24, footerY).size(20, 20).build();
		next.active = this.page < pageCount() - 1;
		this.addRenderableWidget(next);

		this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> this.onClose())
				.pos(right - 100, footerY).size(100, 20).build());
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractBackground(graphics, mouseX, mouseY, delta);

		// Row backgrounds go here so the buttons and text draw on top of them.
		int first = this.page * this.rowsPerPage;
		int last = Math.min(this.warps.size(), first + this.rowsPerPage);
		int right = this.left + this.listWidth;

		for (int i = first; i < last; i++) {
			int y = rowY(i - first);
			graphics.fill(this.left, y, right, y + ROW_HEIGHT - 2, i == this.currentIndex ? ROW_BG_CURRENT : ROW_BG);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		int first = this.page * this.rowsPerPage;
		int last = Math.min(this.warps.size(), first + this.rowsPerPage);

		super.extractRenderState(graphics, mouseX, mouseY, delta);

		graphics.centeredText(this.font, this.title.getString(), this.width / 2, 12, GOLD);
		graphics.centeredText(this.font,
				Component.translatable("bellwarps.screen.count", this.warps.size()).getString(),
				this.width / 2, 24, GRAY);

		if (this.warps.isEmpty()) {
			graphics.centeredText(this.font, Component.translatable("bellwarps.screen.empty").getString(),
					this.width / 2, LIST_TOP + 20, WHITE);
		}

		int textWidth = this.listWidth - 170;

		for (int i = first; i < last; i++) {
			if (i == this.renaming) continue;

			BellWarp warp = this.warps.get(i);
			int y = rowY(i - first);

			graphics.text(this.font, trim(warp.name(), textWidth), this.left + 6, y + 4, i == this.currentIndex ? GOLD : WHITE);
			graphics.text(this.font, trim(describe(warp, i), textWidth), this.left + 6, y + 14, GRAY);
		}

		if (pageCount() > 1) {
			graphics.centeredText(this.font,
					Component.translatable("bellwarps.screen.page", this.page + 1, pageCount()).getString(),
					this.width / 2, this.height - FOOTER_HEIGHT + 13, GRAY);
		}
	}

	// ---- Actions ----

	private void warpTo(BellWarp warp) {
		ClientPlayNetworking.send(new BellWarpsPayloads.Teleport(warp.dimension(), warp.pos()));
		this.onClose();
	}

	private void startRename(int index) {
		this.renaming = index;
		this.confirmingRemove = -1;
		this.pendingRenameText = null;
		this.rebuildWidgets();
	}

	private void saveRename(BellWarp warp) {
		String name = BellWarp.sanitizeName(this.renameBox != null ? this.renameBox.getValue() : "");

		if (!name.isEmpty() && !name.equals(warp.name())) {
			// The server answers with the updated list, which refreshes this screen.
			ClientPlayNetworking.send(new BellWarpsPayloads.Rename(warp.dimension(), warp.pos(), name));
		}

		this.cancelRename();
	}

	private void cancelRename() {
		this.renaming = -1;
		this.pendingRenameText = null;
		this.rebuildWidgets();
	}

	private void clickRemove(int index, BellWarp warp) {
		if (this.confirmingRemove == index) {
			ClientPlayNetworking.send(new BellWarpsPayloads.Remove(warp.dimension(), warp.pos()));
			this.confirmingRemove = -1;
		} else {
			this.confirmingRemove = index;
			this.renaming = -1;
		}

		this.rebuildWidgets();
	}

	private void changePage(int delta) {
		this.page = Math.clamp(this.page + delta, 0, pageCount() - 1);
		this.renaming = -1;
		this.confirmingRemove = -1;
		this.rebuildWidgets();
	}

	// ---- Helpers ----

	private int pageCount() {
		return Math.max(1, (this.warps.size() + this.rowsPerPage - 1) / Math.max(1, this.rowsPerPage));
	}

	private int rowY(int row) {
		return LIST_TOP + row * ROW_HEIGHT;
	}

	private String describe(BellWarp warp, int index) {
		BlockPos pos = warp.pos();
		String coords = pos.getX() + ", " + pos.getY() + ", " + pos.getZ();

		if (index == this.currentIndex) {
			return Component.translatable("bellwarps.screen.current").getString() + "  \u00B7  " + coords;
		}

		if (this.minecraft != null && this.minecraft.player != null && this.minecraft.level != null
				&& this.minecraft.level.dimension().identifier().equals(warp.dimension())) {
			long distance = Math.round(Math.sqrt(pos.distSqr(this.minecraft.player.blockPosition())));
			return Component.translatable("bellwarps.screen.distance", distance).getString() + "  \u00B7  " + coords;
		}

		return dimensionName(warp.dimension()) + "  \u00B7  " + coords;
	}

	private static String dimensionName(Identifier dimension) {
		return switch (dimension.toString()) {
			case "minecraft:overworld" -> "Overworld";
			case "minecraft:the_nether" -> "The Nether";
			case "minecraft:the_end" -> "The End";
			default -> {
				String path = dimension.getPath().replace('_', ' ');
				yield path.isEmpty() ? dimension.toString() : Character.toUpperCase(path.charAt(0)) + path.substring(1);
			}
		};
	}

	private String trim(String text, int maxWidth) {
		if (this.font.width(text) <= maxWidth) return text;

		String ellipsis = "...";
		int end = text.length();

		while (end > 0 && this.font.width(text.substring(0, end) + ellipsis) > maxWidth) {
			end--;
		}

		return text.substring(0, end) + ellipsis;
	}
}
