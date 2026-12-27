package PACKAGE;

import android.os.Bundle;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle b) { registerPlugin(AdminSave.class); super.onCreate(b); }
}
