package com.example.sowetomarketplace.data.local;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "addresses")
public class AddressEntity {
    @PrimaryKey @NonNull public String userEmail;
    public String label;
    public String addressLine;

    public AddressEntity(@NonNull String userEmail, String label, String addressLine) {
        this.userEmail = userEmail;
        this.label = label;
        this.addressLine = addressLine;
    }
}
