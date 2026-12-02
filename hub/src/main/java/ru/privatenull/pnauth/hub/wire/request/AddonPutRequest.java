package ru.privatenull.pnauth.hub.wire.request;

public class AddonPutRequest {
    public String namespace = "";
    public String owner = "";
    public String key = "";
    public String value;
    public Long ttlMillis;
}
