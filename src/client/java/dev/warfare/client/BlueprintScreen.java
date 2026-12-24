package dev.warfare.client;

import dev.warfare.item.BlueprintData;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** Shows the crafting grids written on a blueprint. */
public class BlueprintScreen extends Screen {
	private static final int CARD_WIDTH = 118;
	private static final int CARD_HEIGHT = 78;
	private final List<BlueprintData.Recipe> recipes;

	public BlueprintScreen(String target) {
		super(Component.translatable("item.warfare.blueprint_" + target));
		this.recipes = BlueprintData.RECIPES.get(target);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	private static ItemStack stack(String id) {
		if (id.isEmpty()) return ItemStack.EMPTY;
		return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(id)));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial) {
		super.extractRenderState(graphics, mouseX, mouseY, partial);
		int columns = Math.min(2, this.recipes.size());
		int rows = (this.recipes.size() + 1) / 2;
		int width = columns * CARD_WIDTH + 12;
		int height = rows * CARD_HEIGHT + 34;
		int left = (this.width - width) / 2;
		int top = (this.height - height) / 2;
		graphics.fill(left, top, left + width, top + height, 0xF01E4E96);
		graphics.outline(left, top, width, height, 0xFFAAC8F0);
		graphics.centeredText(this.font, this.title, this.width / 2, top + 7, 0xFFFFFFFF);
		graphics.centeredText(this.font, Component.translatable("screen.warfare.blueprint"), this.width / 2, top + height - 12, 0xFFAAC8F0);

		ItemStack hovered = ItemStack.EMPTY;
		for (int i = 0; i < this.recipes.size(); i++) {
			BlueprintData.Recipe recipe = this.recipes.get(i);
			int x = left + 6 + (i % 2) * CARD_WIDTH;
			int y = top + 20 + (i / 2) * CARD_HEIGHT;
			for (int cell = 0; cell < 9; cell++) {
				int cx = x + 4 + (cell % 3) * 20;
				int cy = y + 4 + (cell / 3) * 20;
				graphics.fill(cx, cy, cx + 18, cy + 18, 0xFF123260);
				ItemStack item = stack(recipe.grid()[cell]);
				if (item.isEmpty()) continue;
				graphics.item(item, cx + 1, cy + 1);
				if (mouseX >= cx && mouseX < cx + 18 && mouseY >= cy && mouseY < cy + 18) hovered = item;
			}
			graphics.text(this.font, "→", x + 68, y + 30, 0xFFFFFFFF, false);
			ItemStack result = stack(recipe.result());
			graphics.fill(x + 82, y + 22, x + 108, y + 48, 0xFF123260);
			graphics.item(result, x + 87, y + 27);
			if (recipe.count() > 1) graphics.text(this.font, "x" + recipe.count(), x + 88, y + 50, 0xFFFFFFFF, false);
			if (mouseX >= x + 82 && mouseX < x + 108 && mouseY >= y + 22 && mouseY < y + 48) hovered = result;
		}
		if (!hovered.isEmpty()) {
			Component name = hovered.getItem().getName(hovered);
			int w = this.font.width(name);
			int tx = Math.min(mouseX + 10, this.width - w - 6);
			graphics.fill(tx - 3, mouseY - 14, tx + w + 3, mouseY - 2, 0xF0100010);
			graphics.text(this.font, name, tx, mouseY - 12, 0xFFFFFFFF, true);
		}
	}
}
