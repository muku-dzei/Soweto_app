package com.example.sowetomarketplace;

import android.app.Application;

import com.example.sowetomarketplace.data.model.UserSession;

public class SowetoMarketplaceApplication extends Application {
    @Override public void onCreate() {
        super.onCreate();
        UserSession.initialize(this);
    }
}
