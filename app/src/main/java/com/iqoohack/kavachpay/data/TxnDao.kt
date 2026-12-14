package com.iqoohack.kavachpay.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TxnDao {
    @Insert
    suspend fun insert(txn: TxnEntity)

    @Query("SELECT * FROM transactions ORDER BY timestampMs DESC LIMIT 50")
    fun observeRecent(): Flow<List<TxnEntity>>

    @Query("SELECT * FROM transactions ORDER BY timestampMs DESC LIMIT 100")
    suspend fun getRecentSnapshot(): List<TxnEntity>

    @Query("SELECT COUNT(*) FROM transactions WHERE payeeVpa = :vpa")
    suspend fun countForPayee(vpa: String): Int

    @Query("SELECT COUNT(*) FROM transactions WHERE timestampMs >= :sinceMs")
    suspend fun countSince(sinceMs: Long): Int
}
