package ru.privatenull.pnauth.scout;

import java.util.List;
import java.util.Locale;

/** Что Следопыт ищет в чужой базе и как это обычно называют. Слова — без регистра, пробелов и знаков. */
public enum ScoutRole {
    NAME("username", "nickname", "lastnickname", "lastname", "playername", "player", "nick", "name", "login", "realname",
        "lowercasenickname", "key", "file"),
    UUID("uuid", "uniqueid", "id", "playeruuid", "playerid", "mojanguuid"),
    PASSWORD("password", "hashedpassword", "passwordhash", "passhash", "pass", "pwd", "hash"),
    SALT("salt", "passwordsalt", "passsalt"),
    LAST_IP("lastip", "lastaddress", "ip", "loginip", "address", "lastloginip"),
    REGISTERED_IP("regip", "registrationip", "registeredip", "firstip", "firstaddress", "ip", "regaddress"),
    REGISTERED_AT("regdate", "registrationdate", "registeredat", "firstseen", "joined", "creationdate", "createdat",
        "firstjoin"),
    LAST_LOGIN("lastlogin", "lastloginat", "lastseen", "logindate", "lastauthentication", "lastsessionstart", "lastjoin"),
    PREMIUM("premium", "premiumuuid", "premiumid", "ispremium", "online", "onlineuuid");

    private final List<String> words;

    ScoutRole(String... words) {
        this.words = List.of(words);
    }

    public List<String> words() {
        return words;
    }

    /** Как роль пишут в командах: {@code last-ip}. */
    public String key() {
        return name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    public static ScoutRole parse(String key) {
        return valueOf(key.trim().toUpperCase(Locale.ROOT).replace('-', '_'));
    }
}
