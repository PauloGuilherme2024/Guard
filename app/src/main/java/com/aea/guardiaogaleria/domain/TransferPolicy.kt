package com.aea.guardiaogaleria.domain

import com.aea.guardiaogaleria.data.SafetyLevel

/** Pure safety gate used immediately before the original can be removed after a verified copy. */
object TransferPolicy {
    fun canMove(
        safetyLevel: SafetyLevel,
        sourceSize: Long,
        destinationSize: Long,
        sourceHash: String,
        destinationHash: String
    ): Boolean = safetyLevel != SafetyLevel.PROTEGIDO &&
        sourceSize >= 0 && sourceSize == destinationSize &&
        sourceHash.isNotBlank() && sourceHash == destinationHash

    fun canRecover(
        sourceSize: Long,
        destinationSize: Long,
        sourceHash: String,
        destinationHash: String
    ): Boolean = sourceSize >= 0 && sourceSize == destinationSize &&
        sourceHash.isNotBlank() && sourceHash == destinationHash
}

