package com.sourcevolt.anticheatvolt.universal.account;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.sourcevolt.anticheatvolt.universal.report.Report;

class NegativityAccountReportHistoryTest {

    @Test
    void retainsOnlyTheNewestReports() {
        NegativityAccount account = new NegativityAccount(UUID.randomUUID());

        for (int i = 0; i < NegativityAccount.MAX_STORED_REPORTS + 2; i++) {
            account.addReport(new Report("reason-" + i, UUID.randomUUID()));
        }

        assertEquals(NegativityAccount.MAX_STORED_REPORTS, account.getReports().size());
        assertEquals("reason-2", account.getReports().get(0).getReason());
        assertEquals("reason-" + (NegativityAccount.MAX_STORED_REPORTS + 1),
                account.getReports().get(account.getReports().size() - 1).getReason());
    }
}
