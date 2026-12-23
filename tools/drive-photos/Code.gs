/**
 * UM WaterWatch photo service (Google Apps Script web app).
 *
 * Firebase Storage needs a paid plan, so the app sends report photos here and this
 * script saves them in one Google Drive folder. It runs as the account that owns it,
 * so app users never need Drive access and the app holds no password or private key.
 *
 * Who may upload: the script reads the report from Firestore with the sender's own
 * Firebase ID token. Firestore checks the token and firestore.rules, so only a member
 * with a verified UM email gets an answer. The report must also belong to the sender
 * and have no photo yet.
 *
 * Replies are one line of text: "OK <link>", "WAIT <reason>" (try again later) or
 * "NO <reason>" (never going to work). See README.md for the setup steps.
 */

const FOLDER_NAME = 'UM WaterWatch photos';
const FIREBASE_PROJECTS = ['um-waterwatch-dev'];
/** Where photos may be added, and the field that names each report's owner. */
const OWNER_FIELDS = { observations: 'uid', sightings: 'uid', incidents: 'reporterUid' };
const MAX_PHOTO_BYTES = 3 * 1024 * 1024;

/** Run this once in the editor: it asks for permission and creates the folder. */
function setup() {
  console.log('Photos will be saved in: ' + photoFolder().getUrl());
}

/** Opening the web address in a browser shows this, so you can see that it works. */
function doGet() {
  return reply('UM WaterWatch photo service is running.');
}

function doPost(e) {
  try {
    return reply(savePhoto(JSON.parse(e.postData.contents)));
  } catch (error) {
    // Never log the request: it holds the sender's sign-in token.
    console.error('Upload failed: ' + error.message);
    return reply('WAIT error');
  }
}

function savePhoto(request) {
  if (!Object.keys(OWNER_FIELDS).includes(request.collection)) return 'NO collection';
  if (!/^[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}$/.test(request.id)) return 'NO id';

  const refusal = checkReport(request.collection, request.id, request.token);
  if (refusal) return refusal;

  const bytes = Utilities.base64Decode(request.photo);
  if (bytes.length > MAX_PHOTO_BYTES) return 'NO too large';
  if (!isJpeg(bytes)) return 'NO not a photo';

  // One photo per report. If an earlier reply was lost, the app sends the photo again:
  // the lock and the fixed file name mean it still ends up in Drive only once.
  const lock = LockService.getScriptLock();
  lock.waitLock(20000);
  try {
    const name = request.collection + '-' + request.id + '.jpg';
    const folder = photoFolder();
    const earlier = folder.getFilesByName(name);
    const file = earlier.hasNext()
      ? earlier.next()
      : folder.createFile(Utilities.newBlob(bytes, 'image/jpeg', name));
    // The app shows photos without a Google sign-in, so the link itself must work.
    file.setSharing(DriveApp.Access.ANYONE_WITH_LINK, DriveApp.Permission.VIEW);
    return 'OK https://drive.google.com/thumbnail?id=' + file.getId() + '&sz=w1600';
  } finally {
    lock.releaseLock();
  }
}

/** Returns null when the sender may add a photo to this report, or the reply to send. */
function checkReport(collection, id, token) {
  const claims = readClaims(token);
  if (!claims || !FIREBASE_PROJECTS.includes(claims.aud)) return 'NO token';

  const url = 'https://firestore.googleapis.com/v1/projects/' + claims.aud +
    '/databases/(default)/documents/' + collection + '/' + id;
  const response = UrlFetchApp.fetch(url, {
    headers: { Authorization: 'Bearer ' + token },
    muteHttpExceptions: true,
  });
  const status = response.getResponseCode();
  // 401: the token expired. 404: the report has not reached the server. Both can pass later.
  if (status === 403) return 'NO not allowed';
  if (status !== 200) return 'WAIT report ' + status;

  // Firestore accepted the token, so its claims are genuine and can be trusted from here.
  const fields = JSON.parse(response.getContentText()).fields || {};
  const owner = fields[OWNER_FIELDS[collection]];
  if (!owner || owner.stringValue !== claims.sub) return 'NO not yours';
  if (fields.photoUrl && fields.photoUrl.stringValue) return 'NO has a photo';
  return null;
}

/** The token's contents. Not proof of anything until Firestore has accepted the token. */
function readClaims(token) {
  try {
    let payload = token.split('.')[1];
    while (payload.length % 4) payload += '=';
    return JSON.parse(Utilities.newBlob(Utilities.base64DecodeWebSafe(payload)).getDataAsString());
  } catch (error) {
    return null;
  }
}

/** JPEG files start with FF D8 FF. Apps Script bytes are signed, so mask them first. */
function isJpeg(bytes) {
  return bytes.length > 3 &&
    (bytes[0] & 0xff) === 0xff && (bytes[1] & 0xff) === 0xd8 && (bytes[2] & 0xff) === 0xff;
}

function photoFolder() {
  const settings = PropertiesService.getScriptProperties();
  const id = settings.getProperty('FOLDER_ID');
  if (id) return DriveApp.getFolderById(id);
  const folder = DriveApp.createFolder(FOLDER_NAME);
  settings.setProperty('FOLDER_ID', folder.getId());
  return folder;
}

function reply(text) {
  return ContentService.createTextOutput(text).setMimeType(ContentService.MimeType.TEXT);
}
