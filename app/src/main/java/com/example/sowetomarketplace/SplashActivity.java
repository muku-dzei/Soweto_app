package com.example.sowetomarketplace;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import com.example.sowetomarketplace.data.model.UserSession;
import com.example.sowetomarketplace.data.repo.AccountRepository;

public class SplashActivity extends AppCompatActivity {


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        UserSession.get().restore(AccountRepository.get(this), restored -> runOnUiThread(() -> {
            Intent intent = new Intent(this, restored ? MainActivity.class : RoleSelectionActivity.class);
            startActivity(intent); finish();
        }));
    }


}
