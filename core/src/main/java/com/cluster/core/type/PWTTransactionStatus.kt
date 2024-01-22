package com.cluster.core.type


enum class PWTTransactionStatus(
    val code: Int,
    var label: String
) {
    Pending(1, "Pending"),
    Failed(2, "Failed"),
    Successful(3, "Successful"),
    Cancelled(4, "Cancelled"),
    PendingSweeping(5, "Pending Sweeping");
    companion object {
        fun find(index: Int): PWTTransactionStatus {
            return PWTTransactionStatus.values().find { it.code == index }
                ?: throw IndexOutOfBoundsException("No PWT status type exists for code $index")
        }
    }
}