package ru.privatenull.pnauth.ui;

import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.pnfolder.pnlibrary.api.audience.OnlinePlayer;
import ru.privatenull.pnauth.security.ClickCaptchaService;
import java.util.concurrent.ThreadLocalRandom;

/** Капча строками чата. */
final class CaptchaArt {
    private CaptchaArt() {
    }

    /**
     * Рисует капчу строками чата. Шрифт Minecraft не моноширинный, поэтому каждый знак
     * дополняется пробелами (4 пикселя, жирный — 5) до клетки в 10 пикселей, иначе рисунок разъезжается.
     */
    static void draw(OnlinePlayer player, ClickCaptchaService.Challenge challenge) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        NamedTextColor[] colors = {NamedTextColor.RED, NamedTextColor.GOLD, NamedTextColor.YELLOW,
            NamedTextColor.GREEN, NamedTextColor.AQUA, NamedTextColor.LIGHT_PURPLE, NamedTextColor.WHITE};
        NamedTextColor color = colors[random.nextInt(colors.length)];
        boolean blocks = "blocks".equals(challenge.style());
        String indent = " ".repeat(6 + random.nextInt(4));
        // Рисунок всегда занимает шесть строк: с рамкой это ровно столько, сколько видно в закрытом чате.
        int spare = Math.max(0, 6 - challenge.art().size());
        for (int i = 0; i < spare / 2; i++) {
            player.sendMessage(Component.empty());
        }
        for (String row : challenge.art()) {
            Component line = Component.text(indent);
            for (char symbol : row.toCharArray()) {
                if (blocks) {
                    line = line.append(Component.text("█", symbol == ' ' ? NamedTextColor.BLACK : color));
                    continue;
                }
                if (symbol == ' ') {
                    line = line.append(gap(10));
                    continue;
                }
                int width = switch (symbol) {
                    case '|', '.', ',' -> 2;
                    case '(', ')' -> 5;
                    default -> 6;
                };
                boolean noise = symbol == '.' || symbol == ',';
                line = line.append(Component.text(String.valueOf(symbol), noise ? NamedTextColor.DARK_GRAY : color))
                    .append(gap(10 - width));
            }
            player.sendMessage(line);
        }
        for (int i = 0; i < spare - spare / 2; i++) {
            player.sendMessage(Component.empty());
        }
    }

    private static Component gap(int pixels) {
        return switch (pixels) {
            case 4 -> Component.text(" ");
            case 5 -> Component.text(" ").decorate(TextDecoration.BOLD);
            case 8 -> Component.text("  ");
            default -> Component.text("  ").decorate(TextDecoration.BOLD);
        };
    }
}
