# Photo service (Google Drive)

**Owner:** Track 3. Stores observation, wildlife and incident photos in one Google Drive folder, because Firebase Storage needs the paid plan.

`Code.gs` is a Google Apps Script web app. The app sends it a photo after the report has reached Firestore, and gets a link back that it stores in `photoUrl`.

## Set it up (once, about 10 minutes)

Use a Google account made for the project, not a personal one: every photo is stored in its Drive.

1. Open <https://script.google.com> and click **New project**.
2. Delete the sample code, paste all of `Code.gs`, and save.
3. Choose **setup** next to **Run**, then click **Run**. Google asks for permission to use Drive and to connect to Firestore. It also warns that the app is not verified, because the script is your own: choose **Advanced**, then continue.
4. Click **Deploy > New deployment**, choose the type **Web app**, and set:
   - **Execute as:** Me
   - **Who has access:** Anyone
5. Copy the web app address. It ends in `/exec`. Opening it in a browser shows "UM WaterWatch photo service is running."
6. Add this line to `local.properties` in the project folder, then build the app:

   ```
   photo.upload.url=https://script.google.com/macros/s/.../exec
   ```

`local.properties` is not committed. Share the address with the team privately, like `google-services.json`. Without it the app still builds, and photos stay on the phone.

After changing `Code.gs`, use **Deploy > Manage deployments > Edit > New version**. A new deployment would get a new address.

## Who can upload

The script reads the report from Firestore using the sender's own Firebase sign-in token, so `firestore.rules` decide. A photo is saved only when the sender is a member with a verified UM email, the report is theirs, and it has no photo yet. For the demo project, add its id to `FIREBASE_PROJECTS`.

## Limits to know about

- **Photos are not private.** Anyone who has a photo's link can open it, without signing in. This includes incident photos: only the reporter and admins can read the report that holds the link, but the link itself is not protected. Do not use this for anything sensitive.
- **The script's owner is trusted.** Sign-in tokens pass through the script. It never stores or logs them, but whoever owns it could change that.
- The link format (`drive.google.com/thumbnail`) is not documented by Google and could change.
- Google limits how much a script may run per day. That is enough for a pilot, not for a public launch.
