package com.moh.mawaqithome;

import android.app.Application;

/** First code of the process, also for alarms and services: the language has to be known before any text is made. */
public class App extends Application {
    @Override public void onCreate() {
        super.onCreate();
        I18n.init(this);
    }
}
