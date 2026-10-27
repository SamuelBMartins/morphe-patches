package app.template.extension.bankwir;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

public final class BackupCrypto {
    private static final byte[] MAGIC = "WIRTOTP1".getBytes(StandardCharsets.US_ASCII);
    private static final int HEADER_SIZE = 8 + 16 + 12;

    private BackupCrypto() {}

    public static byte[] encrypt(byte[] plaintext, char[] password) throws GeneralSecurityException {
        byte[] header = new byte[HEADER_SIZE];
        new SecureRandom().nextBytes(header);
        System.arraycopy(MAGIC, 0, header, 0, MAGIC.length);
        byte[] encrypted = crypt(Cipher.ENCRYPT_MODE, plaintext, password, header);
        byte[] result = Arrays.copyOf(header, header.length + encrypted.length);
        System.arraycopy(encrypted, 0, result, header.length, encrypted.length);
        return result;
    }

    public static byte[] decrypt(byte[] backup, char[] password) throws GeneralSecurityException {
        if (backup.length < HEADER_SIZE + 16 || backup.length > 16384
                || !Arrays.equals(MAGIC, Arrays.copyOf(backup, MAGIC.length))) {
            throw new GeneralSecurityException("Invalid backup format");
        }
        return crypt(Cipher.DECRYPT_MODE, Arrays.copyOfRange(backup, HEADER_SIZE, backup.length),
                password, Arrays.copyOf(backup, HEADER_SIZE));
    }

    private static byte[] crypt(int mode, byte[] input, char[] password, byte[] header)
            throws GeneralSecurityException {
        PBEKeySpec spec = new PBEKeySpec(password, Arrays.copyOfRange(header, 8, 24), 600000, 256);
        byte[] key = null;
        try {
            key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(mode, new SecretKeySpec(key, "AES"),
                    new GCMParameterSpec(128, Arrays.copyOfRange(header, 24, HEADER_SIZE)));
            cipher.updateAAD(header);
            return cipher.doFinal(input);
        } finally {
            spec.clearPassword();
            if (key != null) Arrays.fill(key, (byte) 0);
        }
    }

    public static String totpUri(byte[] secret) {
        // The SDK hashes the string's raw bytes, rather than Base32-decoding the string.
        String alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
        StringBuilder base32 = new StringBuilder();
        int buffer = 0;
        int bits = 0;
        for (byte value : secret) {
            buffer = (buffer << 8) | (value & 255);
            bits += 8;
            while (bits >= 5) {
                bits -= 5;
                base32.append(alphabet.charAt((buffer >>> bits) & 31));
            }
        }
        if (bits != 0) base32.append(alphabet.charAt((buffer << (5 - bits)) & 31));
        return "otpauth://totp/Bank%20WIR:exported-account?secret=" + base32
                + "&issuer=Bank%20WIR&algorithm=SHA1&digits=6&period=30";
    }
}
