package com.toby.limpieza;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import java.util.List;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context ctx, Intent intent) {
        Context app = ctx.getApplicationContext();
        long now = System.currentTimeMillis();
        List<Rule> rules = new RuleStore(app).all();
        for (int i = 0; i < rules.size(); i++) {
            Rule r = rules.get(i);
            boolean missed = r.nextRunAt > 0L && r.nextRunAt <= now;
            r.nextRunAt = Scheduler.nextSlot(r, now);
            new RuleStore(app).save(r);
            Scheduler.schedule(app, r);
            if (missed) {
                // Se salto una corrida (reinicio, bateria, app congelada): se
                // recupera ahora en vez de esperar al siguiente hueco.
                try {
                    Intent svc = new Intent(app, CleanupService.class);
                    svc.putExtra("ruleId", r.id);
                    app.startForegroundService(svc);
                } catch (Throwable ignored) {}
            }
        }
    }
}
