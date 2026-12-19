package com.eyestore.data.local;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface CompareDao {
    @Query("SELECT * FROM compare_products ORDER BY addedAtEpochMs ASC")
    List<CompareEntity> getAllCompareItems();

    @Query("SELECT COUNT(*) FROM compare_products")
    int countItems();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(CompareEntity entity);

    @Query("DELETE FROM compare_products WHERE productId = :productId")
    void deleteByProductId(String productId);

    @Query("DELETE FROM compare_products")
    void clearAll();
}
