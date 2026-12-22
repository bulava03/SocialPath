#!/bin/sh
# Builds SocialPath Desktop for the system it runs on, with its own Java
# runtime inside: a .deb package on Linux (needs dpkg-deb and fakeroot), a
# .dmg image on macOS. The result is in desktop/target/installer. Needs JDK 21.
#
#   build.sh [address of the SocialPath server the program will work with]
set -eu
cd "$(dirname "$0")/.."

../mvnw --batch-mode -f pom.xml clean package ${1:+"-Dsocialpath.server=$1"}

version=$(sed -n 's:^    <version>\(.*\)</version>$:\1:p' pom.xml)
set -- --app-version "$version" --main-jar "socialpath-desktop-$version.jar"
case "$(uname -s)" in
    Darwin)
        set -- "$@" --type dmg --icon packaging/icon.icns --mac-package-identifier com.socialpath.desktop
        ;;
    *)
        # JavaFX unpacks its libraries at run time, so jpackage does not see
        # what they need: GTK, sound and, for videos, FFmpeg. JavaFX knows its
        # versions up to 60; with a newer one videos open in another player.
        needs="libgtk-3-0t64 | libgtk-3-0, libgl1, libasound2t64 | libasound2"
        needs="$needs, libavformat60 | libavformat59 | libavformat58 | ffmpeg"
        set -- "$@" --type deb --icon src/main/resources/com/socialpath/desktop/icon-256.png \
            --linux-package-name socialpath --linux-shortcut --linux-menu-group Network \
            --resource-dir packaging/linux \
            --linux-package-deps "$needs"
        ;;
esac
"${JAVA_HOME:+$JAVA_HOME/bin/}jpackage" @packaging/options.txt "$@"
