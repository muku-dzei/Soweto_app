package com.example.sowetomarketplace.data.local;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "activity_events")
public class ActivityEventEntity {
    @PrimaryKey @NonNull public String eventId;
    public String actorAccountId;
    public String action;
    public long createdAt;
    public ActivityEventEntity(@NonNull String eventId, String actorAccountId, String action, long createdAt) {
        this.eventId = eventId; this.actorAccountId = actorAccountId; this.action = action; this.createdAt = createdAt;
    }
}
