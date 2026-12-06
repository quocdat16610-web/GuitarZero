package vn.guitarzero.app;

import android.os.Bundle;
import androidx.activity.EdgeToEdge;
import com.getcapacitor.BridgeActivity;
import vn.guitarzero.app.audio.GzAudioPlugin;

public class MainActivity extends BridgeActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        registerPlugin(GzAudioPlugin.class); // native microphone + Basic Pitch
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
    }
}
