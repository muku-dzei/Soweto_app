package com.example.sowetomarketplace.data.local;

import androidx.annotation.NonNull;
import androidx.room.*;

@Entity(tableName = "categories", indices = {@Index(value = {"name"}, unique = true)})
public class CategoryEntity {
    @PrimaryKey @NonNull public String categoryId;
    @ColumnInfo(collate = ColumnInfo.NOCASE) @NonNull public String name;
    public CategoryEntity(@NonNull String categoryId, @NonNull String name) { this.categoryId = categoryId; this.name = name; }
}
