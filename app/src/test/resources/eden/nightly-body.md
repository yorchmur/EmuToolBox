Nightly build of commit [`ef22d01ad2`](https://git.eden-emu.dev/eden-emu/eden/compare/1cd2ecd562..ef22d01ad266118edfd67c7e04a07e4f019023a8).

## Changelog

- [cmake] fix: Fix cross-compiling for Android on Windows (#4812) [`ef22d01ad2`](https://git.eden-emu.dev/eden-emu/eden/commit/ef22d01ad266118edfd67c7e04a07e4f019023a8)
  - PR #[4812](https://git.eden-emu.dev/eden-emu/eden/pulls/4812) merged on 2026-11-29 by Mike22


# Packages

## Targets

Each build is optimized for a specific architecture and uses a specific compiler.

- **aarch64/arm64**: For devices that use the armv8-a instruction set; e.g. Snapdragon X, all Android devices, and Apple Silicon Macs.
- **amd64**: For devices that use the amd64 (aka x86_64) instruction set; this is exclusively used by Intel and AMD CPUs and is only found on desktops.
- **v3**: For devices that use the x86_64-v3 instruction set or newer; this is found on Ryzen, Intel 4th Generation (Haswell), and newer.

### PGO

PGO builds usually perform ~10-30% better than standard builds, and are thus generally recommended for all users.

## Linux

Linux packages are distributed via AppImage.
[zsync](https://zsync.moria.org.uk/) files are provided for easier updating, such as via
[AM](https://github.com/ivan-hc/AM).

| Build Type | Standard | PGO (Recommended) | Notes |
|------------|----------|-----------|-------|
| amd64 | [Standard AppImage](https://nightly.eden-emu.dev/v1795995219.ef22d01ad2/Eden-Linux-ef22d01ad2-amd64-gcc-standard.AppImage) ([zsync](https://nightly.eden-emu.dev/v1795995219.ef22d01ad2/Eden-Linux-amd64-gcc-standard.AppImage.zsync)) | [PGO AppImage](https://nightly.eden-emu.dev/v1795995219.ef22d01ad2/Eden-Linux-ef22d01ad2-amd64-clang-pgo.AppImage) ([zsync](https://nightly.eden-emu.dev/v1795995219.ef22d01ad2/Eden-Linux-amd64-clang-pgo.AppImage.zsync)) |  |
| Legacy amd64 | [Standard AppImage](https://nightly.eden-emu.dev/v1795995219.ef22d01ad2/Eden-Linux-ef22d01ad2-legacy-gcc-standard.AppImage) ([zsync](https://nightly.eden-emu.dev/v1795995219.ef22d01ad2/Eden-Linux-legacy-gcc-standard.AppImage.zsync)) | [PGO AppImage](https://nightly.eden-emu.dev/v1795995219.ef22d01ad2/Eden-Linux-ef22d01ad2-legacy-clang-pgo.AppImage) ([zsync](https://nightly.eden-emu.dev/v1795995219.ef22d01ad2/Eden-Linux-legacy-clang-pgo.AppImage.zsync)) | Pre-Ryzen or Haswell CPUs (expect sadness) |
| Steam Deck | [Standard AppImage](https://nightly.eden-emu.dev/v1795995219.ef22d01ad2/Eden-Linux-ef22d01ad2-steamdeck-gcc-standard.AppImage) ([zsync](https://nightly.eden-emu.dev/v1795995219.ef22d01ad2/Eden-Linux-steamdeck-gcc-standard.AppImage.zsync)) | [PGO AppImage](https://nightly.eden-emu.dev/v1795995219.ef22d01ad2/Eden-Linux-ef22d01ad2-steamdeck-clang-pgo.AppImage) ([zsync](https://nightly.eden-emu.dev/v1795995219.ef22d01ad2/Eden-Linux-steamdeck-clang-pgo.AppImage.zsync)) | Zen 2 |
| Zen 4 | [Standard AppImage](https://nightly.eden-emu.dev/v1795995219.ef22d01ad2/Eden-Linux-ef22d01ad2-rog-ally-gcc-standard.AppImage) ([zsync](https://nightly.eden-emu.dev/v1795995219.ef22d01ad2/Eden-Linux-rog-ally-gcc-standard.AppImage.zsync)) | [PGO AppImage](https://nightly.eden-emu.dev/v1795995219.ef22d01ad2/Eden-Linux-ef22d01ad2-rog-ally-clang-pgo.AppImage) ([zsync](https://nightly.eden-emu.dev/v1795995219.ef22d01ad2/Eden-Linux-rog-ally-clang-pgo.AppImage.zsync)) | Zen 4 (AMD Z1/Z2, ROG Ally X, Legion Go S) |
| ARM (aarch64) | [Standard AppImage](https://nightly.eden-emu.dev/v1795995219.ef22d01ad2/Eden-Linux-ef22d01ad2-aarch64-gcc-standard.AppImage) ([zsync](https://nightly.eden-emu.dev/v1795995219.ef22d01ad2/Eden-Linux-aarch64-gcc-standard.AppImage.zsync)) | [PGO AppImage](https://nightly.eden-emu.dev/v1795995219.ef22d01ad2/Eden-Linux-ef22d01ad2-aarch64-clang-pgo.AppImage) ([zsync](https://nightly.eden-emu.dev/v1795995219.ef22d01ad2/Eden-Linux-aarch64-clang-pgo.AppImage.zsync)) |  |

## Windows

Windows packages are in-place zip files. Setup files are soon to come.

| Build Type | Standard | PGO (Recommended) | Notes |
|------------|----------|-------------------|-------|
| amd64/x86_64 (MSVC) | [MSVC zip](https://nightly.eden-emu.dev/v1795995219.ef22d01ad2/Eden-Windows-ef22d01ad2-amd64-msvc-standard.zip) |  | Use if you encounter graphical issues on other builds (e.g. Pokemon Scarlet & Violet) |
| amd64/x86_64 v3 | [Standard zip](https://nightly.eden-emu.dev/v1795995219.ef22d01ad2/Eden-Windows-ef22d01ad2-amd64-gcc-standard.zip) | [PGO zip](https://nightly.eden-emu.dev/v1795995219.ef22d01ad2/Eden-Windows-ef22d01ad2-amd64-clang-pgo.zip) | Built with MinGW. Requires Ryzen, 4th gen Intel, or newer |
| Zen 4 | [Standard zip](https://nightly.eden-emu.dev/v1795995219.ef22d01ad2/Eden-Windows-ef22d01ad2-rog-ally-gcc-standard.zip) | [PGO zip](https://nightly.eden-emu.dev/v1795995219.ef22d01ad2/Eden-Windows-ef22d01ad2-rog-ally-clang-pgo.zip) | Requires Zen 4 or newer (e.g. ROG Ally X, Legion Go S). Incompatible with Intel |
| aarch64/arm64 | [Standard zip](https://nightly.eden-emu.dev/v1795995219.ef22d01ad2/Eden-Windows-ef22d01ad2-arm64-clang-standard.zip) | [PGO zip](https://nightly.eden-emu.dev/v1795995219.ef22d01ad2/Eden-Windows-ef22d01ad2-arm64-clang-pgo.zip) | Snapdragon devices |

## Android


| Build Type |  | Notes |
|------------|--|-------|
| Standard | [Standard APK](https://nightly.eden-emu.dev/v1795995219.ef22d01ad2/Eden-Android-ef22d01ad2-standard.apk) |  | The standard build. Most users should use this. |
| Genshin Spoof | [Genshin Spoof APK](https://nightly.eden-emu.dev/v1795995219.ef22d01ad2/Eden-Android-ef22d01ad2-optimized.apk) |  | Spoofs Eden as Genshin Impact, which may enable optimizations/frame generation on some flagship devices. |
| Legacy | [Legacy APK](https://nightly.eden-emu.dev/v1795995219.ef22d01ad2/Eden-Android-ef22d01ad2-legacy.apk) |  | For Snapdragon 865 and other unsupported chipsets |

## macOS

macOS comes in a DMG image. These builds are currently experimental, and you should expect major graphical glitches and crashes.
In order to run the app, you *may* need to go to System Settings -> Privacy & Security -> Security -> Allow untrusted app.

- [macOS DMG](https://nightly.eden-emu.dev/v1795995219.ef22d01ad2/Eden-macOS-ef22d01ad2.dmg)

## Torrent

A torrent containing all artifacts. To use this, simply download the torrent and import it into your
favorite torrent client (BitTorrent only!), and artifacts will be downloaded automatically.
- [Torrent](https://nightly.eden-emu.dev/v1795995219.ef22d01ad2/Eden-ef22d01ad2.torrent)
