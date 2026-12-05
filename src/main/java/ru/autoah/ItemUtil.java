package ru.autoah;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ItemUtil {
    public static final class CatalogItem {
        public final String id;
        public final ItemStack stack;
        public final String name;
        public final String nameLower;

        CatalogItem(String id, ItemStack stack, String name) {
            this.id = id;
            this.stack = stack;
            this.name = name;
            this.nameLower = name.toLowerCase(Locale.ROOT);
        }
    }

    private static List<CatalogItem> catalog;
    private static final Map<String, CatalogItem> BY_ID = new HashMap<>();

    private ItemUtil() {}

    /** Все предметы игры (в алфавитном порядке), строится один раз. */
    public static List<CatalogItem> catalog() {
        if (catalog == null) {
            List<CatalogItem> list = new ArrayList<>();
            for (Item it : BuiltInRegistries.ITEM) {
                ItemStack st = new ItemStack(it);
                if (st.isEmpty()) continue; // воздух
                String id = BuiltInRegistries.ITEM.getKey(it).toString();
                CatalogItem c = new CatalogItem(id, st, st.getHoverName().getString());
                list.add(c);
                BY_ID.put(id, c);
            }
            list.sort(Comparator.comparing((CatalogItem c) -> c.nameLower));
            catalog = list;
        }
        return catalog;
    }

    /** "minecraft:diamond" и т.п. */
    public static String id(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    public static ItemStack stackOf(String id) {
        catalog();
        CatalogItem c = id == null ? null : BY_ID.get(id);
        return c == null ? ItemStack.EMPTY : c.stack;
    }

    public static String name(String id) {
        catalog();
        CatalogItem c = id == null ? null : BY_ID.get(id);
        return c == null ? String.valueOf(id) : c.name;
    }

    /** нижний регистр без цветовых кодов §x */
    public static String plain(String s) {
        return s == null ? "" : s.replaceAll("§.", "").toLowerCase(Locale.ROOT);
    }
}
