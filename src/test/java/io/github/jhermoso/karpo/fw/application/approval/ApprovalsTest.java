package io.github.jhermoso.karpo.fw.application.approval;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.application.authz.Permission;
import io.github.jhermoso.karpo.fw.domain.approval.Action;
import org.junit.jupiter.api.Test;

class ApprovalsTest {

    @Test
    void approvePermission() {
        assertEquals(new Permission("Purchases.Supplier.ApproveBlock"),
                Approvals.approvePermission(Action.parse("purchases.supplier.block")));
        Permission p = Approvals.approvePermission(Action.parse("sales.credit_limit.raise"));
        assertEquals(new Permission("Sales.CreditLimit.ApproveRaise"), p);
        assertTrue(p.wellFormed());
    }

    @Test
    void approvePermissionOfAMalformedActionIsNeverWellFormed() {
        Permission p = Approvals.approvePermission(new Action("not-an-action"));
        assertEquals(new Permission("..Approve"), p);
        assertFalse(p.wellFormed());
    }

    @Test
    void pascalSkipsEmptyParts() {
        assertEquals("ABC", Approvals.pascal("_a__b_c_"));
        assertEquals("", Approvals.pascal(""));
    }

    @Test
    void pendingKeyField() {
        assertEquals("pending_key", Approvals.PENDING_KEY_FIELD.name());
    }
}
