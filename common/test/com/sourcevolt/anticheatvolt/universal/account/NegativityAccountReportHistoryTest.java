package com.sourcevolt.anticheatvolt.universal.account;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.sourcevolt.anticheatvolt.universal.report.Report;

class NegativityAccountReportHistoryTest {

    @Test
    void retainsOnlyTheNewestReports() {
        List<Report> history = new ArrayList<>();
        for (int i = 0; i < NegativityAccount.MAX_STORED_REPORTS; i++) {
            history.add(new Report("reason-" + i, UUID.randomUUID()));
        }

        NegativityAccount.addReportToHistory(history,
                new Report("reason-" + NegativityAccount.MAX_STORED_REPORTS, UUID.randomUUID()));
        NegativityAccount.addReportToHistory(history,
                new Report("reason-" + (NegativityAccount.MAX_STORED_REPORTS + 1), UUID.randomUUID()));

        assertEquals(NegativityAccount.MAX_STORED_REPORTS, history.size());
        assertEquals("reason-2", history.get(0).getReason());
        assertEquals("reason-" + (NegativityAccount.MAX_STORED_REPORTS + 1),
                history.get(history.size() - 1).getReason());
    }
}
