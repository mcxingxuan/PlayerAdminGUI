package com.padmin.input;

import com.padmin.PlayerAdminPlugin;
import com.padmin.util.Sched;
import com.padmin.util.Text;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/** 让玩家在聊天栏里临时输入内容（封禁原因、时长、搜索名字、备注） */
public class ChatInput implements Listener {

    private final PlayerAdminPlugin plugin;
    private final Map<UUID, Consumer<String>> pending = new ConcurrentHashMap<>();

    public ChatInput(PlayerAdminPlugin plugin) {
        this.plugin = plugin;
    }

    public void request(Player player, String prompt, Consumer<String> callback) {
        pending.put(player.getUniqueId(), callback);
        player.closeInventory();
        player.sendMessage(Text.c(plugin.getSettings().prefix + prompt));
        player.sendMessage(Text.c("&7（输入 &fcancel &7可取消）"));
    }

    public boolean has(UUID uuid) {
        return pending.containsKey(uuid);
    }

    public void cancel(UUID uuid) {
        pending.remove(uuid);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        Consumer<String> callback = pending.remove(player.getUniqueId());
        if (callback == null) {
            return;
        }
        event.setCancelled(true);
        String text = event.getMessage() == null ? "" : event.getMessage().trim();
        Sched.player(player, () -> {
            if ("cancel".equalsIgnoreCase(text)) {
                player.sendMessage(Text.c(plugin.getSettings().prefix + "&7已取消输入"));
                return;
            }
            callback.accept(text);
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        pending.remove(event.getPlayer().getUniqueId());
    }
}
