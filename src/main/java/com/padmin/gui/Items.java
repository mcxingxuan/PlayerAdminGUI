package com.padmin.gui;

import com.padmin.util.Text;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.List;

/** GUI 物品构造工具（使用 Spigot 通用 API） */
public final class Items {

    private Items() {
    }

    public static ItemStack make(Material material, String name, List<String> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(Text.color(name));
            if (lore != null && !lore.isEmpty()) {
                List<String> colored = new ArrayList<>(lore.size());
                for (String line : lore) {
                    colored.add(Text.color(line));
                }
                meta.setLore(colored);
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    public static ItemStack make(Material material, String name, String... lore) {
        return make(material, name, List.of(lore));
    }

    public static ItemStack head(OfflinePlayer player, String name, List<String> lore) {
        ItemStack item = make(Material.PLAYER_HEAD, name, lore);
        if (player == null) {
            return item;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta instanceof SkullMeta skull) {
            try {
                skull.setOwningPlayer(player);
                item.setItemMeta(skull);
            } catch (Throwable ignored) {
            }
        }
        return item;
    }
}
