package ru.privatenull.pnauth.limbo;

import org.pnfolder.pnlibrary.api.chat.style.ChatTone;
import org.pnfolder.pnlibrary.api.logging.LogLevel;
import org.pnfolder.pnlibrary.api.plugin.metadata.PluginMessages;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Что не скачалось при запуске: карточка в консоли, команда {@code /pnauth downloads} и текст игроку. */
public final class LimboDownloads {
    private static final String PROXY = "config.yml → network.proxy.address: socks5://логин:пароль@хост:порт";
    private static final String MANUAL = "и поставьте limbo.auto-download: false";
    private static final String WITHOUT = "limbo.enabled: false и свой сервер в config.yml → servers.auth";

    private static volatile LimboDownloadException failure;

    private LimboDownloads() {
    }

    public static void clear() {
        failure = null;
    }

    public static void failed(LimboDownloadException value) {
        failure = value;
    }

    public static Optional<LimboDownloadException> failure() {
        return Optional.ofNullable(failure);
    }

    /** Ошибка загрузки где-то в цепочке причин. */
    public static Optional<LimboDownloadException> find(Throwable error) {
        for (Throwable current = error; current != null; current = current.getCause()) {
            if (current instanceof LimboDownloadException download) {
                return Optional.of(download);
            }
        }
        return Optional.empty();
    }

    /** Показывает карточку, если лобби не запустилось из-за загрузки; иначе молчит. */
    public static boolean showNotice(PluginMessages messages) {
        LimboDownloadException current = failure;
        if (current == null) {
            return false;
        }
        messages.card(ChatTone.FAILURE, "ВИРТУАЛЬНОЕ ЛОББИ НЕ ЗАПУЩЕНО")
            .solid()
            .owner("x.x", "не удалось скачать файл, игроки пока не войдут")
            .blank()
            .section("1. Качать через прокси", List.of(PROXY, "затем /pnauth reload"))
            .blank()
            .section("2. Скачать самому", List.of("Ссылка: " + current.url(), "Куда: " + path(current.target()), MANUAL))
            .blank()
            .section("3. Без виртуального лобби", List.of(WITHOUT))
            .blank()
            .status("Плагин продолжает работу")
            .record(LogLevel.WARNING, current.getMessage())
            .send();
        return true;
    }

    /** Строки ответа команды. */
    public static List<String> report() {
        LimboDownloadException current = failure;
        if (current == null) {
            return List.of("<color:#A7F3D0>✔ Всё нужное скачано.</color>");
        }
        List<String> lines = new ArrayList<>();
        lines.add("<color:#FF8A8A>✖ Не скачано:</color> <color:#FFFFFF>" + current.target().getFileName() + "</color>"
            + (Files.exists(current.target()) ? " <color:#FFC27A>(файл уже на месте: /pnauth reload)</color>" : ""));
        lines.add("<color:#FFC27A>1.</color> " + PROXY);
        lines.add("<color:#FFC27A>2.</color> Скачать: <click:open_url:'" + current.url()
            + "'><underlined>ссылка</underlined></click>, положить в " + path(current.target()) + " " + MANUAL);
        lines.add("<color:#FFC27A>3.</color> " + WITHOUT);
        return lines;
    }

    private static String path(Path target) {
        return target.toString().replace('\\', '/');
    }
}
