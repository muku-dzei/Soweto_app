package com.example.sowetomarketplace;

import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.sowetomarketplace.ui.AddProductDialog;

public class ProfileActivity extends AppCompatActivity {

    private Button btnNewListing;
    private TextView segToday, segAll, segPaused;
    private EditText inputSearchShelf;
    private Button btnShowMore;
    private Button btnExpandPaused;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        btnNewListing = findViewById(R.id.btnNewListing);
        segToday = findViewById(R.id.segToday);
        segAll = findViewById(R.id.segAll);
        segPaused = findViewById(R.id.segPaused);
        inputSearchShelf = findViewById(R.id.inputSearchShelf);
        btnShowMore = findViewById(R.id.btnShowMore);
        btnExpandPaused = findViewById(R.id.btnExpandPaused);

        btnNewListing.setOnClickListener(v ->
                new AddProductDialog().show(getSupportFragmentManager(), "AddProductDialog")
        );

        segToday.setOnClickListener(v -> {
            setActiveSegment(segToday);
            Toast.makeText(this, "Showing items needing attention today", Toast.LENGTH_SHORT).show();
        });

        segAll.setOnClickListener(v -> {
            setActiveSegment(segAll);
            Toast.makeText(this, "Showing all 14 items on your shelf", Toast.LENGTH_SHORT).show();
        });

        segPaused.setOnClickListener(v -> {
            setActiveSegment(segPaused);
            Toast.makeText(this, "Showing 3 paused items", Toast.LENGTH_SHORT).show();
        });

        btnShowMore.setOnClickListener(v ->
                Toast.makeText(this, "Showing remaining items...", Toast.LENGTH_SHORT).show()
        );

        btnExpandPaused.setOnClickListener(v ->
                Toast.makeText(this, "Expanded paused items fold", Toast.LENGTH_SHORT).show()
        );
    }

    private void setActiveSegment(TextView active) {
        segToday.setBackground(null);
        segToday.setTextColor(getColor(R.color.shelf_secondary));

        segAll.setBackground(null);
        segAll.setTextColor(getColor(R.color.shelf_secondary));

        segPaused.setBackground(null);
        segPaused.setTextColor(getColor(R.color.shelf_secondary));

        active.setBackground(getDrawable(R.drawable.bg_segment_active));
        active.setTextColor(getColor(R.color.white));
    }
}
