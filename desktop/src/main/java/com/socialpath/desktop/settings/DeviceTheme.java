package com.socialpath.desktop.settings;

import com.sun.jna.Platform;
import com.sun.jna.platform.win32.Advapi32Util;
import com.sun.jna.platform.win32.Win32Exception;
import com.sun.jna.platform.win32.WinReg;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/** Whether the computer itself is set to dark windows. */
public final class DeviceTheme {

    private static final String WINDOWS_KEY = "Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize";

    private DeviceTheme() {
    }

    /**
     * Asks the system; it may take a moment, so not on the JavaFX thread.
     * @return true for dark, false for light and where the system does not say
     */
    public static boolean isDark() {
        if (Platform.isWindows()) {
            try {
                return Advapi32Util.registryGetIntValue(WinReg.HKEY_CURRENT_USER, WINDOWS_KEY, "AppsUseLightTheme") == 0;
            } catch (Win32Exception e) {
                return false;
            }
        }
        // Both print a word with "dark" in it when dark is on.
        return Platform.isMac() ? saysDark("defaults", "read", "-g", "AppleInterfaceStyle")
                : saysDark("gsettings", "get", "org.gnome.desktop.interface", "color-scheme");
    }

    private static boolean saysDark(String... command) {
        try {
            Process asked = new ProcessBuilder(command).redirectErrorStream(true).start();
            if (!asked.waitFor(2, TimeUnit.SECONDS)) {
                asked.destroyForcibly();
                return false;
            }
            String answer = new String(asked.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            return asked.exitValue() == 0 && answer.toLowerCase(Locale.ROOT).contains("dark");
        } catch (IOException e) {
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
