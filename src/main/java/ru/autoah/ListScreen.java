package ru.autoah;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Список выбранных предметов с быстрым редактированием цены. */
public class ListScreen extends Screen {
    private static final int PW = 380;
    private static final int PH = 262;
    private static final int ROWS = 6;

    private final Screen parent;
    private int x0, y0;
    private int page = 0;

    public ListScreen(Screen parent) {
        super(Component.literal("Список"));
        this.parent = parent;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(parent);
    }

    @Override
    protected void init() {
        x0 = (this.width - PW) / 2;
        y0 = (this.height - PH) / 2;
        AhConfig cfg = AhConfig.get();
        List<AhConfig.Entry> items = cfg.items;
        int pages = Math.max(1, (items.size() + ROWS - 1) / ROWS);
        if (page >= pages) page = pages - 1;
        if (page < 0) page = 0;

        for (int i = 0; i < ROWS; i++) {
            int index = page * ROWS + i;
            if (index >= items.size()) break;
            AhConfig.Entry e = items.get(index);
            int ry = y0 + 52 + i * 26;

            EditBox pb = new EditBox(this.font, x0 + 190, ry, 66, 20, Component.literal("Цена"));
            pb.setFilter(Ui::priceFilter);
            pb.setValue(e.price == null ? "" : e.price);
            pb.setResponder(s -> { e.price = s; AhConfig.save(); });
            addRenderableWidget(pb);

            addRenderableWidget(Button.builder(Ui.onOff(e.enabled), b -> {
                e.enabled = !e.enabled;
                AhConfig.save();
                b.setMessage(Ui.onOff(e.enabled));
            }).bounds(x0 + 260, ry, 46, 20).build());

            addRenderableWidget(Button.builder(Component.literal("Изм."),
                    b -> this.minecraft.setScreen(new ItemScreen(this, e, false)))
                    .bounds(x0 + 310, ry, 36, 20).build());

            addRenderableWidget(Button.builder(Component.literal("X"), b -> {
                cfg.items.remove(e);
                AhConfig.save();
                rebuildWidgets();
            }).bounds(x0 + 350, ry, 20, 20).build());
        }

        addRenderableWidget(Button.builder(Component.literal("<"), b -> { page--; rebuildWidgets(); })
                .bounds(x0 + 10, y0 + 236, 24, 20).build());
        addRenderableWidget(Button.builder(Component.literal(">"), b -> { page++; rebuildWidgets(); })
                .bounds(x0 + 38, y0 + 236, 24, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Назад"), b -> onClose())
                .bounds(x0 + 290, y0 + 236, 80, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        AhConfig cfg = AhConfig.get();
        Ui.panel(g, this.font, x0, y0, PW, PH, "Мой список", "выставляются по очереди, не больше " + cfg.maxLots + " лотов");

        int shown = Math.min(ROWS, Math.max(0, cfg.items.size() - page * ROWS));
        for (int i = 0; i < shown; i++) {
            int ry = y0 + 52 + i * 26;
            g.fill(x0 + 10, ry - 2, x0 + PW - 10, ry + 22, Ui.ROW);
        }

        super.render(g, mouseX, mouseY, delta);

        g.drawString(this.font, "Предмет", x0 + 40, y0 + 34, Ui.DIM);
        g.drawString(this.font, "Цена", x0 + 192, y0 + 34, Ui.DIM);

        for (int i = 0; i < shown; i++) {
            AhConfig.Entry e = cfg.items.get(page * ROWS + i);
            int ry = y0 + 52 + i * 26;
            ItemStack icon = ItemUtil.stackOf(e.item);
            if (!icon.isEmpty()) g.renderItem(icon, x0 + 14, ry + 2);
            g.fill(x0 + 32, ry + 8, x0 + 36, ry + 12, e.listed ? Ui.GREEN : 0xFF555B66);
            String name = ItemUtil.name(e.item);
            if (e.nameContains != null && !e.nameContains.isEmpty()) name += " [" + e.nameContains + "]";
            g.drawString(this.font, this.font.plainSubstrByWidth(name, 140), x0 + 40, ry + 3, Ui.TEXT);
            g.drawString(this.font, "продано: " + e.sold, x0 + 40, ry + 12, Ui.DIM);
        }
        if (cfg.items.isEmpty()) {
            String hint = "Список пуст. Откройте каталог и кликните по предмету.";
            g.drawString(this.font, hint, x0 + (PW - this.font.width(hint)) / 2, y0 + 120, Ui.DIM);
        }

        int pages = Math.max(1, (cfg.items.size() + ROWS - 1) / ROWS);
        g.drawString(this.font, (page + 1) + "/" + pages, x0 + 68, y0 + 242, Ui.DIM);
        g.drawString(this.font, "Зелёная метка: лот сейчас выставлен", x0 + 100, y0 + 242, Ui.DIM);
    }
}
