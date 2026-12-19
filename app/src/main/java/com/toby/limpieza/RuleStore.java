package com.toby.limpieza;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class RuleStore {
    private static final String PREFS = "limpieza";
    private static final String KEY = "rules";
    private final SharedPreferences prefs;

    public RuleStore(Context ctx) {
        prefs = ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public List<Rule> all() {
        List<Rule> out = new ArrayList<Rule>();
        String raw = prefs.getString(KEY, "[]");
        try {
            JSONArray a = new JSONArray(raw);
            for (int i = 0; i < a.length(); i++) out.add(Rule.fromJson(a.getJSONObject(i)));
        } catch (Exception e) {
            // lista corrupta: se empieza de cero
        }
        return out;
    }

    public Rule find(String id) {
        if (id == null) return null;
        List<Rule> list = all();
        for (int i = 0; i < list.size(); i++) if (id.equals(list.get(i).id)) return list.get(i);
        return null;
    }

    public void save(Rule r) {
        List<Rule> list = all();
        boolean replaced = false;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id.equals(r.id)) { list.set(i, r); replaced = true; break; }
        }
        if (!replaced) list.add(r);
        write(list);
    }

    public void delete(String id) {
        List<Rule> list = all();
        for (int i = list.size() - 1; i >= 0; i--) if (list.get(i).id.equals(id)) list.remove(i);
        write(list);
    }

    private void write(List<Rule> list) {
        JSONArray a = new JSONArray();
        try {
            for (int i = 0; i < list.size(); i++) a.put(list.get(i).toJson());
        } catch (Exception e) {
            // no debería pasar
        }
        prefs.edit().putString(KEY, a.toString()).apply();
    }
}
