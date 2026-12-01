## Silage @VERSION@ — Linux and Windows

A tidier Home, collections everywhere, and watched movies that leave your
watchlist by themselves. If you have 0.5.0 or later, Silage offers it as
**Update ready** in the sidebar above Settings.

### What's new

- **A tidier Home.** Moving to a row brings the whole row into view below the banner, and rows fade under it instead of being cut off. Titles show under the poster you're on (Settings → Posters brings back every poster's), Continue Watching gets a thicker progress bar, and rows have a See all link beside their title.
- **A shorter sidebar.** More than three libraries fold under one **Libraries** entry, and Watchlist, Favorites, History, Collections and Downloads under **My stuff**.
- **Collections.** A title's page shows the collections it's in, and its studios and networks, under "Also in"; a studio or network opens every title from it. Home shows rows of collections where your server puts them.
- **Watched movies leave your watchlist.** Watch a movie to the credits or mark it watched and it comes off your watchlist; shows stay for their next episodes. Turn it off in Settings → Playback → Watched movies.
- **Skip buttons like Silo's.** Skip Intro, Skip Recap, Skip Credits and Next Episode stay up for 10 seconds, then come back with the player controls. Back hides them, and every intro, recap and credits section is marked on the seek bar.
- **Air dates for daily shows.** Episodes the server labels by date (sports and daily shows) show their air date instead of a season and episode number.
- **Up to date straight away.** Where you stopped is sent as playback ends, so Home and your other devices show it at once. Stopping a download in its end credits counts as watched.
- **Told why playback stopped.** When the server ends playback that was paused too long, or an administrator stops it, Silage says so instead of carrying on.
- **Smaller things.** Press D to compare experimental Dolby Vision with its base layer, and on Linux, turn off hardware video decoding in Settings → Video if video shows green or distorted colors.

**Upgrading from 0.4.x.** Windows: install `Silage-Setup.exe` once and sign in again; the old portable folder can then be deleted. Linux: run the one-command installer below once; updates then arrive with normal system updates.

### Experimental Dolby Vision limitations

This is not a certified or complete Dolby Vision implementation. The current
renderer processes reshaping, FEL residuals and some brightness metadata, but
does not implement Dolby L2/L8 creative trims. The helper sends a fixed signaling
packet. Full tone-mapping/color accuracy and LLDV versus TV-led transport remain
unverified. A monitor DV mode switch is not proof of those properties.

The bundled Linux renderer targets the tested Arch/CachyOS FFmpeg ABI. If its
native libraries cannot load, the app uses the distribution's libmpv instead;
older runtimes may omit Profile 7 enhancement processing and retain normal HDR.
Experimental DV is disabled by default. No separate helper download or custom
compositor is needed. See [setup and validation status](https://github.com/evman/silage/blob/v@VERSION@/docs/DOLBY_VISION.md).

Linux retains native Wayland/Vulkan HDR playback. Windows currently tone-maps HDR
to SDR. Server features depend on your Silo server's capabilities and profile
permissions. TV sign-in is not included.

### Windows 10/11 x64

[Download Silage-Setup.exe](https://github.com/evman/silage/releases/download/v@VERSION@/Silage-Setup.exe) and run it. It installs per user with no
administrator access and no wizard, then starts Silage. No Java or mpv installation
is needed. The portable EXE and ZIP are no longer published: install once, sign in
again, and delete the old portable folder.

The Windows build is unsigned, so SmartScreen may show a first-run warning.
See [Windows instructions](https://github.com/evman/silage/blob/v@VERSION@/docs/WINDOWS.md).

### Linux

**Automatic installer** (adds the signed repository; run it once if you installed Silage before 0.5.0):
```sh
curl -fsSL https://raw.githubusercontent.com/evman/silage/main/install.sh | sh
```

To add a repository by hand (apt, dnf or pacman), see [LINUX.md](https://github.com/evman/silage/blob/v@VERSION@/docs/LINUX.md#install).
For full H.264/HEVC support on Fedora, install FFmpeg from [RPM Fusion](https://rpmfusion.org/Howto/Multimedia).

**Other distributions:** extract `silage-linux-x86_64.tar.gz`, then run the
included `install.sh` or launch `silage/bin/silage` directly.

Linux bundles Java and needs your distribution's libmpv 0.37+. Saved settings
remain in the XDG directories; sessions use the desktop keyring when available,
otherwise an owner-only file. Run `silage --check` to verify playback dependencies.
See [Linux instructions](https://github.com/evman/silage/blob/v@VERSION@/docs/LINUX.md).
The Linux download also includes the optional helper and private playback
libraries. Package installers include the helper's host dependencies. Users of the portable build need Python 3, pkexec/polkit, Intel GPU Tools and libdrm before enabling DV.
`silage-playback-runtime-sources.tar.gz` supplies the exact corresponding mpv and
libplacebo sources, licenses, applied patch, build instructions and runtime hashes.

Versioned and stable-named downloads contain the same builds. The signed `SHA256SUMS`
covers the Linux and Windows downloads. The attached `PKGBUILD` contains the
exact Linux tarball checksum for building the Arch package yourself.
