package dev.warfare.item;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** An attachment lying in the inventory. It is put on a gun from the modification screen. */
public class AttachmentItem extends Item {
	public final Attachment attachment;

	public AttachmentItem(Attachment attachment, Properties properties) {
		super(properties);
		this.attachment = attachment;
	}

	/** What the attachment changes, one line per stat: green is better, red is worse. */
	public static List<Component> effects(Attachment a) {
		List<Component> lines = new ArrayList<>();
		percent(lines, "recoil", a.recoil, false);
		percent(lines, "hip", a.hip, false);
		percent(lines, "aim", a.aim, false);
		percent(lines, "damage", a.damage, true);
		percent(lines, "range", a.range, true);
		percent(lines, "loudness", a.loudness, false);
		percent(lines, "magazine", a.magazine, true);
		percent(lines, "reload", a.reload, false);
		percent(lines, "aim_speed", a.aimSpeed, true);
		if (a.hidesFlash()) lines.add(Component.translatable("stat.warfare.no_flash").withStyle(ChatFormatting.GREEN));
		if (a == Attachment.BIPOD) lines.add(Component.translatable("stat.warfare.crouched").withStyle(ChatFormatting.GRAY));
		return lines;
	}

	private static void percent(List<Component> lines, String stat, float factor, boolean moreIsBetter) {
		int change = Math.round((factor - 1f) * 100);
		if (change == 0) return;
		lines.add(Component.translatable("stat.warfare." + stat, (change > 0 ? "+" : "") + change + "%")
				.withStyle(change > 0 == moreIsBetter ? ChatFormatting.GREEN : ChatFormatting.RED));
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
			Consumer<Component> lines, TooltipFlag flag) {
		lines.accept(Component.translatable("slot.warfare." + this.attachment.slot.id).withStyle(ChatFormatting.AQUA));
		effects(this.attachment).forEach(lines);
		StringBuilder guns = new StringBuilder();
		for (GunSpec gun : GunSpec.values()) {
			if (this.attachment.fits(gun)) guns.append(guns.isEmpty() ? "" : ", ").append(gun.id.toUpperCase(java.util.Locale.ROOT));
		}
		lines.accept(Component.literal(guns.toString()).withStyle(ChatFormatting.DARK_GRAY));
	}
}
