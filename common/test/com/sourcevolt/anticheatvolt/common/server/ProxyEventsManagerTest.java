package com.sourcevolt.anticheatvolt.common.server;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.sourcevolt.anticheatvolt.universal.pluginMessages.ReportMessage;

class ProxyEventsManagerTest {

    @AfterEach
    void clearPendingReports() {
        synchronized (ProxyEventsManager.REPORTS) {
            ProxyEventsManager.REPORTS.clear();
        }
    }

    @Test
    void keepsOnlyTheNewestReportsWhenThePendingQueueIsFull() {
        for (int i = 0; i < ProxyEventsManager.MAX_PENDING_REPORTS + 2; i++) {
            ProxyEventsManager.enqueuePendingReport(new ReportMessage("target", "reason-" + i, "reporter"));
        }

        assertEquals(ProxyEventsManager.MAX_PENDING_REPORTS, ProxyEventsManager.REPORTS.size());
        assertEquals("reason-2", ProxyEventsManager.REPORTS.get(0).getReason());
        assertEquals("reason-" + (ProxyEventsManager.MAX_PENDING_REPORTS + 1),
                ProxyEventsManager.REPORTS.get(ProxyEventsManager.REPORTS.size() - 1).getReason());
    }
}
