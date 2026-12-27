package com.forn.cards.data;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import java.util.List;

@Dao
public interface CardDao {
    @Insert long insert(CardRecord card);
    @Query("SELECT * FROM cards ORDER BY ownerName COLLATE NOCASE") List<CardRecord> getAll();
    @Query("SELECT * FROM cards WHERE id = :id LIMIT 1") CardRecord getById(long id);
    @androidx.room.Update void update(CardRecord card);
    @Query("DELETE FROM cards WHERE id = :id") void deleteById(long id);
    @Query("SELECT COUNT(*) FROM cards") int count();
    @Query("DELETE FROM cards") void deleteAll();
}
