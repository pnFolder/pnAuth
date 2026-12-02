package ru.privatenull.pnauth.hub.client.wire;

import java.util.Collections;
import java.util.List;

public class HubEventBatch {
    public List<HubEventWire> events = Collections.emptyList();
    public long lastSequence;
}
