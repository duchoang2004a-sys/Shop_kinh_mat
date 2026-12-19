package com.eyestore.data.local;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface FavoriteDao {
    @Query("SELECT * FROM favorite_products WHERE userId = :userId AND syncState != 'PENDING_REMOVE' ORDER BY updatedAtEpochMs DESC")
    List<FavoriteEntity> getActiveFavoritesForUser(String userId);

    @Query("SELECT * FROM favorite_products WHERE userId = :userId AND syncState != 'SYNCED'")
    List<FavoriteEntity> getPendingSyncForUser(String userId);

    @Query("SELECT EXISTS(SELECT 1 FROM favorite_products WHERE userId = :userId AND productId = :productId AND syncState != 'PENDING_REMOVE')")
    boolean isFavorite(String userId, String productId);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(FavoriteEntity entity);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsertAll(List<FavoriteEntity> entities);

    @Query("DELETE FROM favorite_products WHERE userId = :userId AND productId = :productId")
    void deleteByUserAndProduct(String userId, String productId);

    @Query("DELETE FROM favorite_products WHERE userId = :userId AND syncState = 'SYNCED'")
    void clearSyncedForUser(String userId);
}
