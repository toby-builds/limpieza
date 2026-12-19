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
        boolean arrancado = false;
        try {
            Intent svc = new Intent(app, CleanupService.class);
            svc.putExtra("ruleId", ruleId);
            app.startForegroundService(svc);
            arrancado = true;
        } catch (Throwable ignored) {
            arrancado = false;
        }

        // 3) Si el telefono no deja arrancar el servicio (bateria muy agresiva),
        //    se limpia aqui mismo, aunque sea con el margen corto del receptor.
        if (!arrancado) {
            final PendingResult pr = goAsync();
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        RuleStore store = new RuleStore(app);
                        Rule r = store.find(ruleId);
                        if (r != null) {
                            Cleaner.Result res = Cleaner.run(app, r);
                            r.lastRunAt = System.currentTimeMillis();
                            r.lastResult = res.lineFor(r.foldersShort(), r.ageLabel());
                            store.save(r);
                            Notifier.done(app, res.lineFor(r.foldersShort(), r.ageLabel()));
                        }
                    } catch (Throwable t) {
                        Notifier.error(app, t);
                    } finally {
                        pr.finish();
                    }
                }
            }).start();
        }
    }
}
