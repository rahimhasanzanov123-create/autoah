package ru.autoah;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Настройки мода, хранятся в config/autoah.json */
public final class AhConfig {
    public static class Entry {
        public String item;                 // "minecraft:diamond"
        public String nameContains = "";    // необязательно: часть названия (для кастомных предметов)
        public String price = "1000";       // уходит на сервер как есть: /ah sell <price>
        public boolean enabled = true;

        public transient boolean listed;    // сейчас выставлен (по данным мода)
        public transient long listedAt;
        public transient long retryAt;
        public transient int sold;
    }

    // --- аукцион ---
    public int intervalSeconds = 60;
    public String sellCommand = "ah sell";
    public String openCommand = "ah";
    public String mySalesButton = "мои продаж|ваши продаж|ваши товар|мои товар|ваши лот|мои лот";
    public String relistButton = "перевыстав";
    public int relistClicks = 1;
    public String soldKeywords = "купил у вас|купил ваш|приобрел ваш|приобрёл ваш|ваш предмет|ваш лот|ваш товар";
    public int maxLots = 3;

    // --- задержки (в тиках, 20 тиков = 1 сек) ---
    public int sellDelayTicks = 6;
    public int stepDelayTicks = 30;
    public int clickDelayTicks = 10;

    // --- прочее ---
    public int workSlot = 8;          // хотбар-слот 0..8, если нет пустого
    public boolean debugMenu = false; // печатать названия слотов открытого меню в чат

    public List<Entry> items = new ArrayList<>();

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static AhConfig instance = new AhConfig();

    public static AhConfig get() { return instance; }

    /** "а|б|в" -> ["а","б","в"] в нижнем регистре */
    public static List<String> split(String s) {
        List<String> out = new ArrayList<>();
        if (s == null) return out;
        for (String part : s.split("\\|")) {
            String t = part.trim().toLowerCase(Locale.ROOT);
            if (!t.isEmpty()) out.add(t);
        }
        return out;
    }

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("autoah.json");
    }

    public static void load() {
        try {
            Path p = path();
            if (Files.exists(p)) {
                AhConfig c = GSON.fromJson(Files.readString(p, StandardCharsets.UTF_8), AhConfig.class);
                if (c != null) {
                    if (c.items == null) c.items = new ArrayList<>();
                    for (Entry e : c.items) {
                        if (e.nameContains == null) e.nameContains = "";
                        if (e.price == null) e.price = "1000";
                    }
                    if (c.sellCommand == null) c.sellCommand = "ah sell";
                    if (c.openCommand == null) c.openCommand = "ah";
                    if (c.mySalesButton == null) c.mySalesButton = "";
                    if (c.relistButton == null) c.relistButton = "";
                    if (c.soldKeywords == null) c.soldKeywords = "";
                    if (c.intervalSeconds < 5) c.intervalSeconds = 5;
                    if (c.sellDelayTicks < 1) c.sellDelayTicks = 1;
                    if (c.stepDelayTicks < 5) c.stepDelayTicks = 5;
                    if (c.clickDelayTicks < 3) c.clickDelayTicks = 3;
                    if (c.maxLots < 1) c.maxLots = 1;
                    if (c.relistClicks < 1) c.relistClicks = 1;
                    c.workSlot = Math.max(0, Math.min(8, c.workSlot));
                    instance = c;
                }
            }
        } catch (Exception e) {
            System.err.println("[AutoAH] Не удалось прочитать конфиг: " + e);
        }
    }

    public static void save() {
        try {
            Files.writeString(path(), GSON.toJson(instance), StandardCharsets.UTF_8);
        } catch (Exception e) {
            System.err.println("[AutoAH] Не удалось сохранить конфиг: " + e);
        }
    }
}
