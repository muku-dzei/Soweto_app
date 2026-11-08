package com.example.sowetomarketplace;

import android.app.Application;

import com.example.sowetomarketplace.data.model.UserSession;
import com.example.sowetomarketplace.data.repo.CartRepository;

public class SowetoMarketplaceApplication extends Application {
    @Override public void onCreate() {
        super.onCreate();
        com.example.sowetomarketplace.data.remote.RemoteSync.initialize(this);
        UserSession.initialize(this);
        CartRepository.init(this);
    }
}
