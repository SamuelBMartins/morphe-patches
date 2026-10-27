import app.template.extension.bankwir.BackupCrypto;
import java.io.Console;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Arrays;
import java.util.EnumSet;

public final class DecryptBankWirBackup {
    public static void main(String[] args) {
        if (args.length != 2 || System.console() == null) {
            System.err.println("Run in a terminal: java -jar bank-wir-backup.jar INPUT.wirenc OUTPUT.txt");
            System.exit(1);
        }
        char[] password = null;
        byte[] plaintext = null;
        Path output = Path.of(args[1]);
        boolean created = false;
        int status = 0;
        try {
            Path input = Path.of(args[0]);
            if (Files.size(input) > 16384) throw new IllegalArgumentException("Backup too large");
            Console console = System.console();
            password = console.readPassword("Backup password: ");
            if (password == null) throw new IllegalArgumentException("Password required");
            plaintext = BackupCrypto.decrypt(Files.readAllBytes(input), password);
            try (SeekableByteChannel file = Files.newByteChannel(output,
                    EnumSet.of(StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE),
                    PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")))) {
                created = true;
                ByteBuffer data = ByteBuffer.wrap(plaintext);
                while (data.hasRemaining()) file.write(data);
            }
            System.out.println("Saved authenticator URI to " + output + ". Import it into Bitwarden, then delete the plaintext file.");
        } catch (Exception e) {
            if (created) {
                try { Files.deleteIfExists(output); } catch (Exception ignored) { }
            }
            System.err.println("Decryption failed: check the password, backup, and output path (must not exist).");
            status = 1;
        } finally {
            if (password != null) Arrays.fill(password, '\0');
            if (plaintext != null) Arrays.fill(plaintext, (byte) 0);
        }
        if (status != 0) System.exit(status);
    }
}
