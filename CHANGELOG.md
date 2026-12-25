# Changelog

All notable changes to OptiDroid are listed here, newest first.

## [1.8.0] - 2026-12-25

The biggest OptiDroid update so far: a completely new look, smarter handling of heat, two new languages and much more reliable detection of apps and Shizuku.

### ✨ New
- **Redesigned app**: a new dashboard built around the rocket scene, with new colors, typography and animations.
- **Simpler Shizuku setup**: three clear steps, an ADB command you can copy, and no waiting when Shizuku is already ready.
- **Pause when hot**: optimization pauses if the phone gets too hot and carries on by itself once it cools down (Android 10 and later).
- **Time left**: see an estimate of the remaining time during optimization.
- **Finish notification**: get told when optimization is done. You can turn it off in Settings.
- **Heat reminder**: a short note before each launch explains why the phone may get warm. You can hide it.
- **Activity log**: a dedicated screen, opened from Settings.
- **New languages**: Spanish, Brazilian Portuguese and European Portuguese, alongside English and Italian.
- **New app and notification icons**.

### 🔧 Improved
- Settings are reorganized, with answers to common questions. The bottom bar is gone.
- Apps are checked automatically on first launch, when you change mode and when your installed apps change.
- After a stop, the next run continues from where it left off instead of starting over.
- You can cancel a launch that is still starting.
- Text stays readable in split screen, and dialogs scale with the screen.

### 🐛 Fixed
- Installed apps are now found on devices with Secure Folder, a work profile or cloned apps.
- Renamed Shizuku versions and Shizako are now recognized.
- The Shizuku start command now works with Shizuku 13.6.
- Failed optimizations are no longer reported as successful.
- Packages without code no longer stay in the "to do" list forever.
- Apps optimized with the speed profile are no longer treated as fully compiled.
- Little-used apps are no longer counted twice at the end of a run.
- App status is now read correctly on Android 8.
- The first connection to Shizuku is more reliable, and errors are shown clearly.

## [1.7.0] - 2026-07-20

- Improved the layout of the activity card.
- Improved the settings screen code.

## [1.6.1] - 2026-07-17

- Fixed Shizuku not being recognized on some devices with Android 11 and later.

## [1.6.0] - 2026-03-08

- Improved layout and usability on big screens.
- Improved translations.
- Improved app performance.

## [1.5.0] - 2026-03-08

- Added an option to force optimization for every app.
- Added a tablet layout.
- Made app analysis and ADB commands faster.
- Fixed inconsistent behavior in full optimization mode.

## [1.0.1] - 2026-03-07

- Changed the version scheme to major, minor and patch.

[1.8.0]: https://github.com/androidexpert35/AppBooster/compare/v1.7.0-10700...v1.8.0-10800
[1.7.0]: https://github.com/androidexpert35/AppBooster/compare/v1.6.1-10601...v1.7.0-10700
[1.6.1]: https://github.com/androidexpert35/AppBooster/compare/v1.6.0-10600...v1.6.1-10601
[1.6.0]: https://github.com/androidexpert35/AppBooster/compare/v1.5.0-10500...v1.6.0-10600
[1.5.0]: https://github.com/androidexpert35/AppBooster/compare/v1.0.1-10001...v1.5.0-10500
[1.0.1]: https://github.com/androidexpert35/AppBooster/releases/tag/v1.0.1-10001
