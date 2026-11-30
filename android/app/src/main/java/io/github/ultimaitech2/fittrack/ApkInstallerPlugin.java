package io.github.ultimaitech2.fittrack;

import android.content.Intent;
import android.net.Uri;
import androidx.core.content.FileProvider;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.io.File;

/**
 * Hands a downloaded update to Android's own installer. Android shows its
 * confirmation prompt and checks that the file is signed with the same key as
 * the installed app, so this plugin decides nothing itself.
 */
@CapacitorPlugin(name = "ApkInstaller")
public class ApkInstallerPlugin extends Plugin {

    private static final String APK_MIME = "application/vnd.android.package-archive";

    @PluginMethod
    public void install(PluginCall call) {
        String path = call.getString("path");
        if (path == null || path.isEmpty()) {
            call.reject("path is required");
            return;
        }
        try {
            // Accepts a plain path or a file:// address.
            String rawPath = Uri.parse(path).getPath();
            File target = new File(rawPath == null ? path : rawPath).getCanonicalFile();
            File cache = getContext().getCacheDir().getCanonicalFile();
            // Only files the app itself downloaded into its private cache.
            boolean insideCache = target.getPath().startsWith(cache.getPath() + File.separator);
            if (!insideCache || !target.isFile()) {
                call.reject("Update file not found");
                return;
            }
            Uri uri = FileProvider.getUriForFile(getContext(), getContext().getPackageName() + ".fileprovider", target);
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, APK_MIME);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(intent);
            call.resolve();
        } catch (Exception e) {
            call.reject("Could not open the installer", e);
        }
    }
}
