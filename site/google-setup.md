# One-time Google Cloud setup

Waypoint backs up to the hidden `appDataFolder` of your own Google Drive (spec 9.3). Google
only lets an app do that once it has an OAuth client registered for its package and signing
key. You do this once; nothing here costs money.

## 1. Project and API

1. Open <https://console.cloud.google.com/> and create a project (any name, e.g. `waypoint`).
2. **APIs & Services → Library**, search for **Google Drive API**, click **Enable**.

## 2. OAuth consent screen

1. **APIs & Services → OAuth consent screen** (now called **Google Auth Platform**).
2. User type: **External**. App name: `Waypoint`. Support and developer email: your own.
3. **Data access → Add or remove scopes**: add
   `https://www.googleapis.com/auth/drive.appdata` ("See, create, and delete its own
   configuration data in your Google Drive"). Nothing else.
4. **Audience → Test users**: add the Google account you will back up to.

## 3. Android OAuth clients

Create two **Android** clients under **Clients → Create client**, one per build:

| Client | Package name | SHA-1 from |
| --- | --- | --- |
| Release | `com.khoryz666.waypoint` | the release keystore (`site/signing.md`) |
| Debug | `com.khoryz666.waypoint.debug` | `~/.android/debug.keystore` |

Get each SHA-1 with:

```sh
# Release
keytool -list -v -keystore ~/.config/waypoint/release.keystore -alias waypoint | grep SHA1
# Debug (password: android)
keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android | grep SHA1
```

No client ID needs to go into the app: on Android, Google matches the calling app by
package name and signing certificate.

The release SHA-1 must never change, because this client is tied to it. Keep the release
keystore backed up (see `site/signing.md`).

## 4. Testing vs Production

While the consent screen's publishing status is **Testing**, Google expires a test user's
authorization after 7 days, so backups would start failing with an authorization error
roughly weekly and the app would ask you to re-authorize.

If that happens, go to **Audience → Publish app** and move it to **In production**.

Checked on 2026-10-30 against
<https://developers.google.com/workspace/drive/api/guides/api-specific-auth>: Google lists
`drive.appdata` under **non-sensitive** scopes, which need only basic app verification, not
the sensitive/restricted-scope security review. Re-check that page before publishing, since
Google changes these rules. Until verification is done, the consent screen shows an
"unverified app" warning that you can click through for your own account.

## 5. What Drive stores, and what the two keys protect

Waypoint asks Google only for `https://www.googleapis.com/auth/drive.appdata`. That scope lets
it list, upload and delete its own files in the hidden `appDataFolder` of the signed-in
account. It cannot see any other file in the user's Drive.

### The passphrase

- The user chooses a backup passphrase of at least 12 characters. Waypoint never uploads the
  passphrase. The app offers to save it in Google Password Manager on the user's device; that
  is Google Password Manager's storage, separate from the backup file.
- Before upload, Waypoint exports the Room tables to JSON, gzips it, and encrypts it with
  AES-256-GCM using a fresh 12-byte nonce for every file. The 256-bit key comes from
  PBKDF2-HMAC-SHA256 with a random 16-byte salt and 600,000 iterations. The uploaded file is
  `"WPB1" | salt | nonce | ciphertext + GCM tag`.
- Drive only ever receives that ciphertext, under `waypoint-<UTC timestamp>.wpb` names. The
  file contains no DeepSeek API key, GitHub token, OAuth token or passphrase.
- **A lost passphrase cannot be recovered.** Nobody, including the user or Google, can
  decrypt the backup without it, and Waypoint has no reset. After reinstall or on a new
  phone the passphrase is the only way to restore.

### The Android Keystore key

- Android Keystore holds an AES-256-GCM key (`waypoint-secrets`) that never leaves the
  phone. Waypoint uses it to encrypt small secrets at rest on this device: the DeepSeek API
  key, the GitHub token and the cached backup key (the salt plus derived passphrase key).
- Caching the derived backup key lets routine automatic backups run without asking for the
  passphrase every time. Restoring a backup from another passphrase chain caches that
  backup's key instead. "New passphrase" starts a new chain, and older files then need the
  old passphrase.
- The Keystore key is not a backup key. It protects the local copy of secrets on this phone
  only, is not uploaded, and does not replace the passphrase. A new phone or cleared app
  data has no Keystore key and cannot use the cached key; the user must enter the passphrase
  to restore. Android auto-backup is off (`android:allowBackup="false"`), so the Keystore
  ciphertext and DataStore are not copied to Drive by Android.
