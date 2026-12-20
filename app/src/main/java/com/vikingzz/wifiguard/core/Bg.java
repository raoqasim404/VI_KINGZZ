package com.vikingzz.wifiguard.core;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * One background worker (all router traffic is serialised anyway - the ONT
 * allows a single web session) plus a main-thread poster.
 */
public final class Bg {

    public interface Callback<T> {
        void ok(T value);

        void fail(Exception e);
    }

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    public void run(Runnable r) {
        worker.execute(r);
    }

    public void ui(Runnable r) {
        main.post(r);
    }

    public <T> void deliver(final Callback<T> cb, final T value, final Exception error) {
        main.post(new Runnable() {
            @Override
            public void run() {
                if (error != null) {
                    cb.fail(error);
                } else {
                    cb.ok(value);
                }
            }
        });
    }
}
