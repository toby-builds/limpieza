package com.toby.limpieza;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class Rule {
    public String id;
    public final List<String> folders = new ArrayList<String>();
    /** Cada cuanto se repite, en minutos: 1 = cada minuto, 1440 = cada dia. */
    public int intervalMinutes = 180;
    public boolean useTrash = true;
    /** Momento en que el se guardo la regla: de ahi se cuentan los intervalos. */
    public long createdAt = System.currentTimeMillis();
    public long nextRunAt = 0L;
    public long lastRunAt = 0L;
    public String lastResult = "";

    public long intervalMs() {
        int m = intervalMinutes < 1 ? 1 : intervalMinutes;
        return m * 60000L;
    }

    /**
     * Edad minima para borrar algo. Es una hora, salvo que el intervalo sea mas
     * corto: ahi baja al intervalo, para poder probar la app con minutos sin que
     * el piso de una hora deje la prueba sin efecto.
     */
    public long minAgeMs() {
        return Math.min(Cleaner.MIN_AGE_MS, intervalMs());
    }

    public String ageLabel() {
        long min = minAgeMs() / 60000L;
        if (min <= 0L) min = 1L;
        if (min >= 1440L && min % 1440L == 0L) {
            long d = min / 1440L;
            return d == 1L ? "más de 1 día" : "más de " + d + " días";
        }
        if (min >= 60L && min % 60L == 0L) {
            long h = min / 60L;
            return h == 1L ? "más de 1 hora" : "más de " + h + " horas";
        }
        return min == 1L ? "más de 1 minuto" : "más de " + min + " minutos";
    }

    public JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", id);
        o.put("intervalMinutes", intervalMinutes);
        o.put("useTrash", useTrash);
        o.put("createdAt", createdAt);
        o.put("nextRunAt", nextRunAt);
        o.put("lastRunAt", lastRunAt);
        o.put("lastResult", lastResult == null ? "" : lastResult);
        JSONArray a = new JSONArray();
        for (int i = 0; i < folders.size(); i++) a.put(folders.get(i));
        o.put("folders", a);
        return o;
    }

    public static Rule fromJson(JSONObject o) {
        Rule r = new Rule();
        r.id = o.optString("id", "");
        if (o.has("intervalMinutes")) {
            r.intervalMinutes = o.optInt("intervalMinutes", 180);
        } else {
            // Reglas guardadas por la 1.4 y anteriores: venian en horas.
            r.intervalMinutes = o.optInt("intervalHours", 3) * 60;
        }
        if (r.intervalMinutes < 1) r.intervalMinutes = 1;
        r.useTrash = o.optBoolean("useTrash", true);
        r.createdAt = o.optLong("createdAt", 0L);
        r.nextRunAt = o.optLong("nextRunAt", 0L);
        r.lastRunAt = o.optLong("lastRunAt", 0L);
        r.lastResult = o.optString("lastResult", "");
        JSONArray a = o.optJSONArray("folders");
        if (a != null) {
            for (int i = 0; i < a.length(); i++) r.folders.add(a.optString(i));
        }
        return r;
    }

    public static String folderLabel(String key) {
        if (key == null || key.isEmpty()) return "Carpeta";
        if (key.startsWith("tree:")) {
            int bar = key.indexOf('|');
            return bar > 5 ? key.substring(bar + 1) : "Otra carpeta";
        }
        if (key.startsWith("album:")) {
            String body = key.substring(6);
            int bar = body.indexOf('|');
            // The prefix before | is MediaStore's internal bucket ID, never a label.
            if (bar < 0) return "Álbum";
            return albumLabel(body.substring(bar + 1));
        }
        if (key.equals("screenshots") || key.equals("screenshot")) return "Capturas";
        if (key.equals("recordings")) return "Grabaciones de pantalla";
        if (key.equals("downloads")) return "Descargas";
        if (key.equals("whatsapp")) return "WhatsApp";
        return key;
    }

    /** Localiza nombres de carpeta conocidos y conserva el nombre real en los demás casos. */
    public static String albumLabel(String name) {

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class Rule {
    public String id;
    public final List<String> folders = new ArrayList<String>();
    /** Cada cuanto se repite, en minutos: 1 = cada minuto, 1440 = cada dia. */
    public int intervalMinutes = 180;
    public boolean useTrash = true;
    /** Momento en que el se guardo la regla: de ahi se cuentan los intervalos. */
    public long createdAt = System.currentTimeMillis();
    public long nextRunAt = 0L;
    public long lastRunAt = 0L;
    public String lastResult = "";

    public long intervalMs() {
        int m = intervalMinutes < 1 ? 1 : intervalMinutes;
        return m * 60000L;
    }

    /**
     * Edad minima para borrar algo. Es una hora, salvo que el intervalo sea mas
     * corto: ahi baja al intervalo, para poder probar la app con minutos sin que
     * el piso de una hora deje la prueba sin efecto.
     */
    public long minAgeMs() {
        return Math.min(Cleaner.MIN_AGE_MS, intervalMs());
    }

    public String ageLabel() {
        long min = minAgeMs() / 60000L;
        if (min <= 0L) min = 1L;
        if (min >= 1440L && min % 1440L == 0L) {
            long d = min / 1440L;
            return d == 1L ? "más de 1 día" : "más de " + d + " días";
        }
        if (min >= 60L && min % 60L == 0L) {
            long h = min / 60L;
            return h == 1L ? "más de 1 hora" : "más de " + h + " horas";
        }
        return min == 1L ? "más de 1 minuto" : "más de " + min + " minutos";
    }

    public JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", id);
        o.put("intervalMinutes", intervalMinutes);
        o.put("useTrash", useTrash);
        o.put("createdAt", createdAt);
        o.put("nextRunAt", nextRunAt);
        o.put("lastRunAt", lastRunAt);
        o.put("lastResult", lastResult == null ? "" : lastResult);
        JSONArray a = new JSONArray();
        for (int i = 0; i < folders.size(); i++) a.put(folders.get(i));
        o.put("folders", a);
        return o;
    }

    public static Rule fromJson(JSONObject o) {
        Rule r = new Rule();
        r.id = o.optString("id", "");
        if (o.has("intervalMinutes")) {
            r.intervalMinutes = o.optInt("intervalMinutes", 180);
        } else {
            // Reglas guardadas por la 1.4 y anteriores: venian en horas.
            r.intervalMinutes = o.optInt("intervalHours", 3) * 60;
        }
        if (r.intervalMinutes < 1) r.intervalMinutes = 1;
        r.useTrash = o.optBoolean("useTrash", true);
        r.createdAt = o.optLong("createdAt", 0L);
        r.nextRunAt = o.optLong("nextRunAt", 0L);
        r.lastRunAt = o.optLong("lastRunAt", 0L);
        r.lastResult = o.optString("lastResult", "");
        JSONArray a = o.optJSONArray("folders");
        if (a != null) {
            for (int i = 0; i < a.length(); i++) r.folders.add(a.optString(i));
        }
        return r;
    }

    public static String folderLabel(String key) {
        if (key == null || key.isEmpty()) return "Carpeta";
        if (key.startsWith("tree:")) {
            int bar = key.indexOf('|');
            return bar > 5 ? key.substring(bar + 1) : "Otra carpeta";
        }
        if (key.startsWith("album:")) {
            String body = key.substring(6);
            int bar = body.indexOf('|');
            // The prefix before | is MediaStore's internal bucket ID, never a label.
            if (bar < 0) return "Álbum";
            return albumLabel(body.substring(bar + 1));
        }
        if (key.equals("screenshots") || key.equals("screenshot")) return "Capturas";
        if (key.equals("recordings")) return "Grabaciones de pantalla";
        if (key.equals("downloads")) return "Descargas";
        if (key.equals("whatsapp")) return "WhatsApp";
        return key;
    }

    /** Localiza nombres de carpeta conocidos y conserva el nombre real en los demás casos. */
    private static String albumLabel(String name) {
        if (name == null || name.trim().isEmpty()) return "Carpeta";
        String n = name.trim();
        String low = n.toLowerCase(java.util.Locale.ROOT);
        if (low.equals("screenshots") || low.equals("screenshot")) return "Capturas";
        if (low.contains("screen recording") || low.contains("screenrecord") || low.equals("recordings"))
            return "Grabaciones de pantalla";
        if (low.equals("whatsapp images") || low.equals("whatsapp image")) return "Imágenes de WhatsApp";
        if (low.equals("camera") || low.equals("dcim")) return "Cámara";
        if (low.equals("videos") || low.equals("video")) return "Videos";
        if (low.equals("pictures") || low.equals("photos") || low.equals("images")) return "Fotos";
        if (low.equals("download") || low.equals("downloads")) return "Descargas";
        return n;
    }

    public String intervalLabel() {
        int m = intervalMinutes < 1 ? 1 : intervalMinutes;
        if (m % 1440 == 0) {
            int d = m / 1440;
            return d == 1 ? "cada día" : "cada " + d + " días";
        }
        if (m % 60 == 0) {
            int h = m / 60;
            return h == 1 ? "cada hora" : "cada " + h + " horas";
        }
        return m == 1 ? "cada minuto" : "cada " + m + " minutos";
    }

    public String foldersShort() {
        boolean sc = folders.contains("screenshots");
        boolean rc = folders.contains("recordings");
        List<String> others = new ArrayList<String>();
        for (int i = 0; i < folders.size(); i++) {
            String f = folders.get(i);
            String label = folderLabel(f);
            others.add(f.startsWith("album:") ? label : label.toLowerCase());
        }
        StringBuilder sb = new StringBuilder();
        if (sc && rc) sb.append("Capturas y grabaciones");
        else if (sc) sb.append("Capturas");
        else if (rc) sb.append("Grabaciones");
        for (int i = 0; i < others.size(); i++) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(others.get(i));
        }
        if (sb.length() == 0) sb.append("Sin carpetas");
        return sb.toString();
    }

    public String floorSummary() {
        return foldersShort() + " · " + intervalLabel() + " · " + ageLabel();
    }

    public String summary() {
        return foldersShort() + " · " + intervalLabel() + " · " + (useTrash ? "papelera 30 días" : "borrado inmediato");
    }
}
