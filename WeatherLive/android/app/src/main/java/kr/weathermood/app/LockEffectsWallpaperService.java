package kr.weathermood.app;

import android.content.Context;

import java.io.File;

public final class LockEffectsWallpaperService extends MoodWallpaperService {
    static File lockPhoto(Context context) {
        return new File(context.getFilesDir(), "lock-background.jpg");
    }

    @Override
    protected File backgroundFile() {
        return lockPhoto(this);
    }
}
