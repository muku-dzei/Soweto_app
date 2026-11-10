package com.example.sowetomarketplace.data.local;

import androidx.room.Dao;
import androidx.lifecycle.LiveData;
import java.util.List;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

@Dao
public interface AccountDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE) void upsert(AccountEntity account);
    @Query("SELECT * FROM accounts ORDER BY createdAt DESC") LiveData<List<AccountEntity>> accounts();
    @Query("SELECT * FROM accounts ORDER BY createdAt DESC") List<AccountEntity> allAccountsSync();
    @Query("SELECT COUNT(*) FROM accounts WHERE role = :role") int countByRole(String role);
    @Query("UPDATE accounts SET verified = :verified WHERE accountId = :accountId AND role = 'SELLER'") int updateVerified(String accountId, boolean verified);
    @Insert(onConflict = OnConflictStrategy.ABORT) void insert(AccountEntity account);
    @Query("SELECT * FROM accounts WHERE normalizedEmail = :email LIMIT 1") AccountEntity byEmail(String email);
    @Query("SELECT * FROM accounts WHERE normalizedEmail = :email AND role = :role LIMIT 1")
    AccountEntity byEmailAndRole(String email, String role);
    @Query("SELECT * FROM accounts WHERE accountId = :accountId LIMIT 1") AccountEntity byId(String accountId);
}
