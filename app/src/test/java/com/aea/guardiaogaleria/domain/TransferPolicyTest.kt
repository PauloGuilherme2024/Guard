package com.aea.guardiaogaleria.domain

import com.aea.guardiaogaleria.data.SafetyLevel
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransferPolicyTest {
    @Test fun protectedFilesNeverPassMoveGate() {
        assertFalse(TransferPolicy.canMove(SafetyLevel.PROTEGIDO, 10, 10, "abc", "abc"))
    }

    @Test fun mismatchedCopyNeverPassesMoveGate() {
        assertFalse(TransferPolicy.canMove(SafetyLevel.CANDIDATO, 10, 9, "abc", "abc"))
        assertFalse(TransferPolicy.canMove(SafetyLevel.CANDIDATO, 10, 10, "abc", "def"))
    }

    @Test fun verifiedCandidatePassesMoveGate() {
        assertTrue(TransferPolicy.canMove(SafetyLevel.CANDIDATO, 10, 10, "abc", "abc"))
    }

    @Test fun recoveryAlsoRequiresExactIntegrity() {
        assertTrue(TransferPolicy.canRecover(42, 42, "sha", "sha"))
        assertFalse(TransferPolicy.canRecover(42, 42, "sha", "other"))
    }
}

