package de.gerd.rfloganalyzer;

import android.os.Bundle;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(HeliUsbPlugin.class);
        super.onCreate(savedInstanceState);
    }
}
