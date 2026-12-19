package io.github.bisak.finevolume.tone;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;

public class ToneActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        TextView text = new TextView(this);
        text.setText("Test tone is playing. Close with: am force-stop io.github.bisak.finevolume.tone");
        text.setPadding(48, 160, 48, 48);
        setContentView(text);
        setVolumeControlStream(android.media.AudioManager.STREAM_MUSIC);
        startForegroundService(new Intent(this, ToneService.class));
    }
}
