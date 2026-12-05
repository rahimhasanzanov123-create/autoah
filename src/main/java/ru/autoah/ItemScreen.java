package ru.autoah;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Настройка одного предмета: цена, фильтр по названию, вкл/выкл. */
public class ItemScreen extends Screen {
    private static final int PW = 320;
    private static final int PH = 190;

    private final Screen parent;
    private final AhConfig.Entry entry;
    private final boolean isNew;
    private int x0, y0;
    private EditBox priceBox, nameBox;
    private Button toggleBtn;
    private boolean enabled;
    private String note = "";
    private long noteUntil;

    public ItemScreen(Screen parent, AhConfig.Entry entry, boolean isNew) {
        super(Component.literal("Предмет"));
        this.parent = parent;
        this.entry = entry;
        this.isNew = isNew;
        this.enabled = entry.enabled;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(parent);
    }

    private void flash(String m) {
        note = m;
        noteUntil = System.currentTimeMillis() + 3000;
    }

    @Override
    protected void init() {
        x0 = (this.width - PW) / 2;
        y0 = (this.height - PH) / 2;

        priceBox = new EditBox(this.font, x0 + 104, y0 + 62, 110, 20, Component.literal("Цена"));
        priceBox.setFilter(Ui::priceFilter);
        priceBox.setValue(entry.price == null ? "" : entry.price);
        addRenderableWidget(priceBox);

        toggleBtn = Button.builder(Ui.onOff(enabled), b -> {
            enabled = !enabled;
            b.setMessage(Ui.onOff(enabled));
        }).bounds(x0 + 222, y0 + 62, 84, 20).build();
        addRenderableWidget(toggleBtn);

        nameBox = new EditBox(this.font, x0 + 104, y0 + 88, 202, 20, Component.literal("Название"));
        nameBox.setMaxLength(60);
        nameBox.setValue(entry.nameContains == null ? "" : entry.nameContains);
        addRenderableWidget(nameBox);

        addRenderableWidget(Button.builder(Component.literal("Название из руки"), b -> {
            LocalPlayer p = this.minecraft.player;
            if (p == null) return;
            ItemStack s = p.getMainHandItem();
            if (s.isEmpty()) { flash("Рука пуста"); return; }
            nameBox.setValue(s.getHoverName().getString());
        }).bounds(x0 + 104, y0 + 112, 130, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Очистить"), b -> nameBox.setValue(""))
                .bounds(x0 + 238, y0 + 112, 68, 20).build());

        addRenderableWidget(Button.builder(Component.literal(isNew ? "Добавить" : "Сохранить"), b -> save(false))
                .bounds(x0 + 10, y0 + 160, 84, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Ещё лот"), b -> save(true))
                .bounds(x0 + 98, y0 + 160, 66, 20).build());
        if (!isNew) {
            addRenderableWidget(Button.builder(Component.literal("Удалить"), b -> {
                AhConfig.get().items.remove(entry);
                AhConfig.save();
                onClose();
            }).bounds(x0 + 168, y0 + 160, 70, 20).build());
        }
        addRenderableWidget(Button.builder(Component.literal("Назад"), b -> onClose())
                .bounds(x0 + 242, y0 + 160, 68, 20).build());
    }

    private boolean save(boolean another) {
        String price = priceBox.getValue().trim();
        if (!Ui.priceOk(price)) { flash("Введите цену (например 5000 или 5k)"); return false; }
        entry.price = price;
        entry.nameContains = nameBox.getValue().trim();
        entry.enabled = enabled;
        Ui.lastPrice = price;
        AhConfig cfg = AhConfig.get();
        if (!cfg.items.contains(entry)) cfg.items.add(entry);
        AhConfig.save();
        if (another) {
            AhConfig.Entry n = new AhConfig.Entry();
            n.item = entry.item;
            n.price = price;
            this.minecraft.setScreen(new ItemScreen(parent, n, true));
        } else {
            onClose();
        }
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        Ui.panel(g, this.font, x0, y0, PW, PH, "Настройка предмета", "");
        super.render(g, mouseX, mouseY, delta);

        ItemStack icon = ItemUtil.stackOf(entry.item);
        if (!icon.isEmpty()) g.renderItem(icon, x0 + 14, y0 + 32);
        g.drawString(this.font, ItemUtil.name(entry.item), x0 + 38, y0 + 37, Ui.TEXT);
        g.drawString(this.font, String.valueOf(entry.item), x0 + 38, y0 + 47, Ui.DIM);

        g.drawString(this.font, "Цена:", x0 + 14, y0 + 68, Ui.TEXT);
        g.drawString(this.font, "Название:", x0 + 14, y0 + 94, Ui.TEXT);
        g.drawString(this.font, "(необязательно)", x0 + 14, y0 + 106, Ui.DIM);
        g.drawString(this.font, "Команда: /ah sell " + (priceBox.getValue().isEmpty() ? "<цена>" : priceBox.getValue()),
                x0 + 14, y0 + 140, Ui.DIM);

        if (System.currentTimeMillis() < noteUntil) {
            g.drawString(this.font, note, x0 + 14, y0 + 148, Ui.RED);
        }
    }
}
