package ru.autoah;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Главное меню (Right Shift): каталог ВСЕХ предметов с поиском. Клик по предмету — настройка цены. */
public class AhScreen extends Screen {
    private static final int COLS = 15;
    private static final int ROWS = 6;
    private static final int CELL = 22;
    private static final int PER = COLS * ROWS;
    private static final int PW = 380;
    private static final int PH = 262;

    private static String lastSearch = "";
    private static int lastPage = 0;

    private int x0, y0, gx, gy;
    private EditBox searchBox;
    private final Button[] cells = new Button[PER];
    private final ItemUtil.CatalogItem[] cellItem = new ItemUtil.CatalogItem[PER];
    private List<ItemUtil.CatalogItem> filtered = new ArrayList<>();
    private int page;
    private String note = "";
    private long noteUntil;

    public AhScreen() {
        super(Component.literal("AutoAH"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private void flash(String msg) {
        note = msg;
        noteUntil = System.currentTimeMillis() + 3000;
    }

    private Component startLabel() {
        return AutoSeller.isRunning()
                ? Component.literal("Стоп").withStyle(ChatFormatting.RED)
                : Component.literal("Старт").withStyle(ChatFormatting.GREEN);
    }

    @Override
    protected void init() {
        AhConfig cfg = AhConfig.get();
        x0 = (this.width - PW) / 2;
        y0 = (this.height - PH) / 2;
        gx = x0 + (PW - COLS * CELL) / 2;
        gy = y0 + 80;
        page = lastPage;

        // ряд A: запуск и интервал
        addRenderableWidget(Button.builder(startLabel(), b -> {
            if (AutoSeller.isRunning()) AutoSeller.stop(); else AutoSeller.start();
            b.setMessage(startLabel());
        }).bounds(x0 + 10, y0 + 28, 90, 20).build());

        EditBox intervalBox = new EditBox(this.font, x0 + 166, y0 + 28, 44, 20, Component.literal("Интервал"));
        intervalBox.setFilter(s -> s.matches("[0-9]{0,4}"));
        intervalBox.setValue(String.valueOf(cfg.intervalSeconds));
        intervalBox.setResponder(s -> {
            if (!s.isEmpty()) {
                cfg.intervalSeconds = Math.max(5, Integer.parseInt(s));
                AhConfig.save();
            }
        });
        addRenderableWidget(intervalBox);

        // ряд B: поиск и переходы
        searchBox = new EditBox(this.font, x0 + 10, y0 + 52, 150, 20, Component.literal("Поиск"));
        searchBox.setMaxLength(40);
        searchBox.setValue(lastSearch);
        searchBox.setResponder(s -> {
            lastSearch = s;
            page = 0;
            applyFilter();
            refreshCells();
        });
        addRenderableWidget(searchBox);

        addRenderableWidget(Button.builder(Component.literal("Из руки"), b -> fromHand())
                .bounds(x0 + 164, y0 + 52, 54, 20).build());
        addRenderableWidget(Button.builder(
                Component.literal("Список (" + cfg.items.size() + ")"),
                b -> { lastPage = page; this.minecraft.setScreen(new ListScreen(this)); })
                .bounds(x0 + 222, y0 + 52, 74, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Настройки"),
                b -> { lastPage = page; this.minecraft.setScreen(new SettingsScreen(this)); })
                .bounds(x0 + 300, y0 + 52, 70, 20).build());

        // сетка предметов
        for (int i = 0; i < PER; i++) {
            final int idx = i;
            int c = i % COLS;
            int r = i / COLS;
            cells[i] = Button.builder(Component.empty(), b -> openCell(idx))
                    .bounds(gx + c * CELL, gy + r * CELL, CELL, CELL).build();
            addRenderableWidget(cells[i]);
        }

        // футер
        addRenderableWidget(Button.builder(Component.literal("<"), b -> { page--; refreshCells(); })
                .bounds(x0 + 10, y0 + 236, 24, 20).build());
        addRenderableWidget(Button.builder(Component.literal(">"), b -> { page++; refreshCells(); })
                .bounds(x0 + 38, y0 + 236, 24, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Закрыть"), b -> onClose())
                .bounds(x0 + 290, y0 + 236, 80, 20).build());

        applyFilter();
        refreshCells();
    }

    private void applyFilter() {
        String q = lastSearch.trim().toLowerCase(Locale.ROOT);
        filtered = new ArrayList<>();
        for (ItemUtil.CatalogItem c : ItemUtil.catalog()) {
            if (q.isEmpty() || c.nameLower.contains(q) || c.id.contains(q)) filtered.add(c);
        }
    }

    private int pages() {
        return Math.max(1, (filtered.size() + PER - 1) / PER);
    }

    private AhConfig.Entry findEntry(String id) {
        for (AhConfig.Entry e : AhConfig.get().items) {
            if (id.equals(e.item)) return e;
        }
        return null;
    }

    private void refreshCells() {
        if (page >= pages()) page = pages() - 1;
        if (page < 0) page = 0;
        for (int i = 0; i < PER; i++) {
            int idx = page * PER + i;
            if (idx < filtered.size()) {
                ItemUtil.CatalogItem c = filtered.get(idx);
                cellItem[i] = c;
                cells[i].visible = true;
                cells[i].active = true;
                AhConfig.Entry e = findEntry(c.id);
                String tip = c.name + (e != null ? "  |  цена: " + e.price : "");
                cells[i].setTooltip(Tooltip.create(Component.literal(tip)));
            } else {
                cellItem[i] = null;
                cells[i].visible = false;
                cells[i].active = false;
            }
        }
    }

    private void openCell(int i) {
        ItemUtil.CatalogItem c = cellItem[i];
        if (c == null) return;
        lastPage = page;
        AhConfig.Entry e = findEntry(c.id);
        boolean isNew = (e == null);
        if (e == null) {
            e = new AhConfig.Entry();
            e.item = c.id;
            e.price = Ui.lastPrice;
        }
        this.minecraft.setScreen(new ItemScreen(this, e, isNew));
    }

    private void fromHand() {
        LocalPlayer p = this.minecraft.player;
        if (p == null) return;
        ItemStack s = p.getMainHandItem();
        if (s.isEmpty()) { flash("Возьмите предмет в руку"); return; }
        String id = ItemUtil.id(s);
        AhConfig.Entry e = new AhConfig.Entry();
        e.item = id;
        e.price = Ui.lastPrice;
        String hand = s.getHoverName().getString();
        if (!hand.equals(ItemUtil.name(id))) e.nameContains = hand; // кастомный предмет: ищем по названию
        lastPage = page;
        this.minecraft.setScreen(new ItemScreen(this, e, true));
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        boolean typing = this.getFocused() instanceof EditBox eb && eb.isFocused();
        if (!typing && AutoAhClient.OPEN_KEY != null && AutoAhClient.OPEN_KEY.matches(event)) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        Ui.panel(g, this.font, x0, y0, PW, PH, "AutoAH", "автоаукцион  |  FunTime");
        super.render(g, mouseX, mouseY, delta);

        boolean on = AutoSeller.isRunning();
        String st = on ? "[РАБОТАЕТ]" : "[ВЫКЛЮЧЕН]";
        g.drawString(this.font, st, x0 + PW - 10 - this.font.width(st), y0 + 7, on ? Ui.GREEN : Ui.RED);

        g.drawString(this.font, "Интервал:", x0 + 108, y0 + 34, Ui.TEXT);
        g.drawString(this.font, "сек", x0 + 214, y0 + 34, Ui.DIM);
        String next = on ? "След. заход: " + AutoSeller.secondsUntilNext() + " с" : "";
        g.drawString(this.font, next, x0 + PW - 10 - this.font.width(next), y0 + 34, Ui.DIM);

        if (searchBox.getValue().isEmpty() && !searchBox.isFocused()) {
            g.drawString(this.font, "Поиск предмета...", x0 + 15, y0 + 58, Ui.DIM);
        }

        // иконки поверх кнопок-ячеек
        for (int i = 0; i < PER; i++) {
            ItemUtil.CatalogItem c = cellItem[i];
            if (c == null) continue;
            int cx = gx + (i % COLS) * CELL;
            int cy = gy + (i / COLS) * CELL;
            g.renderItem(c.stack, cx + 3, cy + 3);
            AhConfig.Entry e = findEntry(c.id);
            if (e != null) g.fill(cx + 15, cy + 3, cx + 19, cy + 7, e.enabled ? Ui.GREEN : Ui.RED);
        }
        if (filtered.isEmpty()) {
            String none = "Ничего не найдено";
            g.drawString(this.font, none, x0 + (PW - this.font.width(none)) / 2, gy + 50, Ui.DIM);
        }

        String legend = "Клик по предмету: цена и настройки.  Точка: предмет в списке.";
        g.drawString(this.font, legend, x0 + 10, y0 + 216, Ui.DIM);

        g.drawString(this.font, (page + 1) + "/" + pages(), x0 + 68, y0 + 242, Ui.DIM);
        boolean flashing = System.currentTimeMillis() < noteUntil;
        String msg = this.font.plainSubstrByWidth(flashing ? note : AutoSeller.status(), 160);
        g.drawString(this.font, msg, x0 + 110, y0 + 242, flashing ? Ui.RED : Ui.DIM);
    }
}
