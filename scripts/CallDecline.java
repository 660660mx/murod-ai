package PACKAGE;

import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Qoʻngʻiroq bildirishnomasidagi «Rad etish»: ovozni toʻxtatadi, bildirishnomani yopadi. */
public class CallDecline extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        FcmService.stopRing();
        NotificationManager n = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (n != null) n.cancel(9);
    }
}
