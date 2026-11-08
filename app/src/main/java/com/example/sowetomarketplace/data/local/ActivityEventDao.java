package com.example.sowetomarketplace.data.local;

import androidx.lifecycle.LiveData;
import androidx.room.*;
import java.util.List;

@Dao public interface ActivityEventDao {
    @Query("SELECT * FROM activity_events ORDER BY createdAt DESC LIMIT 100") LiveData<List<ActivityEventEntity>> recent();
    @Query("SELECT * FROM activity_events ORDER BY createdAt DESC") List<ActivityEventEntity> allSync();
    @Insert(onConflict = OnConflictStrategy.REPLACE) void insert(ActivityEventEntity event);
    @Insert(onConflict = OnConflictStrategy.REPLACE) void upsert(ActivityEventEntity event);
    @Query("DELETE FROM activity_events") void clearAll();
}
