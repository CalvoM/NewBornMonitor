# 👶🏾 Newborn Monitor

This is an app to help parents/caretakers of newborns to monitor the progress of their little ones.

### Storage and sync

Room on the phone is always available and remains the local write store. Phone-file backup and Google Drive backup/restore are independent of web cloud sync. To share records with the portal, open **Backup & Cloud**, sign in with an email link, then turn on **Optional web cloud sync**. Cloud sync runs when connected; disabling it pauses transfer without removing local or server data. Conflicts can be reviewed from the same screen.

Backup & Cloud settings also let signed-in users select a family space, create families, invite members, accept invitations, and request or approve child sharing. Sync matches shared children within the selected family and keeps each child’s activity history separate.

The backend URL is fixed into each APK at build time. Release builds require the \`WEB_API_BASE_URL\` Gradle property; users cannot change it in the running app:

\`\`\`sh
./gradlew assembleRelease -PWEB_API_BASE_URL=https://api.example.com
\`\`\`

The GitHub Actions \`WEB_API_BASE_URL\` secret must be an HTTPS URL with a valid certificate. Android blocks cleartext HTTP in release apps, and release builds now fail early when this property uses HTTP. For an IP-only backend, put a trusted HTTPS reverse proxy in front of it and configure the secret with that hostname.\n\nDebug builds default to \`http://10.0.2.2:8000\` for the Android emulator. Override it with the same property when building against another development server.

## GitHub APK releases and updates

Create a stable release by pushing a tag in `v<major>.<minor>.<patch>` format, for example `v1.2.3`. The release workflow builds a signed `app-release.apk`, assigns an Android version code from the tag, and attaches the APK to the GitHub Release. Keep the configured release keystore and signing secrets unchanged so existing installs can update in place.

On startup, release builds check the latest public GitHub Release. When a newer version is found, users can choose **Update now** or **Later**. Android handles the final APK installation and may ask the user to allow installs from this app and confirm the install.

## 💡 Origin of idea

After the delivery of our little one, we created a drive folder with all memories/milestones
of our little one, we needed a way of tracking the baby's activities such as: feeding and sleeping.
I took that as a challenge and a project worth working on, thus the app. First thing...I had to learn
android development and boy it has been a journey.

## 🎯 Deliverables

### 🚀 v1
- [x] Capture and display sleeping time/duration.
- [x] Capture and display feeding time and details.
- [ ] Capture and display milestones and memories with their details.
- [ ] Run the sleeping and feeding timer in the foreground.
- [ ] Back up the activities and details in DB.
- [ ] Restore from back-up of the DB.

### 🚀 v2 (Hopeful version)
- [ ] Offer cloud backup/storage.
- [ ] Web portal to display cloud storage/backup.
- [ ] Web portal for DB backed up.
- [ ] Show activities in a timeline 
