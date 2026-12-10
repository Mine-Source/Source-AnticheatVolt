package com.sourcevolt.anticheatvolt.common.commands;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class ReportCommandTest {

    @AfterEach
    void clearPendingReports() {
        synchronized (ReportCommand.REPORT_LAST) {
            ReportCommand.REPORT_LAST.clear();
        }
    }

    @Test
    void keepsOnlyTheNewestPendingNotifications() {
        for (int i = 0; i < ReportCommand.MAX_PENDING_REPORTS + 2; i++) {
            ReportCommand.enqueuePendingReport("report-" + i);
        }

        assertEquals(ReportCommand.MAX_PENDING_REPORTS, ReportCommand.REPORT_LAST.size());
        assertEquals("report-2", ReportCommand.REPORT_LAST.get(0));
        assertEquals("report-" + (ReportCommand.MAX_PENDING_REPORTS + 1),
                ReportCommand.REPORT_LAST.get(ReportCommand.REPORT_LAST.size() - 1));
    }
}
