# Unlock FX (Android 8+)

Plays a visual effect right after the phone is unlocked. Two styles, 21 effects each, including a sticky liquid:
**side sensor** (from the edge) and **in-screen** (from a point near the bottom).

Android does not tell apps when the fingerprint sensor is touched, so the effect starts at
unlock (by fingerprint, face or code). It needs "Display over other apps" and keeps a small
background service running.

The APK is built by GitHub Actions: Actions > Build APK > download `UnlockFX-apk`.

**Always on** is an optional accessibility service that works without the app staying open.
It requests no events and cannot read window content.
