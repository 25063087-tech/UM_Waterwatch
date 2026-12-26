# Photo service (Google Drive)

**Owner:** Track 3. Stores observation, wildlife and incident photos in one Google Drive folder, because Firebase Storage needs the paid plan.

`Code.gs` is a Google Apps Script web app. The app sends it a photo after the report has reached Firestore, and gets a signed link back that it stores in `photoUrl`. The security rules accept only links signed by this script.

## Set it up (once, about 10 minutes)

Use a Google account made for the project, not a personal one: every photo is stored in its Drive.

1. Open <https://script.google.com> and click **New project**.
2. Delete the sample code, paste all of `Code.gs`, and save.
3. Choose **setup** next to **Run**, then click **Run**. Google asks for permission to use Drive and to connect to Firestore. It also warns that the app is not verified, because the script is your own: choose **Advanced**, then continue.
4. Click **Deploy > New deployment**, choose the type **Web app**, and set:
   - **Execute as:** Me
   - **Who has access:** Anyone
5. Set the signing key, as described [below](#the-signing-key).
6. Copy the web app address. It ends in `/exec`. Opening it in a browser shows "UM WaterWatch photo service is running."
7. Add this line to `local.properties` in the project folder, then build the app:

   ```
   photo.upload.url=https://script.google.com/macros/s/.../exec
   ```

`local.properties` is not committed. Share the address with the team privately, like `google-services.json`. Without it the app still builds, and photos stay on the phone.

After changing `Code.gs`, use **Deploy > Manage deployments > Edit > New version**. A new deployment would get a new address.

## The signing key

A member could write any link into their own report with a modified app. So the script ends each link with a signature, made with a secret key, the report's path and the link. `firestore.rules` works out the same signature with its own copy of the key. A made-up link, or the link of another report, is refused.

The script and Firestore need the same key:

1. In the Apps Script editor, run **setup**. The log shows the key. Running it again shows the same key.
2. In the Firebase console, open **Firestore Database > Data** and add a collection `photoService` with a document `signing`. Give it one field: name `key`, type string, value the key from the log, without spaces.

Keep the key out of Git, chats and screenshots: anyone who has it can make up links. No app user can read it, not even an admin. The script's owner and people with access to the Firebase project can.

**To change the key**, delete the script property `SIGNING_KEY` (**Project Settings > Script properties**), run **setup** again, and put the new key in the document. Saved photos keep working, because the signature is checked only when a link is saved.

### Updating a project that already has photos

Do these steps in this order. Do steps 3 and 4 right after each other: in between, new photos wait on the phone, which stops trying after about half a day. Reports are not affected.

1. Paste the new `Code.gs`, save, and run **setup**.
2. Add the key to Firestore, as above.
3. **Deploy > Manage deployments > Edit > New version**, so the address stays the same.
4. Deploy `firestore.rules`.
5. Give everyone the new version of the app. Older versions can still upload, but do not show signed photos.

Links saved before this change have no signature. The app still shows them, and nothing checks them again.

## Who can upload

The script reads the report from Firestore using the sender's own Firebase sign-in token, so `firestore.rules` decide. A photo is saved only when the sender is a member with a verified UM email, the report is theirs, and it has no photo yet. The file must be a complete JPEG of at most 3 MB. For the demo project, add its id to `FIREBASE_PROJECTS`.

## Limits to know about

- **Nobody checks what a photo shows.** The script knows that the file is a JPEG, not that it is a picture of the site. An admin can leave out an observation with an unsuitable photo (FR6.2).
- **Photos are not private.** Anyone who has a photo's link can open it, without signing in. This includes incident photos: only the reporter and admins can read the report that holds the link, but the link itself is not protected. Do not use this for anything sensitive.
- **The script's owner is trusted.** Sign-in tokens pass through the script. It never stores or logs them, but whoever owns it could change that.
- The link format (`drive.google.com/thumbnail`) is not documented by Google and could change.
- Google limits how much a script may run per day. That is enough for a pilot, not for a public launch.
