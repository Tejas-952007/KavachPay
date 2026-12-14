package com.iqoohack.kavachpay.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "transactions")
data class TxnEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val payeeVpa: String,
    val payeeName: String,
    val amount: Double,
    val timestampMs: Long
)
