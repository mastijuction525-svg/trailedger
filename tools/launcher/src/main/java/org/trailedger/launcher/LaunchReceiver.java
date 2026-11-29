package org.trailedger.launcher;

import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.util.Log;

public final class LaunchReceiver extends BroadcastReceiver {
    private static final String TAG = "TL_Launcher";

    @Override
    public void onReceive(Context context, Intent intent) {
        try {
            String component = intent.getStringExtra("component");
            Intent target;
            if (component != null && !component.isEmpty()) {
                ComponentName name = ComponentName.unflattenFromString(component);
                if (name == null) throw new IllegalArgumentException("bad component: " + component);
                target = new Intent().setComponent(name);
            } else {
                String action = intent.getStringExtra("action");
                if (action == null || action.isEmpty()) {
                    throw new IllegalArgumentException("needs component or action");
                }
                target = new Intent(action);
                String pkg = intent.getStringExtra("package");
                if (pkg != null && !pkg.isEmpty()) target.setPackage(pkg);
                String data = intent.getStringExtra("data");
                if (data != null && !data.isEmpty()) target.setData(Uri.parse(data));
            }
            target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(target);
            Log.i(TAG, "launched " + target);
        } catch (Exception e) {
            Log.e(TAG, "launch failed", e);
        }
    }
}
