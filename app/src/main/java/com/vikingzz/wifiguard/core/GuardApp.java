package com.vikingzz.wifiguard.core;

import android.app.Application;

import com.vikingzz.wifiguard.router.GuardController;

/**
 * Process-wide wiring. Everything is created once, on the main thread.
 */
public class GuardApp extends Application {

    private static GuardApp instance;

    private Prefs prefs;
    private GuardLog log;
    private Bg bg;
    private GuardController controller;

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        prefs = new Prefs(this);
        log = new GuardLog();
        bg = new Bg();
        controller = new GuardController(prefs, log);
    }

    public static GuardApp get() {
        return instance;
    }

    public static Prefs prefs() {
        return instance.prefs;
    }

    public static GuardLog log() {
        return instance.log;
    }

    public static Bg bg() {
        return instance.bg;
    }

    public static GuardController controller() {
        return instance.controller;
    }
}
