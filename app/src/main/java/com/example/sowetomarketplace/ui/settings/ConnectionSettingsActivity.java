package com.example.sowetomarketplace.ui.settings;

import android.content.Intent;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import com.example.sowetomarketplace.*;
import com.example.sowetomarketplace.data.local.AppDatabase;
import com.example.sowetomarketplace.data.model.UserSession;
import com.example.sowetomarketplace.data.remote.*;
import com.example.sowetomarketplace.data.repo.*;

/** Explicit choice between an isolated local demo and the user's shared marketplace server. */
public class ConnectionSettingsActivity extends AppCompatActivity {
    private EditText address;
    private TextView message;
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);setContentView(R.layout.activity_connection_settings);
        address=findViewById(R.id.editServerAddress);message=findViewById(R.id.textConnectionStatus);address.setText(RemoteConfig.baseUrl());
        message.setText(RemoteConfig.enabled()?"Shared market: "+RemoteConfig.baseUrl()+"\nOther phones must use this same server address.":"Local mode: products stay on this phone. To share across different networks, deploy a public HTTPS server and connect every phone to it.");
        findViewById(R.id.buttonConnectMarket).setOnClickListener(v->connect());
        findViewById(R.id.buttonLocalMarket).setOnClickListener(v->select(""));
        findViewById(R.id.buttonConnectionBack).setOnClickListener(v->finish());
    }
    private void connect(){
        final String origin;
        try{origin=RemoteConfig.normalize(address.getText().toString(),BuildConfig.DEBUG);if(origin.isEmpty())throw new IllegalArgumentException("Enter the shared market server address");}
        catch(IllegalArgumentException invalid){address.setError(invalid.getMessage());return;}
        findViewById(R.id.buttonConnectMarket).setEnabled(false);message.setText("Checking shared market…");
        AppDatabase.databaseWriteExecutor.execute(()->{
            try{new RemoteApi(origin,"").request("GET","/health",null);runOnUiThread(()->select(origin));}
            catch(RuntimeException failure){runOnUiThread(()->{findViewById(R.id.buttonConnectMarket).setEnabled(true);message.setText(failure.getMessage());});}
        });
    }
    private void select(String origin){
        findViewById(R.id.buttonLocalMarket).setEnabled(false);findViewById(R.id.buttonConnectMarket).setEnabled(false);
        UserSession.get().logout();
        // Queue after outstanding repository writes before closing the previous connection's database.
        AppDatabase.databaseWriteExecutor.execute(()->{
            AppDatabase.closeForConnectionChange();RemoteConfig.select(origin,BuildConfig.DEBUG);
            AccountRepository.resetForTests();MarketRepository.resetForTests();AdminRepository.resetForTests();ReviewRepository.resetForTests();CartRepository.resetForTests();
            CustomerRepository.resetForConnectionChange();DemoOrderRepository.resetForConnectionChange();
            runOnUiThread(()->{
                UserSession.initialize(this);UserSession.get().logout();CartRepository.init(this);
                Intent intent=new Intent(this,RoleSelectionActivity.class);intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK);startActivity(intent);finish();
            });
        });
    }
}
