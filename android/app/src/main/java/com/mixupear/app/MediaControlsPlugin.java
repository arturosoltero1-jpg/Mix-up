package com.mixupear.app;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;
import android.util.Base64;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/** Puente JS ↔ notificación multimedia (anterior, pausa/play, siguiente, detener). */
@CapacitorPlugin(name = "MediaControls")
public class MediaControlsPlugin extends Plugin {
    private static MediaControlsPlugin instance;

    @Override
    public void load() {
        instance = this;
    }

    @PluginMethod
    public void update(PluginCall call) {
        MediaService.State s = new MediaService.State();
        s.title = call.getString("title", "");
        s.artist = call.getString("artist", "");
        s.album = call.getString("album", "");
        s.playing = Boolean.TRUE.equals(call.getBoolean("playing", false));
        Integer pos = call.getInt("position", 0);
        Integer dur = call.getInt("duration", 0);
        s.position = pos == null ? 0 : pos;
        s.duration = dur == null ? 0 : dur;
        s.canPrev = Boolean.TRUE.equals(call.getBoolean("canPrev", false));
        s.canNext = Boolean.TRUE.equals(call.getBoolean("canNext", false));
        MainActivity.pipPlaying = s.playing;
        MainActivity.pipAuto = Boolean.TRUE.equals(call.getBoolean("autoPip", true));
        MainActivity.pipVideo = Boolean.TRUE.equals(call.getBoolean("video", false));
        MainActivity.pipHasTrack = true;
        MainActivity act = (MainActivity) getActivity();
        if (act != null) act.refreshPip();
        String art = call.getString("art", "");
        if (art != null && !art.isEmpty()) {
            try {
                byte[] b = Base64.decode(art, Base64.DEFAULT);
                s.art = BitmapFactory.decodeByteArray(b, 0, b.length);
                s.hasArt = true;
            } catch (Exception ignored) {
                s.hasArt = false;
            }
        }
        Context ctx = getContext();
        try {
            MediaService.post(ctx, s);
            call.resolve();
        } catch (Exception e) {
            call.reject(String.valueOf(e.getMessage()));
        }
    }

    @PluginMethod
    public void enterPip(PluginCall call) {
        MainActivity act = (MainActivity) getActivity();
        if (act == null || !act.enterPip()) { call.reject("pip no disponible"); return; }
        call.resolve();
    }

    @PluginMethod
    public void batteryStatus(PluginCall call) {
        JSObject o = new JSObject();
        boolean ign = true;
        if (Build.VERSION.SDK_INT >= 23) {
            PowerManager pm = (PowerManager) getContext().getSystemService(Context.POWER_SERVICE);
            ign = pm != null && pm.isIgnoringBatteryOptimizations(getContext().getPackageName());
        }
        o.put("ignoring", ign);
        call.resolve(o);
    }

    /** Pide al sistema que no restrinja la app en segundo plano (diálogo oficial de Android). */
    @PluginMethod
    public void requestBatteryExemption(PluginCall call) {
        try {
            if (Build.VERSION.SDK_INT >= 23) {
                Intent i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:" + getContext().getPackageName()));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                getContext().startActivity(i);
            }
            call.resolve();
        } catch (Exception e) {
            try {
                Intent i = new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                getContext().startActivity(i);
                call.resolve();
            } catch (Exception e2) { call.reject(String.valueOf(e2.getMessage())); }
        }
    }

    static void emitPip(boolean active) {
        MediaControlsPlugin p = instance;
        if (p == null) return;
        JSObject o = new JSObject();
        o.put("active", active);
        p.notifyListeners("pip", o);
    }

    @PluginMethod
    public void hide(PluginCall call) {
        MainActivity.pipHasTrack = false;
        MainActivity.pipPlaying = false;
        MediaService.hide(getContext());
        call.resolve();
    }

    /** Llamado desde el servicio / receptor cuando el usuario toca un botón de la notificación. */
    static void emit(String action) {
        MediaControlsPlugin p = instance;
        if (p == null) return;
        JSObject o = new JSObject();
        o.put("action", action);
        p.notifyListeners("action", o);
    }

    @Override
    protected void handleOnDestroy() {
        if (instance == this) instance = null;
        MediaService.hide(getContext());
    }
}
