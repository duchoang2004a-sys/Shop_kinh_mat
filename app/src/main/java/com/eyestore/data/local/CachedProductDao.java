package com.eyestore.data.local;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import java.util.List;

@Dao
public interface CachedProductDao {
    @Query("SELECT * FROM cached_products ORDER BY cachedAtEpochMs DESC")
    List<CachedProductEntity> getAllCached();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsertAll(List<CachedProductEntity> products);

    @Query("DELETE FROM cached_products")
    void clear();
}
