# Serenade 1.20 community service

The Android integration uses Supabase Auth anonymous device accounts and Postgres RPCs.
No custom server, Google account integration, or Firebase configuration is required.
The project owner must create a Supabase project under their own account; this checkout
does not contain a deployed backend. Review current hosting quotas/pricing before enabling it.

## Activate

For an existing deployment, run `migrations/001_social_find_profiles.sql` in the
Supabase SQL editor to enable display-name search. Existing profiles and follows are preserved.

1. Create a Supabase project in https://supabase.com/dashboard.
2. Enable anonymous sign-ins in Authentication settings. The app calls `/auth/v1/signup`
   without an email/password. Apply suitable authentication rate limits for launch.
3. Run `social.sql` in the SQL editor once. Tables live in an unexposed private schema;
   access is only through authenticated RPCs. Do not expose `social_private` in Data API settings.
4. Copy the project HTTPS URL and publishable (or legacy anon) API key. Never use a
   secret or service-role key in the APK.
5. In GitHub repository Actions secrets, set `SERENADE_SOCIAL_URL` and
   `SERENADE_SOCIAL_KEY`. The build workflow forwards these to Gradle for both flavors.
   For local builds, set the same names in user Gradle properties or use `-P` arguments.
6. Build `:app:assembleLegacyRelease :app:assembleModernRelease` with JDK 17 and Android SDK.
   Open **Teman**, enter a display name, and enable sharing. Use **Cari teman** to find
   another opted-in profile by name, then tap **Ikuti**. The profile name is visible to
   users who follow it and in the weekly leaderboard; friend codes are no longer needed
   for the normal follow flow.

Without configuration, Teman shows that the service is not active. There are no fake
friends, fabricated rankings, or local statistics presented as online activity.

## Behavior

- Sharing is opt-in. Disabling it clears current activity immediately on the server
  after the request succeeds, hides the profile from the public ranking, and stops sync.
  Followed users can still see the profile's display name, but not its song.
- Following uses the display-name search and is one-way, not a mutual friend request.
  Names are not unique, so choose the matching profile from the results. The server still
  keeps an internal code for the selected profile and limits each device to 100 follows.
- Activity updates approximately every 15 seconds while playing or viewing the screen.
  It expires after 45 seconds without a heartbeat. Idle, closed screens stop polling.
  This is periodic live refresh, not a WebSocket subscription.
- Weekly global ranking shows the top 50 opted-in accounts, resets Monday 00:00 UTC,
  and counts elapsed audible playback while sharing is enabled. The server caps each
  contribution to 30 seconds and the time since the previous heartbeat. First heartbeat
  earns zero. Offline time is not backfilled. Short network gaps may lose listening time.
- Local audio titles and file/content URIs are never uploaded. Remote song IDs, titles,
  artists, display name, heartbeat timestamp, follows, and weekly totals are stored.
- Accounts are tied to app data on the device. Reinstall/clearing app data can lose the
  identity. This initial release has no account recovery, cross-device login, or abuse-proof
  ranking: a modified client/multiple accounts can still manipulate participation.

## Verification before release

This workspace has no JDK or Android device, so APK compilation and end-to-end cloud
testing must run after provisioning. Check both release flavors, including Android 10/12:

1. No config: Teman opens without crashes; normal playback stays available.
2. Two devices: opt in, search by display name, open the result and follow the profile,
   then play a remote song and observe it within 15–30 sec,
   tap play, stop following, and verify the feed is removed.
3. Pause/buffering: no new listening credit; after app termination, activity expires.
4. Private mode: current song and public ranking entry disappear. Local song URI/title
   never appears in the request payload. Re-enable and check the current week total.
5. Disable network/reconnect, refresh expired auth token, restart application, and verify
   recoverable error messages and stable device identity.
6. Unauthenticated calls must fail; direct table reads/writes must fail; large/negative
   credit and concurrent heartbeats must not exceed server time bounds.

Do not publish as a verified live feature until those checks pass on the deployed project.
