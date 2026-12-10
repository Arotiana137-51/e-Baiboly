package com.ebaiboly.ancien;

import android.app.Application;

/** Before any screen, widget or alarm: crashes are kept to be reported. */
public class App extends Application {
    /** For what has no screen at hand (Net). */
    static App self;

    @Override
    public void onCreate() {
        super.onCreate();
        self = this;
        Reports.watchCrashes(this);
    }
}
