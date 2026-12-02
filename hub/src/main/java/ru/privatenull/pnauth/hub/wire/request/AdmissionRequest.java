package ru.privatenull.pnauth.hub.wire.request;

public class AdmissionRequest extends UsernameRequest {
    public String ip = "";
    public int onlineAccounts = 0;
    public int maxOnline = 10;
    public int maxRegistered = 10;
    public boolean excluded = false;
}
