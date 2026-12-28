package io.github.ybshayu.ns.binder;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.IBinder;
import android.os.Parcel;
import android.os.RemoteException;
import android.util.Log;

import io.github.ybshayu.ns.LauncherApp;

/**
 * 讯飞车机蓝牙音乐客户端。
 * 绑定：com.iflytek.autofly.music/.service.MusicAIDLService
 * 接口：com.iflytek.autofly.music.aidl.IRemoteCall
 *
 * 事务码：
 * 0x1 registerCallback
 * 0x2 unregisterCallback
 * 0x3 play
 * 0x4 pause
 * 0x5 prev
 * 0x6 next
 * 0x7 getCurrentTrack -> SongParcel
 * 0x8 getPlayState -> int
 * 0x9 isFavored
 */
public final class BtMusicClient {

    private static final String TAG = "NiSA-BT";
    private static final String PKG = "com.iflytek.autofly.music";
    private static final String SERVICE = "com.iflytek.autofly.music.service.MusicAIDLService";
    private static final String DESCRIPTOR = "com.iflytek.autofly.music.aidl.IRemoteCall";
    private static final String CB_DESCRIPTOR = "com.iflytek.autofly.music.aidl.IRemoteCallback";

    private static final int T_REGISTER = 0x1;
    private static final int T_UNREGISTER = 0x2;
    private static final int T_PLAY = 0x3;
    private static final int T_PAUSE = 0x4;
    private static final int T_PREV = 0x5;
    private static final int T_NEXT = 0x6;
    private static final int T_GET_TRACK = 0x7;
    private static final int T_GET_PLAY_STATE = 0x8;

    public interface Listener {
        void onMusicInfo(String title, String artist, String album, long duration, boolean playing);
        void onPlayState(int state);
    }

    private IBinder remote;
    private final Listener listener;
    private boolean registered;
    private final IBinder stub;

    private BtMusicClient(IBinder binder, Listener listener) {
        this.remote = binder;
        this.listener = listener;
        this.stub = new CallbackBinder();
    }

    public static BtMusicClient connect(Listener listener) {
        try {
            Context ctx = LauncherApp.getAppContext();
            if (ctx == null) return null;
            Intent intent = new Intent();
            intent.setComponent(new ComponentName(PKG, SERVICE));
            final BtMusicClient[] holder = new BtMusicClient[1];
            ServiceConnection conn = new ServiceConnection() {
                @Override public void onServiceConnected(ComponentName name, IBinder service) {
                    holder[0] = new BtMusicClient(service, listener);
                    holder[0].register();
                }
                @Override public void onServiceDisconnected(ComponentName name) {
                    holder[0] = null;
                }
            };
            ctx.bindService(intent, conn, Context.BIND_AUTO_CREATE);
            return holder[0];
        } catch (Throwable t) {
            Log.w(TAG, "connect failed", t);
            return null;
        }
    }

    public boolean register() {
        if (remote == null) return false;
        Parcel data = Parcel.obtain();
        try {
            data.writeInterfaceToken(DESCRIPTOR);
            data.writeStrongBinder(stub);
            remote.transact(T_REGISTER, data, null, 0);
            registered = true;
            return true;
        } catch (Throwable t) {
            Log.w(TAG, "register failed", t);
            return false;
        } finally {
            data.recycle();
        }
    }

    public void unregister() {
        if (remote == null || !registered) return;
        Parcel data = Parcel.obtain();
        try {
            data.writeInterfaceToken(DESCRIPTOR);
            data.writeStrongBinder(stub);
            remote.transact(T_UNREGISTER, data, null, 0);
        } catch (Throwable t) {
            Log.w(TAG, "unregister failed", t);
        } finally {
            data.recycle();
            registered = false;
        }
    }

    public boolean isConnected() {
        return getPlayState() >= 0;
    }

    public void play() { callVoid(T_PLAY); }
    public void pause() { callVoid(T_PAUSE); }
    public void prev() { callVoid(T_PREV); }
    public void next() { callVoid(T_NEXT); }

    private void callVoid(int code) {
        if (remote == null) return;
        Parcel data = Parcel.obtain();
        Parcel reply = Parcel.obtain();
        try {
            data.writeInterfaceToken(DESCRIPTOR);
            remote.transact(code, data, reply, 0);
            reply.readException();
        } catch (Throwable t) {
            Log.w(TAG, "transact " + code + " failed", t);
        } finally {
            reply.recycle();
            data.recycle();
        }
    }

    public int getPlayState() {
        if (remote == null) return -1;
        Parcel data = Parcel.obtain();
        Parcel reply = Parcel.obtain();
        try {
            data.writeInterfaceToken(DESCRIPTOR);
            remote.transact(T_GET_PLAY_STATE, data, reply, 0);
            reply.readException();
            return reply.readInt();
        } catch (Throwable t) {
            Log.w(TAG, "getPlayState failed", t);
            return -1;
        } finally {
            reply.recycle();
            data.recycle();
        }
    }

    public void refreshTrack() {
        if (remote == null) return;
        Parcel data = Parcel.obtain();
        Parcel reply = Parcel.obtain();
        try {
            data.writeInterfaceToken(DESCRIPTOR);
            remote.transact(T_GET_TRACK, data, reply, 0);
            reply.readException();
            int present = reply.readInt();
            if (present != 0) {
                String rawText = reply.readString();
                String keyWord = reply.readString();
                String score = reply.readString();
                String trackName = reply.readString();
                String album = reply.readString();
                String artURI = reply.readString();
                String[] artists = reply.createStringArray();
                String playList = reply.readString();
                String[] genres = reply.createStringArray();
                int source = reply.readInt();
                long duration = reply.readLong();
                String artist = artists != null && artists.length > 0 ? artists[0] : "";
                if (listener != null) {
                    listener.onMusicInfo(trackName, artist, album, duration, getPlayState() > 0);
                }
            }
        } catch (Throwable t) {
            Log.w(TAG, "refreshTrack failed", t);
        } finally {
            reply.recycle();
            data.recycle();
        }
    }

    private final class CallbackBinder extends android.os.Binder {
        @Override
        protected boolean onTransact(int code, Parcel data, Parcel reply, int flags)
                throws RemoteException {
            try {
                data.enforceInterface(CB_DESCRIPTOR);
                switch (code) {
                    case 1: // onStateChanged
                        int state = data.readInt();
                        if (listener != null) listener.onPlayState(state);
                        break;
                    case 2: // onUpdateTrack
                        // 回调里可能直接带 SongParcel，实际解析按现场数据
                        refreshTrack();
                        break;
                    case 3: // onProgressChanged
                    case 4: // onBufferChanged
                    case 5: // onPrepared
                    case 6: // onNewTrackPrepared
                    case 7: // onError
                    default:
                        break;
                }
                return true;
            } catch (Throwable t) {
                Log.w(TAG, "callback failed", t);
                return false;
            }
        }
    }
}
