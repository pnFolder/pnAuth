package ru.privatenull.pnauth.hub.client.wire;

import java.util.LinkedHashMap;
import java.util.Map;

/** Настройки одного прокси из Hub: путь файла → содержимое. */
public class HubConfigBundle {
    public String version = "";
    public Map<String, String> files = new LinkedHashMap<>();
    /** Непусто: в Hub ошибка в файле, прокси остаётся на прежней копии. */
    public String error = "";
}
