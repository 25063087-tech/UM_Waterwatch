// Runs the real tools/drive-photos/Code.gs with stand-ins for the Google services it uses,
// so the tests fail if the script and firestore.rules stop agreeing on the signature.

import { createHash, randomUUID } from 'node:crypto';
import { readFileSync } from 'node:fs';
import vm from 'node:vm';

const code = readFileSync(new URL('../../drive-photos/Code.gs', import.meta.url), 'utf8');

/** A real 4 x 3 pixel photo. */
export const JPEG = Buffer.from(
  '/9j/4AAQSkZJRgABAQEAYABgAAD/2wBDAFk9Q05DOFlOSE5kXllphd6QhXp6hf/CzaHe////////////////////////////////' +
  '////////////////////2wBDAV5kZIV1hf+QkP//////////////////////////////////////////////////////////////' +
  '////////////wAARCAADAAQDASIAAhEBAxEB/8QAHwAAAQUBAQEBAQEAAAAAAAAAAAECAwQFBgcICQoL/8QAtRAAAgEDAwIEAwUF' +
  'BAQAAAF9AQIDAAQRBRIhMUEGE1FhByJxFDKBkaEII0KxwRVS0fAkM2JyggkKFhcYGRolJicoKSo0NTY3ODk6Q0RFRkdISUpTVFVW' +
  'V1hZWmNkZWZnaGlqc3R1dnd4eXqDhIWGh4iJipKTlJWWl5iZmqKjpKWmp6ipqrKztLW2t7i5usLDxMXGx8jJytLT1NXW19jZ2uHi' +
  '4+Tl5ufo6erx8vP09fb3+Pn6/8QAHwEAAwEBAQEBAQEBAQAAAAAAAAECAwQFBgcICQoL/8QAtREAAgECBAQDBAcFBAQAAQJ3AAEC' +
  'AxEEBSExBhJBUQdhcRMiMoEIFEKRobHBCSMzUvAVYnLRChYkNOEl8RcYGRomJygpKjU2Nzg5OkNERUZHSElKU1RVVldYWVpjZGVm' +
  'Z2hpanN0dXZ3eHl6goOEhYaHiImKkpOUlZaXmJmaoqOkpaanqKmqsrO0tba3uLm6wsPExcbHyMnK0tPU1dbX2Nna4uPk5ebn6Onq' +
  '8vP09fb3+Pn6/9oADAMBAAIRAxEAPwCpRRRQB//Z',
  'base64',
);

/** Apps Script bytes are plain arrays of numbers from -128 to 127. */
const signedBytes = (buffer) => Array.from(new Int8Array(buffer));

/**
 * @param reports what Firestore answers, by path: { 'observations/<id>': { uid: 'alice' } }
 * @param key the script's secret, or null before setup() has run
 */
export function photoService({ reports = {}, key = null } = {}) {
  const settings = new Map(key ? [['SIGNING_KEY', key]] : []);
  const files = new Map();
  const logs = [];
  const folder = {
    getId: () => 'folder',
    getUrl: () => 'https://drive.google.com/folder',
    getFilesByName: (name) => ({ hasNext: () => files.has(name), next: () => files.get(name) }),
    createFile: ({ name }) => {
      const id = `file_${files.size + 1}-x`;
      files.set(name, { getId: () => id, setSharing() {} });
      return files.get(name);
    },
  };
  const script = vm.createContext({
    console: { log: (line) => logs.push(line), error() {} },
    PropertiesService: {
      getScriptProperties: () => ({
        getProperty: (name) => settings.get(name) ?? null,
        setProperty: (name, value) => settings.set(name, value),
      }),
    },
    Utilities: {
      DigestAlgorithm: { SHA_256: 'sha256' },
      Charset: { UTF_8: 'utf8' },
      getUuid: randomUUID,
      base64Decode: (text) => signedBytes(Buffer.from(text, 'base64')),
      base64DecodeWebSafe: (text) => signedBytes(Buffer.from(text, 'base64url')),
      newBlob: (bytes, type, name) => ({ name, getDataAsString: () => Buffer.from(bytes).toString() }),
      computeDigest: (algorithm, text, charset) =>
        signedBytes(createHash(algorithm).update(text, charset).digest()),
    },
    UrlFetchApp: {
      fetch: (url) => {
        const report = reports[url.split('/documents/')[1]];
        const fields = Object.fromEntries(
          Object.entries(report ?? {}).map(([name, value]) => [name, { stringValue: value }]),
        );
        return { getResponseCode: () => (report ? 200 : 404), getContentText: () => JSON.stringify({ fields }) };
      },
    },
    LockService: { getScriptLock: () => ({ waitLock() {}, releaseLock() {} }) },
    DriveApp: {
      Access: {}, Permission: {}, getFolderById: () => folder, createFolder: () => folder,
    },
  });
  vm.runInContext(code, script);

  return {
    logs,
    files,
    key: () => settings.get('SIGNING_KEY'),
    setup: () => script.setup(),
    isJpeg: (buffer) => script.isJpeg(signedBytes(buffer)),
    upload: (path, uid, photo = JPEG) => {
      const [collection, id] = path.split('/');
      const claims = Buffer.from(JSON.stringify({ aud: 'um-waterwatch-dev', sub: uid })).toString('base64url');
      return script.savePhoto({ collection, id, token: `h.${claims}.s`, photo: photo.toString('base64') });
    },
  };
}
