package git.artdeell.voidlauncher.net;

import java.io.IOException;

/** Raised when a downloaded file does not match its trusted SHA-1 checksum. */
public class VoidVerificationException extends IOException {
    public VoidVerificationException(String message) {
        super(message);
    }
}
