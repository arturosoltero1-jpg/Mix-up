package com.mixupear.app;

import android.Manifest;
import android.app.PendingIntent;
import android.app.PictureInPictureParams;
import android.app.RemoteAction;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.os.Bundle;
import android.util.Rational;
import android.webkit.WebView;

import com.getcapacitor.BridgeActivity;

import java.util.ArrayList;

public class MainActivity extends BridgeActivity {
    // Estado que la web envía en cada actualización (lo usa el picture-in-picture)
    static volatile boolean pipPlaying = false, pipAuto = true, pipVideo = false, pipHasTrack = false;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(MediaControlsPlugin.class);
        super.onCreate(savedInstanceState);
        // Android 13+: permiso para mostrar la notificación con los controles
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 7);
        }
    }

    @Override
    public void onStart() {
        super.onStart();
        if (getBridge() != null && getBridge().getWebView() != null) {
            // El segundo deck arranca solo en mitad de la mezcla (sin toque del usuario)
            getBridge().getWebView().getSettings().setMediaPlaybackRequiresUserGesture(false);
        }
    }

    private void keepWebViewAlive() {
        // Mantener el WebView "vivo" en segundo plano para que la mezcla y los temporizadores sigan
        if (MediaService.isActive() && getBridge() != null) {
            WebView wv = getBridge().getWebView();
            if (wv != null) {
                wv.resumeTimers();
                wv.onResume();
            }
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        keepWebViewAlive();
    }

    @Override
    public void onStop() {
        super.onStop();
        keepWebViewAlive();
    }

    // ---------- Picture-in-picture ----------
    private PendingIntent act(String action, int code) {
        Intent i = new Intent(action).setPackage(getPackageName());
        int fl = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        return PendingIntent.getBroadcast(this, code, i, fl);
    }

    private PictureInPictureParams buildPip() {
        if (Build.VERSION.SDK_INT < 26) return null;
        PictureInPictureParams.Builder b = new PictureInPictureParams.Builder();
        b.setAspectRatio(pipVideo ? new Rational(16, 9) : new Rational(1, 1));
        ArrayList<RemoteAction> acts = new ArrayList<>();
        acts.add(new RemoteAction(Icon.createWithResource(this, R.drawable.ic_prev), "Anterior", "Anterior", act(MediaService.A_PREV, 11)));
        if (pipPlaying)
            acts.add(new RemoteAction(Icon.createWithResource(this, R.drawable.ic_pause), "Pausa", "Pausa", act(MediaService.A_PAUSE, 12)));
        else
            acts.add(new RemoteAction(Icon.createWithResource(this, R.drawable.ic_play), "Reproducir", "Reproducir", act(MediaService.A_PLAY, 13)));
        acts.add(new RemoteAction(Icon.createWithResource(this, R.drawable.ic_next), "Siguiente", "Siguiente", act(MediaService.A_NEXT, 14)));
        b.setActions(acts);
        if (Build.VERSION.SDK_INT >= 31) {
            b.setAutoEnterEnabled(pipHasTrack && pipPlaying && pipAuto);   // entra solo al ir a inicio / otra app
            b.setSeamlessResizeEnabled(false);
        }
        return b.build();
    }

    /** Actualiza botones y entrada automática del PiP cuando cambia la reproducción. */
    void refreshPip() {
        if (Build.VERSION.SDK_INT < 26) return;
        runOnUiThread(() -> {
            try {
                PictureInPictureParams p = buildPip();
                if (p != null) setPictureInPictureParams(p);
            } catch (Exception ignored) { }
        });
    }

    boolean enterPip() {
        if (Build.VERSION.SDK_INT < 26 || !getPackageManager().hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) return false;
        try {
            return enterPictureInPictureMode(buildPip());
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public void onUserLeaveHint() {
        super.onUserLeaveHint();
        // Android 8–11: entrar al PiP al pulsar inicio mientras suena algo (en 12+ lo hace setAutoEnterEnabled)
        if (Build.VERSION.SDK_INT >= 26 && Build.VERSION.SDK_INT < 31 && pipHasTrack && pipPlaying && pipAuto) enterPip();
    }

    @Override
    public void onPictureInPictureModeChanged(boolean isInPip, Configuration newConfig) {
        super.onPictureInPictureModeChanged(isInPip, newConfig);
        MediaControlsPlugin.emitPip(isInPip);
        keepWebViewAlive();
    }
}
