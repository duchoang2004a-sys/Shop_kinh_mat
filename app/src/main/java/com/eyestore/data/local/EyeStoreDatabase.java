package com.eyestore.data.local;

import android.content.Context;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

@Database(
        entities = {CachedProductEntity.class, FavoriteEntity.class, CompareEntity.class},
        version = 2,
        exportSchema = false
)
public abstract class EyeStoreDatabase extends RoomDatabase {
    private static volatile EyeStoreDatabase instance;

    public abstract CachedProductDao cachedProductDao();
    public abstract FavoriteDao favoriteDao();
    public abstract CompareDao compareDao();

    public static EyeStoreDatabase getInstance(Context context) {
        if (instance == null) {
            synchronized (EyeStoreDatabase.class) {
                if (instance == null) {
                    instance = Room.databaseBuilder(
                                    context.getApplicationContext(),
                                    EyeStoreDatabase.class,
                                    "eyestore_local.db")
                            .fallbackToDestructiveMigration()
                            .build();
                }
            }
        }
        return instance;
    }
}
