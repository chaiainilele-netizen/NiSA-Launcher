package io.github.ybshayu.ns.recv;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothProfile;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import io.github.ybshayu.ns.data.DataHub;

public class A2dpMusicReceiver extends BroadcastReceiver {

    public static final String ACTION_METADATA =
            "android.bluetooth.anw.action.A2DP_METADATA";
    public static final String ACTION_PLAYSTATUS =
            "android.bluetooth.anw.action.A2DP_PLAYSTATUS";

    // 标准 A2DP 连接状态
    public static final String ACTION_A2DP_STATE =
            "android.bluetooth.a2dp.profile.action.CONNECTION_STATE_CHANGED";

    // 媒体广播（MIUI/系统音乐常用）
    public static final String ACTION_META_CHANGED =
            "com.android.music.metachanged";
    public static final String ACTION_META_CHANGED_2 =
            "com.miui.player.metachanged";
    public static final String ACTION_PLAYSTATE_CHANGED =
            "com.android.music.playstatechanged";
    public static final String ACTION_PLAYSTATE_CHANGED_2 =
            "com.miui.player.playstatechanged";

    private final DataHub hub;

    public A2dpMusicReceiver(DataHub hub) {
        this.hub = hub;
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        String action = intent.getAction();

        // 原车私有协议
        if (ACTION_METADATA.equals(action)) {
            int attr = intent.getIntExtra("Attribute_id", -1);
            if (attr == 1) {
                String line = intent.getStringExtra("MetaData");
                if (line != null && line.length() > 0) hub.updateLyricLine(line);
            } else if (attr == 2) {
                String s = intent.getStringExtra("MetaData");
                if (s != null && s.length() > 0) hub.updateTrack(s, null, null, 0);
            } else if (attr == 3) {
                String s = intent.getStringExtra("MetaData");
                if (s != null && s.length() > 0) hub.updateTrack(null, null, s, 0);
            } else if (attr == 7) {
                try {
                    String s = intent.getStringExtra("MetaData");
                    if (s != null && s.length() > 0) {
                        hub.updateTrack(null, null, null, Long.parseLong(s.trim()));
                    }
                } catch (NumberFormatException ignored) {
                }
            }
            return;
        }

        if (ACTION_PLAYSTATUS.equals(action)) {
            hub.updatePlayStatus(intent.getIntExtra("PlayStatus", 0) == 1);
            return;
        }

        // 标准 A2DP 连接状态变化
        if (ACTION_A2DP_STATE.equals(action)) {
            int state = intent.getIntExtra(BluetoothProfile.EXTRA_STATE, -1);
            if (state == BluetoothProfile.STATE_CONNECTED) {
                // 有连接即可显示
                hub.updatePlayStatus(false);
            }
            return;
        }

        // 系统媒体元数据
        if (ACTION_META_CHANGED.equals(action)
                || ACTION_META_CHANGED_2.equals(action)) {
            String track = firstString(intent,
                    "track", "title", "android.intent.extra.TITLE");
            String artist = firstString(intent,
                    "artist", "android.intent.extra.ARTIST");
            String album = firstString(intent,
                    "album", "android.intent.extra.ALBUM");
            long duration = intent.getLongExtra("duration", 0);

            if (track != null) {
                hub.updateTrack(track, artist, album, duration);
            } else if (artist != null) {
                hub.updateTrack(null, artist, null, 0);
            }
            return;
        }

        // 播放状态
        if (ACTION_PLAYSTATE_CHANGED.equals(action)
                || ACTION_PLAYSTATE_CHANGED_2.equals(action)) {
            boolean playing = intent.getBooleanExtra("playing", false);
            hub.updatePlayStatus(playing);
        }
    }

    private String firstString(Intent intent, String... keys) {
        for (String k : keys) {
            try {
                String v = intent.getStringExtra(k);
                if (v != null && v.length() > 0) return v;
            } catch (Exception ignored) {}
        }
        return null;
    }
}
