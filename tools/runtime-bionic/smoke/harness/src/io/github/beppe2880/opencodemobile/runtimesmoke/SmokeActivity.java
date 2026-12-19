package io.github.beppe2880.opencodemobile.runtimesmoke;

import android.app.Activity;
import android.content.res.AssetManager;
import android.os.Bundle;
import android.util.Log;
import android.widget.TextView;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** Extracts the payload assets and runs the smoke script under this app's UID; output goes to files/smoke.out. */
public class SmokeActivity extends Activity {
    private static final String TAG = "RuntimeSmoke";

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        TextView view = new TextView(this);
        view.setText("Running runtime smoke test");
        setContentView(view);
        new Thread(this::run, "runtime-smoke").start();
    }

    private void run() {
        File files = getFilesDir();
        File done = new File(files, "smoke.done");
        done.delete();
        int code = -1;
        try {
            File runtime = new File(files, "runtime");
            File smoke = new File(files, "smoke-scripts");
            delete(runtime);
            delete(smoke);
            long started = System.currentTimeMillis();
            copy(getAssets(), "runtime", runtime);
            copy(getAssets(), "smoke", smoke);
            Log.i(TAG, "assets extracted in " + (System.currentTimeMillis() - started) + " ms");
            ProcessBuilder builder = new ProcessBuilder(
                    "/system/bin/sh",
                    new File(smoke, "device-run.sh").getPath(),
                    new File(files, "smoke").getPath(),
                    getApplicationInfo().nativeLibraryDir,
                    runtime.getPath(),
                    new File(smoke, "smoke.js").getPath());
            builder.redirectErrorStream(true);
            builder.redirectOutput(new File(files, "smoke.out"));
            code = builder.start().waitFor();
        } catch (Exception error) {
            Log.e(TAG, "smoke run failed", error);
        }
        Log.i(TAG, "smoke exit " + code);
        try (OutputStream out = new FileOutputStream(done)) {
            out.write(String.valueOf(code).getBytes());
        } catch (IOException error) {
            Log.e(TAG, "cannot write marker", error);
        }
    }

    private static void copy(AssetManager assets, String path, File target) throws IOException {
        String[] children = assets.list(path);
        if (children != null && children.length > 0) {
            target.mkdirs();
            for (String child : children) copy(assets, path + "/" + child, new File(target, child));
            return;
        }
        try (InputStream in = assets.open(path); OutputStream out = new FileOutputStream(target)) {
            byte[] buffer = new byte[65536];
            int read;
            while ((read = in.read(buffer)) > 0) out.write(buffer, 0, read);
        }
    }

    private static void delete(File file) {
        File[] children = file.listFiles();
        if (children != null) for (File child : children) delete(child);
        file.delete();
    }
}
