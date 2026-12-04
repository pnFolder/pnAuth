package ru.privatenull.pnauth.config.files;

import org.pnfolder.pnlibrary.api.config.ConfigComment;
import org.pnfolder.pnlibrary.api.config.ConfigSecret;

import java.time.Duration;
import java.util.List;

/** Файл {@code messengers.yml}: привязка аккаунта к Telegram, VK и Discord и боты. */
@ConfigComment({
    "pnAuth: привязка к мессенджерам и боты.",
    "Игрок пишет /link и привязывает аккаунт; дальше вход подтверждается в боте.",
    "На сети из нескольких прокси включайте ботов только на одном. Тексты ботов — в texts/telegram.yml, vk.yml, discord.yml.",
})
public class MessengersFile {
    @ConfigComment("Привязка в игре.")
    public Link link = new Link();

    @ConfigComment("Telegram: токен выдаёт @BotFather (/newbot).")
    public Bot telegram = new Bot("https://api.telegram.org");

    @ConfigComment({
        "VK: ключ сообщества (Управление → Работа с API → Ключи доступа, права «сообщения» и «управление сообществом»).",
        "В «Сообщениях» включите сообщения и «Возможности ботов». Long Poll бот включит сам.",
    })
    public Vk vk = new Vk();

    @ConfigComment({
        "Discord: discord.com/developers → Bot → Reset Token. Пригласите бота на свой Discord-сервер:",
        "писать боту в личку могут только те, кто с ним на одном сервере.",
    })
    public Bot discord = new Bot("https://discord.com/api/v10");

    @ConfigComment({
        "Карточка аккаунта с кнопками прямо внутри сообщения Telegram (HTML-виджет). Домен не нужен.",
        "Старые приложения Telegram вместо неё покажут подпись и кнопки под сообщением.",
    })
    public boolean telegramWidget = true;

    @ConfigComment("Карточки аккаунта таблицей (Rich Messages). false или отказ Telegram — обычный текст.")
    public boolean telegramRich = true;

    @ConfigComment("Мини-приложение Telegram: те же действия, что у кнопок, и админ-панель, на одной странице.")
    public MiniApp telegramMiniApp = new MiniApp();

    @ConfigComment({
        "Картинки над сообщениями Telegram-бота. Свои — в папке banners/ (png или jpg 1280×640 с тем же именем):",
        "welcome, link, linked, account, login, denied, password, warning, admin. Замена применяется сразу.",
    })
    public Banners banners = new Banners();

    @ConfigComment("Защита, которой игрок управляет из бота.")
    public Protection protection = new Protection();

    public static class Protection {
        @ConfigComment("Кнопка «Заморозить»: никто не войдёт в аккаунт, даже с паролем, пока владелец не разморозит.")
        public boolean freeze = true;

        @ConfigComment("Писать о входе с нового IP, если вход не подтверждается в боте.")
        public boolean newPlaceNotice = true;

        @ConfigComment("На сколько запоминать место: с этого IP вход не нужно подтверждать. 0s — не предлагать.")
        public Duration rememberPlace = Duration.ofDays(30);

        @ConfigComment("Сколько под подтверждённым входом работает кнопка «Запомнить место». 0s — не показывать.")
        public Duration rememberButton = Duration.ofHours(1);

        @ConfigComment("Сколько помнить IP, чтобы не считать его новым.")
        public Duration knownPlace = Duration.ofDays(180);
    }

    public static class Banners {
        @ConfigComment("Показывать картинки.")
        public boolean enabled = true;

        @ConfigComment("Какие картинки не показывать, например [admin, password].")
        public List<String> off = List.of();
    }

    public static class Link {
        @ConfigComment("Напомнить после входа, что аккаунт не привязан. Только если включён хоть один бот.")
        public boolean remind = true;

        @ConfigComment("Через сколько после входа напомнить.")
        public Duration remindAfter = Duration.ofSeconds(3);

        @ConfigComment({
            "Серверы, куда пускают только с привязкой. Не пишите сюда серверы из servers.yml,",
            "только те, куда игроков отправляют другие плагины.",
        })
        public List<String> requiredOnServers = List.of();

        @ConfigComment("Право пускать туда без привязки. Пусто — такого права нет.")
        public String bypassPermission = "pnauth.bypass.require-link";

        @ConfigComment({
            "Где игрок может отвязать каждый мессенджер: game — командой /link remove, bot — кнопкой в самом боте.",
            "[] — нигде, только администратор: /pnauth unlink <ник> <мессенджер>.",
        })
        public Unlink unlink = new Unlink();

        @ConfigComment({
            "Право, без которого нельзя отвязать в игре. {service} — telegram, vk или discord:",
            "pnauth.unlink.{service}. Пусто — право не нужно.",
        })
        public String unlinkPermission = "";

        @ConfigComment("Фигура слева от карточек привязки, как при входе (какая — interface.steps.figure). false — без неё.")
        public boolean figure = true;
    }

    public static class Unlink {
        public List<String> telegram = List.of("game", "bot");

        public List<String> vk = List.of("game", "bot");

        public List<String> discord = List.of("game", "bot");
    }

    public static class Admins {
        public List<String> owners = List.of();

        public List<String> superAdmins = List.of();

        public List<String> admins = List.of();
    }

    public static class MiniApp {
        public boolean enabled = false;

        @ConfigComment("Публичный адрес с HTTPS, по которому Telegram откроет приложение, например https://auth.example.com/")
        public String publicUrl = "";

        @ConfigComment("Где слушать самому. HTTPS делает ваш обратный прокси или туннель перед этим адресом.")
        public String host = "127.0.0.1";

        public int port = 8790;
    }

    public static class Bot {
        public boolean enabled = false;

        @ConfigSecret
        public String token = "";

        @ConfigComment("Адрес API. Меняйте только для своего зеркала или прокси.")
        public String apiUrl = "";

        @ConfigComment("Сколько игровых аккаунтов можно привязать к одному чату.")
        public int maxAccounts = 10;

        @ConfigComment("Сколько действует код из /link.")
        public Duration codeLifetime = Duration.ofMinutes(5);

        @ConfigComment("Сколько ждать подтверждения входа в боте.")
        public Duration loginTimeout = Duration.ofMinutes(2);

        @ConfigComment({
            "Администраторы бота: ID пользователей (узнать: /id боту). Снять их из бота нельзя; остальных они выдают сами.",
            "admins — найти игрока и кикнуть; super-admins — ещё пароль, отвязка и выдача admins; owners — ещё super-admins.",
        })
        public Admins admins = new Admins();

        public Bot() {
        }

        public Bot(String apiUrl) {
            this.apiUrl = apiUrl;
        }
    }

    public static class Vk extends Bot {
        @ConfigComment("ID сообщества. 0 — бот узнает сам по ключу.")
        public long groupId = 0;

        @ConfigComment("Версия VK API.")
        public String apiVersion = "5.199";

        public Vk() {
            super("https://api.vk.com/method");
        }
    }
}
