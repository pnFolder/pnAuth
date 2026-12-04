package ru.privatenull.pnauth.hub.client.wire;

import java.util.List;

/** Ответ Hub о найденных аккаунтах: без паролей и секретов. */
public class HubAccounts {
    public List<Account> accounts;

    public static class Account {
        public String uniqueId;
        public String username;
        public String realName;
        public long registeredAt;
        public Long lastLoginAt;
        public boolean premium;
        public String registeredIp;
        public String lastIp;
        public boolean totpEnabled;
        public String dialogPreference;
    }
}
