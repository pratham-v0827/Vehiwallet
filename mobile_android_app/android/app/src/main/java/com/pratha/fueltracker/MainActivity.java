package com.pratha.fueltracker;

import com.getcapacitor.BridgeActivity;
import android.os.Bundle;
import android.graphics.Color;
import androidx.core.view.WindowCompat;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), true);
        getWindow().getDecorView().setBackgroundColor(Color.parseColor("#F7F2EC"));
        if (getBridge() != null && getBridge().getWebView() != null) {
            getBridge().getWebView().setBackgroundColor(Color.parseColor("#F7F2EC"));
        }
    }
}
