# Serenade 1.24 community service

The Android app uses Supabase anonymous device accounts and authenticated Postgres RPCs.
Keep social_private outside the exposed Data API schemas. Never ship database passwords
or service-role keys in either APK. Sharing activity remains optional.

## Existing deployments

Run these files in order in the Supabase SQL editor:

1. `migrations/001_social_find_profiles.sql` if name search is not installed yet.
2. `migrations/002_unique_names_lifetime_ranking.sql` for unique display names and lifetime ranking.
3. `migrations/003_listen_together.sql` for room creation, joining, and host playback sync.

The second migration preserves profiles, follows and every existing listening record.
It reserves names using lower(trim(name)), so `Heri`, `heri` and ` Heri ` conflict.
Reservations use a primary key and an atomic INSERT ON CONFLICT; simultaneous requests
cannot both acquire the same name. Saving your own name is allowed. Renaming releases
the previous reservation only after the new name has been acquired in the same transaction.

If old profiles already share a name, the migration assigns its reservation to the
profile with the lowest UUID. It does not silently rename or delete anybody. All
holders of a still-duplicated name must choose a different name when saving or
re-enabling sharing. A separate profile check keeps the old name unavailable even
after its reservation holder renames while another duplicate still uses it. They can
still disable sharing without renaming. The app displays `Nama sudah digunakan.
Silakan pilih nama lain.` when the server returns SOCIAL_NAME_TAKEN. A rejected save
leaves the existing name, activity-sharing setting and reservation intact.

Updating the APK alone does not install this server migration. Until it is applied,
the previous server behavior still applies. The migration is safe to apply again.

## New deployments

1. Create a Supabase project and enable anonymous sign-ins in Authentication settings.
2. Run `social.sql` once. It includes name search, unique names and lifetime ranking.
3. Set repository Actions secrets SERENADE_SOCIAL_URL and SERENADE_SOCIAL_KEY using
   the project HTTPS URL and publishable key.
4. Build the separate modern and legacy APKs through GitHub Actions. Do not build or
   test locally. Open Teman, choose a unique display name in Profil saya, then enable sharing.

## Behavior

- Disabling sharing clears current track details, hides the profile from discovery
  and ranking, and stops activity sync. It preserves cumulative listening time.
- Following is one-way. Search for a name, open a profile and select Ikuti. The server
  keeps internal profile codes and limits each device to 100 follows.
- Ranking shows the top 50 opted-in profiles by the sum of ALL stored listening
  records. There is no Monday, month or year reset. The existing week column is only
  a storage bucket; all buckets contribute to the total. Existing history is included.
- The app syncs approximately every three minutes while playback or Teman is active;
  opening Teman or selecting Segarkan also refreshes it. Activity expires after 45
  seconds without a heartbeat. Existing server credit bounds remain unchanged:
  each heartbeat accepts at most 30 seconds and no more than server elapsed time.
- Local audio metadata and file/content URIs are never uploaded. Avatar and banner
  images remain on the device. Follower counts, public avatars and biographies are
  not supplied by these RPCs; the app does not invent them.
- Device accounts have no recovery or cross-device login. Clearing app data can lose
  the identity. Listening totals belong to the stored account, not to its display name.
- Listen Together rooms use six-character codes, expire after four hours without host
  updates, and expose only the current track/time state and active room display names.
  The host controls playback; guests automatically follow supported YouTube tracks.
  Apply migration 003 before enabling this feature in a published build.

## Verification through GitHub Actions and a device

Check modern and legacy compilation, case-insensitive duplicate rejection, unchanged
names on rejected saves, renaming, simultaneous claims, and old duplicate profiles.
Seed listening records in different weeks and verify the feed returns their combined
seconds. Verify disabling/re-enabling sharing preserves totals, and private profiles
remain absent from ranking. Check search, follow/unfollow and track playback on two
devices. Verify song and recap exports with long titles, missing artwork, empty recap
history, and month/year/all-time periods. Modern debug and both release APKs compiled
successfully in Actions run 44874885993 for app commit 2a1cfd7. SQL and device checks
have not yet been run for 1.24; successful APK compilation does not validate the migration.
For Listen Together, apply migration 003 and verify create/join/leave, invalid and expired
room codes, host-only publication, host playback changes and guest synchronization on two devices.
