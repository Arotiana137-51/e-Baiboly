package com.ebaiboly.ancien;

import android.app.Application;

/** Before any screen, widget or alarm: crashes are kept to be reported. */
public class App extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        Reports.watchCrashes(this);
    }
}
