package com.socialpath.desktop.settings;

import com.sun.jna.Platform;
import com.sun.jna.platform.win32.Crypt32Util;

/** Makes a saved token useless to others who get hold of the file. */
interface TokenProtection {

    byte[] protect(byte[] data);

    byte[] unprotect(byte[] data);

    /**
     * What this system offers: on Windows the data is encrypted for the
     * current Windows user; elsewhere the file's permissions guard it.
     * @return the protection
     */
    static TokenProtection ofSystem() {
        return Platform.isWindows() ? new WindowsUser() : new None();
    }

    /** Encryption with the key Windows keeps for the user (DPAPI). */
    final class WindowsUser implements TokenProtection {

        @Override
        public byte[] protect(byte[] data) {
            return Crypt32Util.cryptProtectData(data);
        }

        @Override
        public byte[] unprotect(byte[] data) {
            return Crypt32Util.cryptUnprotectData(data);
        }
    }

    /** Leaves the data as it is. */
    final class None implements TokenProtection {

        @Override
        public byte[] protect(byte[] data) {
            return data;
        }

        @Override
        public byte[] unprotect(byte[] data) {
            return data;
        }
    }
}
