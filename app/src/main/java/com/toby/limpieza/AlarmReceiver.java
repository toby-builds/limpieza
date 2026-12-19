package com.toby.limpieza;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(final Context ctx, Intent intent) {
        final String ruleId = intent.getStringExtra("ruleId");
        final Context app = ctx.getApplicationContext();

        // 1) Primero se programa la siguiente corrida. Si la limpieza de ahora se
        //    corta o falla, la app ya no se queda muda: la proxima sigue puesta.
        try {
            RuleStore store = new RuleStore(app);
            Rule r = store.find(ruleId);
            if (r != null) {
                r.nextRunAt = Scheduler.nextSlot(r, System.currentTimeMillis() + 1000L);
                store.save(r);
                Scheduler.schedule(app, r);
            }
        } catch (Throwable ignored) {}

        // 2) La limpieza va en un servicio en primer plano: a un receptor el
        //    sistema solo le da unos segundos y con muchos archivos se cortaba.
        try {
            Intent svc = new Intent(app, CleanupService.class);
            svc.putExtra("ruleId", ruleId);
            app.startForegroundService(svc);
        } catch (Throwable t) {
            Notifier.error(app, t);
        }
    }
}
