/*
 * RiverGod OS - SystemUI Boot Receiver
 * Запускает RiverGodSystemUI при загрузке системы
 */
package com.rivergod.systemui;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class SystemUIBootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (!Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) return;
        Intent service = new Intent(context, RiverGodSystemUI.class);
        service.setAction("com.rivergod.systemui.START");
        context.startForegroundService(service);
    }
}
