package com.github.accessreport;

import com.github.accessreport.model.Models.*;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ModelsTest {

    @Test
    void permissionsHighestRole_returnsAdmin() {
        var p = new Permissions(true, true, true, true, true);
        assertEquals("admin", p.highestRole());
    }

    @Test
    void permissionsHighestRole_returnsWrite() {
        var p = new Permissions(false, false, true, false, true);
        assertEquals("write", p.highestRole());
    }

    @Test
    void permissionsHighestRole_returnsRead() {
        var p = new Permissions(false, false, false, false, true);
        assertEquals("read", p.highestRole());
    }

    @Test
    void permissionsHighestRole_returnsTriage() {
        var p = new Permissions(false, false, false, true, true);
        assertEquals("triage", p.highestRole());
    }

    @Test
    void permissionsHighestRole_returnsMaintain() {
        var p = new Permissions(false, true, true, true, true);
        assertEquals("maintain", p.highestRole());
    }

    @Test
    void reportSummary_holdsValues() {
        var summary = new ReportSummary(50, 10, 200);
        assertEquals(50, summary.totalUsers());
        assertEquals(10, summary.totalRepositories());
        assertEquals(200, summary.totalAccessEntries());
    }
}
