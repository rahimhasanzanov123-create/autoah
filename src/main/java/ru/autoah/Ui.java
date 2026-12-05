package ru.autoah;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Общие цвета и мелкие помощники для экранов. */
final class Ui {
    static final int BORDER = 0xFF2B6CB0;
    static final int BG = 0xF0141821;
    static final int HEAD = 0xFF1B2433;
    static final int ACCENT = 0xFF4FC3F7;
    static final int TEXT = 0xFFFFFFFF;
    static final int DIM = 0xFF9AA5B1;
    static final int GREEN = 0xFF66DD77;
    static final int RED = 0xFFFF6B6B;
    static final int ROW = 0x30FFFFFF;

    static String lastPrice = "1000";

    private Ui() {}

    static void panel(GuiGraphics g, Font font, int x, int y, int w, int h, String title, String sub) {
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, BORDER);
        g.fill(x, y, x + w, y + h, BG);
        g.fill(x, y, x + w, y + 22, HEAD);
        g.fill(x, y + 22, x + w, y + 23, ACCENT);
        g.drawString(font, title, x + 10, y + 7, ACCENT);
        if (sub != null && !sub.isEmpty()) {
            g.drawString(font, sub, x + 12 + font.width(title), y + 7, DIM);
        }
    }

    static Component onOff(boolean on) {
        return on ? Component.literal("ВКЛ").withStyle(ChatFormatting.GREEN)
                  : Component.literal("ВЫКЛ").withStyle(ChatFormatting.RED);
    }

    static boolean priceOk(String p) {
        return p != null && p.trim().matches("[0-9]{1,12}[kKmMbB]?");
    }

    static boolean priceFilter(String s) {
        return s.matches("[0-9]{0,12}[kKmMbB]?");
    }
}
