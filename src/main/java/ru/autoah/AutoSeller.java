package ru.autoah;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Что делает мод:
 *  1) Для каждого включённого предмета, который сейчас не выставлен: берёт его из инвентаря в хотбар,
 *     выбирает слот, ждёт sellDelayTicks (6) и отправляет "/ah sell <цена>".
 *  2) Раз в интервал открывает аукцион, заходит в "мои продажи" и жмёт "перевыставить".
 *  3) Следит за чатом: если пришло сообщение о покупке, помечает лот проданным и выставляет следующий.
 */
public final class AutoSeller {
    private enum Phase { IDLE, SELL_MOVE, SELL_SEND, AH_OPEN, AH_WAIT_MENU, AH_CLICK_SALES, AH_CLICK_RELIST, AH_CLOSE }

    private static boolean running;
    private static Phase phase = Phase.IDLE;
    private static int untilVisit;
    private static int wait;
    private static int timeout;
    private static int relistDone;
    private static AhConfig.Entry cur;
    private static int curSlot;
    private static String status = "Остановлен";

    private AutoSeller() {}

    public static boolean isRunning() { return running; }

    public static String status() { return status; }

    public static int secondsUntilNext() {
        return running ? Math.max(0, (untilVisit + 19) / 20) : 0;
    }

    public static void start() {
        running = true;
        phase = Phase.IDLE;
        wait = 0;
        untilVisit = Math.max(5, AhConfig.get().intervalSeconds) * 20;
        status = "Запущен";
    }

    public static void stop() {
        running = false;
        phase = Phase.IDLE;
        status = "Остановлен";
    }

    // ---------------- вспомогательное ----------------

    private static String clean(String cmd) {
        if (cmd == null) return "";
        String s = cmd.trim();
        while (s.startsWith("/")) s = s.substring(1);
        return s.trim();
    }

    private static void say(LocalPlayer p, String msg) {
        status = msg;
        p.displayClientMessage(Component.literal("[AutoAH] " + msg), true);
    }

    private static boolean matches(AhConfig.Entry e, ItemStack st) {
        if (st.isEmpty() || e.item == null) return false;
        if (!ItemUtil.id(st).equals(e.item)) return false;
        String f = e.nameContains == null ? "" : e.nameContains.trim();
        if (f.isEmpty()) return true;
        return ItemUtil.plain(st.getHoverName().getString()).contains(f.toLowerCase());
    }

    private static boolean hasListed(AhConfig cfg) {
        for (AhConfig.Entry e : cfg.items) if (e.listed) return true;
        return false;
    }

    private static boolean foreignMenu(LocalPlayer p) {
        return p.containerMenu != p.inventoryMenu;
    }

    private static boolean menuHasItems(LocalPlayer p) {
        for (Slot s : p.containerMenu.slots) {
            if (s.container != p.getInventory() && !s.getItem().isEmpty()) return true;
        }
        return false;
    }

    /** Индекс слота-кнопки: ключ = число (номер слота) или часть названия. */
    private static int findButton(LocalPlayer p, String spec) {
        List<String> keys = AhConfig.split(spec);
        if (keys.isEmpty()) return -1;
        AbstractContainerMenu m = p.containerMenu;
        for (String k : keys) {
            if (k.matches("[0-9]{1,3}")) {
                int idx = Integer.parseInt(k);
                if (idx < m.slots.size()) return idx;
            }
        }
        for (Slot s : m.slots) {
            if (s.container == p.getInventory()) continue;
            ItemStack st = s.getItem();
            if (st.isEmpty()) continue;
            String name = ItemUtil.plain(st.getHoverName().getString());
            for (String k : keys) {
                if (!k.matches("[0-9]{1,3}") && name.contains(k)) return s.index;
            }
        }
        return -1;
    }

    private static void dump(LocalPlayer p) {
        p.displayClientMessage(Component.literal("[AutoAH] Слоты открытого меню:"), false);
        int n = 0;
        for (Slot s : p.containerMenu.slots) {
            if (s.container == p.getInventory()) continue;
            ItemStack st = s.getItem();
            if (st.isEmpty()) continue;
            p.displayClientMessage(Component.literal("  " + s.index + " : " + st.getHoverName().getString()), false);
            if (++n >= 54) break;
        }
    }

    private static boolean clickSlot(Minecraft mc, LocalPlayer p, int index) {
        boolean ok = ContainerClicker.click(mc, p.containerMenu.containerId, index, 0, ClickType.PICKUP, p);
        if (!ok) say(p, "Не удалось кликнуть по слоту (API)");
        return ok;
    }

    // ---------------- чат: покупка ----------------

    public static void onMessage(String raw) {
        if (!running || raw == null) return;
        AhConfig cfg = AhConfig.get();
        String low = ItemUtil.plain(raw);
        boolean sold = false;
        for (String k : AhConfig.split(cfg.soldKeywords)) {
            if (low.contains(k)) { sold = true; break; }
        }
        if (!sold) return;

        AhConfig.Entry hit = null;
        for (AhConfig.Entry e : cfg.items) {
            if (!e.listed) continue;
            String nm = ItemUtil.plain(ItemUtil.name(e.item));
            String f = e.nameContains == null ? "" : e.nameContains.trim().toLowerCase();
            if (low.contains(nm) || (!f.isEmpty() && low.contains(f))) { hit = e; break; }
        }
        if (hit == null) { // не нашли название в сообщении: считаем самый старый лот проданным
            for (AhConfig.Entry e : cfg.items) {
                if (e.listed && (hit == null || e.listedAt < hit.listedAt)) hit = e;
            }
        }
        if (hit != null) {
            hit.listed = false;
            hit.retryAt = 0;
            hit.sold++;
            status = "Продано: " + ItemUtil.name(hit.item) + " (всего " + hit.sold + ")";
        }
    }

    // ---------------- основной цикл ----------------

    public static void tick(Minecraft mc) {
        if (!running) return;
        LocalPlayer p = mc.player;
        if (p == null || mc.gameMode == null) {
            stop();
            status = "Нет подключения";
            return;
        }
        if (untilVisit > 0) untilVisit--;
        if (wait > 0) { wait--; return; }

        AhConfig cfg = AhConfig.get();
        long now = System.currentTimeMillis();

        switch (phase) {
            case IDLE -> idle(mc, p, cfg, now);

            case SELL_MOVE -> {
                p.getInventory().setSelectedSlot(curSlot);
                phase = Phase.SELL_SEND;
                wait = cfg.sellDelayTicks;
            }

            case SELL_SEND -> {
                String sell = clean(cfg.sellCommand);
                if (!sell.isEmpty() && matches(cur, p.getMainHandItem())) {
                    String price = cur.price.trim();
                    p.connection.sendCommand(sell + " " + price);
                    cur.listed = true;
                    cur.listedAt = now;
                    say(p, "Выставлено: " + ItemUtil.name(cur.item) + " за " + price);
                    wait = cfg.stepDelayTicks;
                } else {
                    cur.retryAt = now + 10_000L;
                    say(p, "Не удалось взять в руку: " + ItemUtil.name(cur.item));
                }
                phase = Phase.IDLE;
            }

            case AH_OPEN -> {
                untilVisit = Math.max(5, cfg.intervalSeconds) * 20;
                if (foreignMenu(p)) {
                    p.closeContainer();
                    wait = 6;
                    return;
                }
                String open = clean(cfg.openCommand);
                if (open.isEmpty()) { phase = Phase.IDLE; return; }
                p.connection.sendCommand(open);
                phase = Phase.AH_WAIT_MENU;
                timeout = 80;
                wait = 5;
            }

            case AH_WAIT_MENU -> {
                if (foreignMenu(p) && menuHasItems(p)) {
                    if (cfg.debugMenu) dump(p);
                    phase = Phase.AH_CLICK_SALES;
                    wait = cfg.clickDelayTicks;
                } else if (--timeout <= 0) {
                    say(p, "Аукцион не открылся");
                    phase = Phase.IDLE;
                }
            }

            case AH_CLICK_SALES -> {
                int idx = findButton(p, cfg.mySalesButton);
                if (idx < 0) {
                    say(p, "Не найдена кнопка «мои продажи» (см. Настройки)");
                    if (cfg.debugMenu) dump(p);
                    phase = Phase.AH_CLOSE;
                    return;
                }
                if (!clickSlot(mc, p, idx)) { phase = Phase.AH_CLOSE; return; }
                relistDone = 0;
                phase = Phase.AH_CLICK_RELIST;
                wait = cfg.clickDelayTicks * 2;
            }

            case AH_CLICK_RELIST -> {
                if (!foreignMenu(p)) {
                    say(p, "Меню закрылось");
                    phase = Phase.IDLE;
                    return;
                }
                if (relistDone == 0 && cfg.debugMenu) dump(p);
                int idx = findButton(p, cfg.relistButton);
                if (idx < 0) {
                    say(p, relistDone > 0 ? "Перевыставлено" : "Не найдена кнопка «перевыставить» (см. Настройки)");
                    phase = Phase.AH_CLOSE;
                    return;
                }
                if (!clickSlot(mc, p, idx)) { phase = Phase.AH_CLOSE; return; }
                relistDone++;
                wait = cfg.clickDelayTicks;
                if (relistDone >= Math.max(1, cfg.relistClicks)) {
                    for (AhConfig.Entry e : cfg.items) if (e.listed) e.listedAt = now;
                    say(p, "Перевыставлено");
                    phase = Phase.AH_CLOSE;
                }
            }

            case AH_CLOSE -> {
                if (foreignMenu(p)) p.closeContainer();
                phase = Phase.IDLE;
                wait = 10;
            }
        }
    }

    private static void idle(Minecraft mc, LocalPlayer p, AhConfig cfg, long now) {
        if (foreignMenu(p)) return; // игрок сам что-то открыл — не мешаем

        // 1) выставить то, что сейчас не стоит на аукционе
        int active = 0;
        for (AhConfig.Entry e : cfg.items) if (e.listed) active++;
        if (active < cfg.maxLots) {
            for (AhConfig.Entry e : cfg.items) {
                if (!e.enabled || e.listed || e.item == null || !Ui.priceOk(e.price) || now < e.retryAt) continue;
                if (prepareSell(mc, p, cfg, e, now)) return;
            }
        }

        // 2) зайти на аукцион и перевыставить
        if (untilVisit <= 0) {
            if (hasListed(cfg)) phase = Phase.AH_OPEN;
            else untilVisit = Math.max(5, cfg.intervalSeconds) * 20;
        }
    }

    /** Подготовка продажи: найти предмет, при необходимости переложить в хотбар. */
    private static boolean prepareSell(Minecraft mc, LocalPlayer p, AhConfig cfg, AhConfig.Entry e, long now) {
        // уже в хотбаре?
        for (int i = 0; i < 9; i++) {
            if (matches(e, p.getInventory().getItem(i))) {
                cur = e;
                curSlot = i;
                phase = Phase.SELL_MOVE;
                wait = 0;
                return true;
            }
        }
        // в основном инвентаре — переложить в хотбар
        for (int i = 9; i < 36; i++) {
            if (matches(e, p.getInventory().getItem(i))) {
                int target = -1;
                for (int h = 0; h < 9; h++) {
                    if (p.getInventory().getItem(h).isEmpty()) { target = h; break; }
                }
                if (target < 0) target = Math.max(0, Math.min(8, cfg.workSlot));
                // slot i основного инвентаря == номер слота в меню инвентаря; SWAP с кнопкой = слот хотбара
                if (!ContainerClicker.click(mc, p.inventoryMenu.containerId, i, target, ClickType.SWAP, p)) {
                    say(p, "Не удалось переложить предмет (API)");
                    e.retryAt = now + 30_000L;
                    return false;
                }
                cur = e;
                curSlot = target;
                phase = Phase.SELL_MOVE;
                wait = cfg.clickDelayTicks;
                return true;
            }
        }
        e.retryAt = now + Math.max(5, cfg.intervalSeconds) * 1000L;
        say(p, "Нет в инвентаре: " + ItemUtil.name(e.item));
        return false;
    }
}
