package app.template.extension.bankwir;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.net.Uri;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.text.InputType;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;
import java.io.IOException;
import java.io.OutputStream;
import java.lang.ref.WeakReference;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicBoolean;

@SuppressWarnings("unused")
public final class EncryptedTotpExport {
    private static volatile WeakReference<Activity> currentActivity = new WeakReference<>(null);
    private static final AtomicBoolean offered = new AtomicBoolean();

    private EncryptedTotpExport() {}

    public static void attach(Activity activity) {
        currentActivity = new WeakReference<>(activity);
    }

    public static void offer(String secret) {
        Activity activity = currentActivity.get();
        if (activity == null || activity.isFinishing() || activity.isDestroyed()
                || !offered.compareAndSet(false, true)) return;
        byte[] key = secret.getBytes(StandardCharsets.UTF_8);
        new Handler(Looper.getMainLooper()).post(() -> {
            if (activity.isFinishing() || activity.isDestroyed()) {
                Arrays.fill(key, (byte) 0);
                offered.set(false);
                return;
            }
            try {
                prompt(activity, key);
            } catch (RuntimeException e) {
                Arrays.fill(key, (byte) 0);
                offered.set(false);
                message(activity, "Could not open encrypted export. Restart the app to retry.");
            }
        });
    }

    private static EditText passwordField(Activity activity, String hint) {
        EditText field = new EditText(activity);
        field.setHint(hint);
        field.setSingleLine(true);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        field.setImeOptions(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        field.setImportantForAutofill(EditText.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        field.setFilterTouchesWhenObscured(true);
        return field;
    }

    private static void prompt(Activity activity, byte[] secret) {
        EditText password = passwordField(activity, "Backup password (at least 16 characters)");
        EditText confirmation = passwordField(activity, "Repeat backup password");
        LinearLayout fields = new LinearLayout(activity);
        fields.setOrientation(LinearLayout.VERTICAL);
        int padding = (int) (24 * activity.getResources().getDisplayMetrics().density);
        fields.setPadding(padding, 0, padding, 0);
        fields.addView(password);
        fields.addView(confirmation);
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle("Export encrypted TOTP backup")
                .setMessage("Save this account's authenticator to Downloads. Choose a strong, unique "
                        + "backup password. This is not your banking password. "
                        + "The export cannot be recovered without it. Cancel and restart the app to retry.")
                .setView(fields)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Encrypt and save", null)
                .create();
        dialog.setOnDismissListener(ignored -> {
            password.getText().clear();
            confirmation.getText().clear();
            Arrays.fill(secret, (byte) 0);
        });
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(view -> {
                    char[] pass = new char[password.length()];
                    char[] repeated = new char[confirmation.length()];
                    password.getText().getChars(0, pass.length, pass, 0);
                    confirmation.getText().getChars(0, repeated.length, repeated, 0);
                    boolean valid = pass.length >= 16 && Arrays.equals(pass, repeated);
                    Arrays.fill(repeated, '\0');
                    if (!valid) {
                        Arrays.fill(pass, '\0');
                        confirmation.setError("Passwords must match and contain at least 16 characters");
                        return;
                    }
                    byte[] copy = secret.clone();
                    dialog.dismiss();
                    message(activity, "Encrypting backup…");
                    new Thread(() -> save(activity, copy, pass), "wir-encrypted-export").start();
                }));
        dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialog.show();
    }

    private static void save(Activity activity, byte[] secret, char[] password) {
        ContentResolver resolver = activity.getApplicationContext().getContentResolver();
        Uri uri = null;
        byte[] plaintext = null;
        try {
            plaintext = BackupCrypto.totpUri(secret).getBytes(StandardCharsets.UTF_8);
            byte[] encrypted = BackupCrypto.encrypt(plaintext, password);
            String filename = "bank-wir-totp-" + System.currentTimeMillis() + ".wirenc";
            ContentValues values = new ContentValues();
            values.put(MediaStore.MediaColumns.DISPLAY_NAME, filename);
            values.put(MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream");
            values.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
            values.put(MediaStore.MediaColumns.IS_PENDING, 1);
            uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
            if (uri == null) throw new IOException("Cannot create backup");
            try (OutputStream output = resolver.openOutputStream(uri, "w")) {
                if (output == null) throw new IOException("Cannot open backup");
                output.write(encrypted);
            }
            values.clear();
            values.put(MediaStore.MediaColumns.IS_PENDING, 0);
            if (resolver.update(uri, values, null, null) != 1) throw new IOException("Cannot finish backup");
            message(activity, "Encrypted backup saved to Downloads/" + filename);
        } catch (Exception e) {
            if (uri != null) {
                try { resolver.delete(uri, null, null); } catch (Exception ignored) { }
            }
            message(activity, "Backup failed. Restart the app and display the passcode to retry.");
        } finally {
            Arrays.fill(secret, (byte) 0);
            Arrays.fill(password, '\0');
            if (plaintext != null) Arrays.fill(plaintext, (byte) 0);
        }
    }

    private static void message(Activity activity, String text) {
        new Handler(Looper.getMainLooper()).post(() ->
                Toast.makeText(activity.getApplicationContext(), text, Toast.LENGTH_LONG).show());
    }
}
