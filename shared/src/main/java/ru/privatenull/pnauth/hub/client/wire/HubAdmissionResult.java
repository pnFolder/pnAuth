package ru.privatenull.pnauth.hub.client.wire;

import java.util.List;

public class HubAdmissionResult {
    public boolean allowed;
    public boolean premium;
    public String reason = "POLICY_DENIED";
    public List<String> accounts;
    public long waitSeconds;
}
