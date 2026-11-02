package com.example.sowetomarketplace.data.local;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "addresses")
public class AddressEntity {
    @PrimaryKey @NonNull public String accountId;
    public String label;
    public String addressLine;

    public AddressEntity(@NonNull String accountId, String label, String addressLine) {
        this.accountId = accountId;
        this.label = label;
        this.addressLine = addressLine;
    }
}
