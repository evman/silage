<p align="center">
  <img src="docs/media/splash.gif" alt="Silage startup animation" width="720">
</p>

<h1 align="center">Silage</h1>

<p align="center">
  A fullscreen, couch-friendly desktop app for your <a href="https://siloserver.org">Silo</a> media server.<br>
  For Linux and Windows. Free and open source.
</p>

<p align="center">
  <a href="https://github.com/evman/silage/releases/latest/download/Silage-Setup.exe"><b>Download for Windows</b></a>
  &nbsp;·&nbsp;
  <a href="#linux"><b>Install on Linux</b></a>
  &nbsp;·&nbsp;
  <a href="CHANGELOG.md">What's new</a>
  &nbsp;·&nbsp;
  <a href="#support-silage">Support Silage</a>
</p>

<p align="center">
  <img src="docs/media/home.png" alt="Silage home screen" width="900">
</p>

## Why Silage

- **Full quality, no transcoding.** Your files play as they are, through mpv with hardware decoding.
- **Real HDR on Linux.** True HDR output on KDE Plasma, plus [experimental Dolby Vision](docs/DOLBY_VISION.md).
- **Made for the couch.** Everything works with a remote or arrow keys, Enter and Esc.
- **Everything you use in Silo.** Libraries, collections, watchlist, ratings, profiles, requests, notifications, subtitles, Up next, Skip Intro and Watch Party.
- **Watch offline.** Download titles, episodes or whole seasons, where your server allows it.
- **Updates itself.** New versions are signature-checked and installed with one click.

## Install

### Windows

[Download **Silage-Setup.exe**](https://github.com/evman/silage/releases/latest/download/Silage-Setup.exe) and run it. Silage installs in seconds without administrator access and adds itself to the Start menu and desktop. Windows 10 and 11 (x64).

Or install it from PowerShell with one command:

```powershell
irm https://raw.githubusercontent.com/evman/silage/main/install.ps1 | iex
```

Either way, Silage keeps itself up to date.

### Linux

One command adds the Silage repository for your distro and installs it:

```sh
curl -fsSL https://raw.githubusercontent.com/evman/silage/main/install.sh | sh
```

Works on Ubuntu 24.04+, Debian 13, Fedora 40+ and Arch Linux. Updates then arrive with your normal system updates. Prefer to set the repository up yourself, or use another distro? See [LINUX.md](docs/LINUX.md#install).

Keep **mpv 0.37 or newer** installed from your distro. On first launch, enter your Silo server's address and sign in.

### Fullscreen or a window

Silage is made for fullscreen, and that's the best experience: it's what HDR and Dolby Vision
need, and what the remote-style controls are designed around.  Silage opens fullscreen on both
Windows and Linux.

To use it in a window instead, press **F11** at any time (or **F** while a video plays) to switch
between fullscreen and a window. To choose how Silage opens, go to **Settings → Interface → Window**
and pick **Normal window** or **Fullscreen**.

> **Upgrading from 0.4 or earlier?** On Windows, install Silage-Setup.exe and sign in again; the old portable folder can then be deleted. On Linux, run the command above once to switch to the repository.

## Updates

When a new version is ready, **Update ready** appears in the sidebar, never during playback. Select it to install and restart. You can turn automatic updates off under **Settings → About**.

## Discord status

Silage can show what you're watching on your Discord profile, with a progress bar, while the
Discord app is open on the same computer. It's off until you turn it on in
**Settings → Playback → Discord status**, since your Discord friends can see it. Trailers never
show. **Cover art on Discord** adds the title's poster; Discord loads it from your server, so it
needs a server reachable from the internet over HTTPS, and Discord sees your server's address.

## Controls

| Key | Browsing | Playing |
|---|---|---|
| Arrows | Move around | Skip 10 s, or move between controls |
| Enter | Open | Show controls / press the focused control |
| Space | — | Play / pause |
| Esc / Backspace | Back; on the home page, Esc asks to quit | Close a menu, then leave the player |
| I | — | Playback info (C copies it to the clipboard) |
| D | — | Dolby Vision off / on, to compare it with HDR10 |
| F11 | Fullscreen / window | Fullscreen / window (F too) |
| Ctrl + / − / 0 | Interface size | — |
| Ctrl Q | Quit Silage | Quit Silage |

Media keys work too, and on Windows the system's media overlay shows what's playing with its buttons. The taskbar thumbnail has play controls, and the icon shows the position.

On a text box, a controller's A opens an on-screen keyboard.

**Game controllers** work on the pages and in the player, with Xbox and PlayStation pads on Windows and Linux:

| Button | Browsing | Playing |
|---|---|---|
| D-pad / left stick | Move around | Skip 10 s, or move between controls |
| A / Cross | Open | Press the focused control |
| B / Circle | Back | Close a menu, then leave the player |
| X / Square, Menu / Options | — | Play / pause |
| Y / Triangle | Search | Next subtitle track |
| Bumpers | — | Skip 10 s |
| Triggers | — | Volume |
| View / Create | — | Playback info |

## Help

- **Something not working?** [Open an issue](https://github.com/evman/silage/issues) and attach the logs from the folder shown in **Settings → About**.
- **Platform details:** [Linux](docs/LINUX.md) · [Windows](docs/WINDOWS.md) · [Dolby Vision](docs/DOLBY_VISION.md)
- **Building or contributing:** [CONTRIBUTING.md](CONTRIBUTING.md)

## Support Silage

Silage is free, and always will be. The next step is bringing it to more of your screens:
**macOS, iPhone, iPad and Apple TV** need an Apple Developer account ($99 a year), and
**Android and Android TV** need a Google Play account ($25 once).
If Silage is useful to you, [sponsoring it on GitHub](https://github.com/sponsors/evman) helps
pay for both. GitHub takes no fee.

<a href="https://github.com/sponsors/evman"><img src="https://raw.githubusercontent.com/evman/silage/sponsor-progress/progress.svg" alt="Sponsor progress towards the Apple Developer and Google Play accounts" width="460"></a>

## License

Silage is free software under the [GNU AGPL v3.0 or later](LICENSE). Its `shared` module comes from Silo's open-source [Android client](https://github.com/Silo-Server), also AGPL-3.0.

Silage is an unofficial client, not affiliated with or endorsed by the Silo project. *Silo* and the Silo logo are trademarks of Silo Media L.L.C.
