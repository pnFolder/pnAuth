package ru.privatenull.pnauth.hub.client.wire;

public class HubAdmissionResult {
    public boolean allowed;
    public boolean premium;
    public String reason = "POLICY_DENIED";
    public java.util.List<String> accounts;
    public long waitSeconds;
}
