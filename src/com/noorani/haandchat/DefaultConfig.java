package com.noorani.haandchat;

/**
 * Embedded default Firebase connection (client config JSON).
 *
 * This committed copy is an EMPTY placeholder so the public source contains
 * no project values. When a local, gitignored private-default-config.json
 * exists, build.sh generates a replacement DefaultConfig.java under build/
 * with that JSON embedded, and the app then opens already connected
 * (straight to account creation/login, no paste screen).
 */
public final class DefaultConfig {
    private DefaultConfig() {}

    /** firebaseConfig JSON, or "" when built from public source only. */
    public static final String JSON = "";
}
