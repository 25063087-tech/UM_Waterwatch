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
/** The script property that holds the secret key. Never put the key in this file. */
const KEY_PROPERTY = 'SIGNING_KEY';

/**
 * Run this once in the editor: it asks for permission, and creates the folder and the key.
 * Running it again changes nothing and shows the same key.
 */
function setup() {
  console.log('Photos will be saved in: ' + photoFolder().getUrl());
  const settings = PropertiesService.getScriptProperties();
  if (!settings.getProperty(KEY_PROPERTY)) {
    settings.setProperty(KEY_PROPERTY, Utilities.getUuid() + Utilities.getUuid());
  }
  console.log('In Firestore, set the field "key" of photoService/signing to this secret: ' +
    settings.getProperty(KEY_PROPERTY));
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

  // Without a key the rules would refuse the link, so do not save a photo for nothing.
  const key = PropertiesService.getScriptProperties().getProperty(KEY_PROPERTY);
  if (!key) return 'WAIT setup';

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
    const link = 'https://drive.google.com/thumbnail?id=' + file.getId() + '&sz=w1600';
    return 'OK ' + signedLink(link, request.collection + '/' + request.id, key);
  } finally {
    lock.releaseLock();
  }
}

/**
 * The link with its signature after a '#', which browsers and the app never send to Google.
 * isSignedPhotoLink in firestore.rules works out the same signature, so only links from this
 * script are accepted, and only for the report they were made for.
 */
function signedLink(link, report, key) {
  const signed = [key, report, link, key].join('\n');
  const digest = Utilities.computeDigest(Utilities.DigestAlgorithm.SHA_256, signed, Utilities.Charset.UTF_8);
  return link + '#' + digest.map((byte) => (byte & 0xff).toString(16).padStart(2, '0')).join('');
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

/**
 * Follows the parts of a JPEG file from its start to its image data, and checks that it has
 * a width and height and is complete. It cannot tell what the picture shows.
 */
function isJpeg(bytes) {
  // Apps Script bytes are signed, so mask them first.
  const at = (i) => bytes[i] & 0xff;
  const pair = (i) => at(i) * 256 + at(i + 1);
  const end = bytes.length;
  if (end < 4 || pair(0) !== 0xffd8 || pair(end - 2) !== 0xffd9) return false;

  let hasSize = false;
  let i = 2;
  while (i + 4 <= end) {
    const marker = pair(i);
    const length = pair(i + 2);
    if (marker < 0xffc0 || marker === 0xffff || length < 2 || i + 2 + length > end) return false;
    if (marker === 0xffda) return hasSize;
    // FFC0 to FFCF describe the image, except C4, C8 and CC.
    if (marker <= 0xffcf && ![0xffc4, 0xffc8, 0xffcc].includes(marker)) {
      hasSize = length >= 8 && pair(i + 5) > 0 && pair(i + 7) > 0;
    }
    i += 2 + length;
  }
  return false;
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
