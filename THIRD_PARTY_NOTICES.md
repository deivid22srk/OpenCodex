# Third-party notices

## Codex (Apache-2.0)

The agent binary downloaded at runtime is built from
<https://github.com/openai/codex>, licensed under the Apache License 2.0
(<https://github.com/openai/codex/blob/main/LICENSE>).

Source: <https://github.com/openai/codex>

## PRoot (GPL-2.0-or-later)

PRoot is used to run the Debian rootfs without root. It is licensed under the
GNU General Public License, version 2 or later
(<https://github.com/proot-me/PRoot/blob/master/README.rst>).

Source: <https://github.com/proot-me/PRoot>
Android builds: <https://github.com/termux/termux-packages> and
<https://github.com/green-green-avk/build-proot-android>

When a proot binary is shipped in a release, this notice and an offer of the
corresponding source must accompany it. In the default build the app downloads
proot separately and does not bundle it in the APK.

## Debian (various licenses)

The rootfs is assembled with `debootstrap` from the Debian project. Individual
packages carry their own licenses; see `/usr/share/doc/*/copyright` inside the
rootfs. Source for each package: <https://sources.debian.org/>.

## Android / Kotlin dependencies

Jetpack Compose, Kotlin, Kotlin coroutines and kotlinx.serialization are
distributed under the Apache License 2.0 by Google/JetBrains.
See `https://developer.android.com/` and `https://kotlinlang.org/`.
