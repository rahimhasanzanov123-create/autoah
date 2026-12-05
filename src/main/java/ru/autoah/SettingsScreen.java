package ru.autoah;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Команды, названия кнопок меню аукциона, слова из чата и задержки. */
public class SettingsScreen extends Screen {
    private static final int PW = 380;
    private static final int PH = 272;

    private record Label(String text, int x, int y) {}

    private final Screen parent;
    private final List<Label> labels = new ArrayList<>();
    private int x0, y0;

    public SettingsScreen(Screen parent) {
        super(Component.literal("Настройки"));
        this.parent = parent;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        AhConfig.save();
        this.minecraft.setScreen(parent);
    }

    private void textField(String label, int x, int y, int w, int max, String value, Consumer<String> setter) {
        labels.add(new Label(label, x, y));
        EditBox b = new EditBox(this.font, x, y + 10, w, 20, Component.literal(label));
        b.setMaxLength(max);
        b.setValue(value == null ? "" : value);
        b.setResponder(setter);
        addRenderableWidget(b);
    }

    private void numField(String label, int x, int y, int w, int value, Consumer<Integer> setter) {
        labels.add(new Label(label, x, y));
        EditBox b = new EditBox(this.font, x, y + 10, w, 20, Component.literal(label));
        b.setFilter(s -> s.matches("[0-9]{0,4}"));
        b.setValue(String.valueOf(value));
        b.setResponder(s -> {
            if (!s.isEmpty()) setter.accept(Integer.parseInt(s));
        });
        addRenderableWidget(b);
    }

    @Override
    protected void init() {
        labels.clear();
        x0 = (this.width - PW) / 2;
        y0 = (this.height - PH) / 2;
        AhConfig c = AhConfig.get();

        int lx = x0 + 10, rx = x0 + 196, w = 174;
        int y = y0 + 30, step = 34;

        // левая колонка: команды и тексты
        textField("Команда продажи (+ цена)", lx, y, w, 64, c.sellCommand, s -> c.sellCommand = s);
        textField("Команда открытия аукциона", lx, y + step, w, 64, c.openCommand, s -> c.openCommand = s);
        textField("Кнопка «мои продажи» (имя или слот)", lx, y + step * 2, w, 120, c.mySalesButton, s -> c.mySalesButton = s);
        textField("Кнопка «перевыставить» (имя или слот)", lx, y + step * 3, w, 120, c.relistButton, s -> c.relistButton = s);
        textField("Слова в чате о покупке (через |)", lx, y + step * 4, w, 200, c.soldKeywords, s -> c.soldKeywords = s);
        numField("Кликов по «перевыставить»", lx, y + step * 5, 60, c.relistClicks, v -> c.relistClicks = Math.max(1, v));

        // правая колонка: задержки
        numField("Задержка перед командой, тики", rx, y, 60, c.sellDelayTicks, v -> c.sellDelayTicks = Math.max(1, v));
        numField("Пауза между командами, тики", rx, y + step, 60, c.stepDelayTicks, v -> c.stepDelayTicks = Math.max(5, v));
        numField("Ожидание меню/кликов, тики", rx, y + step * 2, 60, c.clickDelayTicks, v -> c.clickDelayTicks = Math.max(3, v));
        numField("Макс. лотов одновременно", rx, y + step * 3, 60, c.maxLots, v -> c.maxLots = Math.max(1, v));
        numField("Слот хотбара для переноса (1-9)", rx, y + step * 4, 60, c.workSlot + 1,
                v -> c.workSlot = Math.max(0, Math.min(8, v - 1)));

        labels.add(new Label("Отладка: печатать слоты меню в чат", rx, y + step * 5));
        addRenderableWidget(Button.builder(Ui.onOff(c.debugMenu), b -> {
            c.debugMenu = !c.debugMenu;
            b.setMessage(Ui.onOff(c.debugMenu));
        }).bounds(rx, y + step * 5 + 10, 60, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Готово"), b -> onClose())
                .bounds(x0 + 290, y0 + PH - 28, 80, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        Ui.panel(g, this.font, x0, y0, PW, PH, "Настройки", "1 сек = 20 тиков");
        super.render(g, mouseX, mouseY, delta);
        for (Label l : labels) {
            g.drawString(this.font, this.font.plainSubstrByWidth(l.text(), 176), l.x(), l.y(), Ui.DIM);
        }
        g.drawString(this.font, "Не знаете названия кнопок? Включите отладку и откройте /ah.", x0 + 10, y0 + PH - 22, Ui.DIM);
    }
}
