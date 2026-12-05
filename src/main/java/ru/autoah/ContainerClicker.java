package ru.autoah;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;

import java.lang.reflect.Method;

/**
 * Клик по слоту контейнера. Метод ищется по сигнатуре (int,int,int,ClickType,Player),
 * поэтому не зависит от того, как он назван в конкретной версии.
 */
public final class ContainerClicker {
    private static Method method;
    private static boolean searched;

    private ContainerClicker() {}

    public static boolean click(Minecraft mc, int containerId, int slot, int button, ClickType type, Player player) {
        try {
            if (!searched) {
                searched = true;
                for (Method m : MultiPlayerGameMode.class.getMethods()) {
                    Class<?>[] t = m.getParameterTypes();
                    if (t.length == 5 && t[0] == int.class && t[1] == int.class && t[2] == int.class
                            && t[3] == ClickType.class && t[4] == Player.class) {
                        method = m;
                        break;
                    }
                }
            }
            if (method == null || mc.gameMode == null) return false;
            method.invoke(mc.gameMode, containerId, slot, button, type, player);
            return true;
        } catch (Exception e) {
            System.err.println("[AutoAH] click failed: " + e);
            return false;
        }
    }
}
