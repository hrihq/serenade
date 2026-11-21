# v1.20 integration status

For the pending v1.24 release, see ../pos.md and README.md. GitHub Actions run
44874885993 succeeded for app commit 2a1cfd7: modern debug and both release APKs.
Backend-only follow-up 16b694b does not change the APK source. Migration 002 has
not been applied to the live project, and SQL/device checks remain pending.
The older observations below do not validate the new backend behavior.

- Project: https://vacfjpzztfghnrmoexdv.supabase.co
- Project URL and publishable key configured in Gradle and the Actions workflow.
- Owner reports anonymous sign-ins enabled and social.sql executed (2026-11-20).
- After enabling session network access, anonymous signup and authenticated profile,
  heartbeat, and feed RPCs passed against the deployed project. The verification
  profile was switched back to private after the check.
- Local release builds attempted for modern and legacy; blocked because JAVA_HOME
  is unset and java is not on PATH. No new APK was produced or published.
- GitHub authentication and network access now work; Git is installed.
- Next: build both release flavors in an environment with JDK 17/Android SDK,
  verify authenticated RPCs and two-device activity/ranking against this project,
  then test legacy playback on Android 10-12 before releasing.
