package ru.privatenull.pnauth.hub.client.wire;

public class HubCredentialResult {
    public String status = "";
    public String uniqueId;
    public String username;
    public boolean premium;
    public boolean totpEnabled;
    public String lastIp;
    public Long sessionAge;
}
