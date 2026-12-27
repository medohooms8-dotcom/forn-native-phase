package com.forn.cards.data;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import java.util.List;

@Dao
public interface OperationDao {
    @Insert long insert(BreadOperation operation);
    @Query("SELECT * FROM operations ORDER BY timestamp DESC LIMIT 100") List<BreadOperation> recent();
    @Query("SELECT COALESCE(SUM(quantity),0) FROM operations WHERE timestamp >= :start AND timestamp < :end") int totalBetween(long start, long end);
    @Query("SELECT COALESCE(SUM(quantity),0) FROM operations WHERE cardId = :cardId AND timestamp >= :start AND timestamp < :end") int cardTotalBetween(long cardId, long start, long end);
    @Query("SELECT * FROM operations ORDER BY timestamp ASC") List<BreadOperation> all();
    @Query("DELETE FROM operations") void deleteAll();
}
