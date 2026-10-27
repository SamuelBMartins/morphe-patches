import app.template.extension.bankwir.BackupCrypto;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

public final class BankWirBackupCheck {
    public static void main(String[] args) throws Exception {
        String[] input = {"", "f", "fo", "foo", "foob", "fooba", "foobar"};
        String[] expected = {"", "MY", "MZXQ", "MZXW6", "MZXW6YQ", "MZXW6YTB", "MZXW6YTBOI"};
        for (int i = 0; i < input.length; i++) {
            String uri = BackupCrypto.totpUri(input[i].getBytes(StandardCharsets.US_ASCII));
            check(uri.contains("?secret=" + expected[i] + "&"), "RFC 4648 Base32 vector " + i);
        }
        byte[] seed = "12345678901234567890".getBytes(StandardCharsets.US_ASCII);
        String uri = BackupCrypto.totpUri(seed);
        check(uri.contains("secret=GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ&"), "TOTP seed encoding");
        check(uri.endsWith("algorithm=SHA1&digits=6&period=30"), "TOTP parameters");
        Mac mac = Mac.getInstance("HmacSHA1");
        mac.init(new SecretKeySpec(seed, "RAW"));
        byte[] hash = mac.doFinal(ByteBuffer.allocate(8).putLong(59 / 30).array());
        int offset = hash[hash.length - 1] & 15;
        int code = (ByteBuffer.wrap(hash, offset, 4).getInt() & 0x7fffffff) % 1000000;
        check(code == 287082, "RFC 6238 SHA1 at 59 seconds, truncated to six digits");

        char[] password = "synthetic test password only".toCharArray();
        byte[] plaintext = uri.getBytes(StandardCharsets.UTF_8);
        byte[] backup = BackupCrypto.encrypt(plaintext, password);
        check(Arrays.equals(plaintext, BackupCrypto.decrypt(backup, password)), "Encrypted round trip");
        check(!Arrays.equals(backup, BackupCrypto.encrypt(plaintext, password)), "Random salt and nonce");
        rejects(backup, "wrong password".toCharArray());
        byte[] modified = backup.clone();
        modified[modified.length - 1] ^= 1;
        rejects(modified, password);
        modified = backup.clone();
        modified[8] ^= 1;
        rejects(modified, password);
        rejects(new byte[12], password);
        modified = backup.clone();
        modified[0] ^= 1;
        rejects(modified, password);
        System.out.println("Passed Base32, TOTP vector, encryption, wrong-password, tampering and format checks.");
    }

    private static void rejects(byte[] backup, char[] password) throws Exception {
        try {
            BackupCrypto.decrypt(backup, password);
        } catch (GeneralSecurityException expected) {
            return;
        }
        throw new AssertionError("Invalid backup/password was accepted");
    }

    private static void check(boolean valid, String message) {
        if (!valid) throw new AssertionError(message);
    }
}
