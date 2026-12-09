package com.sourcevolt.anticheatvolt.spigot;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

import org.bukkit.entity.Player;

import com.sourcevolt.anticheatvolt.spigot.utils.Utils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

public class ClickableText {

    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacySection();
    private final List<MessageComponent> component = new ArrayList<>();

    public ClickableText addMessage(MessageComponent... comp) {
        for (MessageComponent value : comp) {
            component.add(value);
        }
        return this;
    }

    public ClickableText addRunnableHoverEvent(String text, String hover, String cmd) {
        component.add(new MessageComponent(text, hover, Action.SHOW_TEXT, cmd, Action.RUN_COMMAND));
        return this;
    }

    public void sendToPlayer(Player player) {
        for (MessageComponent value : component) {
            value.send(player);
        }
    }

    public void sendToAllPlayers() {
        for (Player player : Utils.getOnlinePlayers()) {
            sendToPlayer(player);
        }
    }

    static class MessageComponent {

        private final Action action;
        private final Action secondAction;
        private final String data;
        private final String secondData;
        private final String text;

        public MessageComponent(String text, String data, Action action) {
            this(text, data, action, null, null);
        }

        public MessageComponent(String text, String data, Action action, String secondData, Action secondAction) {
            this.text = text;
            this.data = data;
            this.action = action;
            this.secondData = secondData;
            this.secondAction = secondAction;
        }

        public void send(Player player) {
            Component message = LEGACY.deserialize(text == null ? "" : text);
            if (action == Action.SHOW_TEXT) {
                message = message.hoverEvent(HoverEvent.showText(LEGACY.deserialize(data == null ? "" : data)));
            } else {
                message = applyClick(message, action, data);
            }
            if (secondAction != null) {
                message = applyClick(message, secondAction, secondData);
            }
            player.sendMessage(message);
        }

        private Component applyClick(Component message, Action action, String value) {
            if (value == null) {
                return message;
            }
            switch (action) {
                case SUGGEST_COMMAND:
                    return message.clickEvent(ClickEvent.suggestCommand(value));
                case OPEN_URL:
                    try {
                        return message.clickEvent(ClickEvent.openUrl(URI.create(value)));
                    } catch (IllegalArgumentException ignored) {
                        return message;
                    }
                case RUN_COMMAND:
                    return message.clickEvent(ClickEvent.runCommand(value));
                case CHANGE_PAGE:
                    try {
                        return message.clickEvent(ClickEvent.changePage(Integer.parseInt(value)));
                    } catch (NumberFormatException ignored) {
                        return message;
                    }
                default:
                    return message;
            }
        }
    }

    public enum Action {
        SHOW_TEXT, SHOW_ENTITY, SHOW_ACHIEVEMENT, SHOW_ITEM,
        OPEN_URL, OPEN_FILE, RUN_COMMAND, SUGGEST_COMMAND, CHANGE_PAGE, TWITCH_USER_INFO
    }
}
