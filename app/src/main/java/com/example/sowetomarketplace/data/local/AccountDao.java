package com.example.sowetomarketplace.data.local;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

@Dao
public interface AccountDao {
    @Insert(onConflict = OnConflictStrategy.ABORT) void insert(AccountEntity account);
    @Query("SELECT * FROM accounts WHERE normalizedEmail = :email LIMIT 1") AccountEntity byEmail(String email);
    @Query("SELECT * FROM accounts WHERE accountId = :accountId LIMIT 1") AccountEntity byId(String accountId);
}
