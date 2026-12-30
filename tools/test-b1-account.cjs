const fs = require("fs");
const assert = require("assert/strict");
const crypto = require("crypto");
const zlib = require("zlib");
const { spawnSync } = require("child_process");

const base = "http://127.0.0.1:8091";
const props = fs.readFileSync("local.properties", "utf8");
const codeMatch = props.match(/^\s*AUTH_DEV_FIXED_CODE\s*[=:]\s*(.+?)\s*$/m);
assert.ok(codeMatch, "AUTH_DEV_FIXED_CODE must be configured for local login");
const fixedCode = codeMatch[1];
const idem = () => crypto.randomUUID().replaceAll("-", "");
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
const phone = () => "+86138" + String(crypto.randomInt(0, 100000000)).padStart(8, "0");
const png = Buffer.from(
  "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=",
  "base64"
);
let passed = 0;
const pass = (msg) => { passed++; console.log("PASS", msg); };

async function req(method, path, body, { auth = null, dev = "b1-device", idemKey } = {}) {
  const headers = { "X-Client": "b1-test", "X-Request-Id": idem(), "X-Device-Id": dev };
  if (auth) headers.Authorization = "Bearer " + auth;
  if (body !== undefined) headers["Content-Type"] = "application/json";
  if (idemKey) headers["Idempotency-Key"] = idemKey;
  const res = await fetch(base + path, {
    method,
    headers,
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  const text = await res.text();
  let json;
  try { json = JSON.parse(text); } catch { json = { parseError: true, raw: text.slice(0, 300) }; }
  return { status: res.status, json };
}
function ok(r, label) {
  assert.equal(r.json.code, 0, label + " -> HTTP " + r.status + " " + JSON.stringify(r.json).slice(0, 700));
  return r.json.data;
}
function expectCode(r, code, label) {
  assert.equal(r.json.code, code, label + " -> HTTP " + r.status + " " + JSON.stringify(r.json).slice(0, 600));
  assert.notEqual(r.status, 200, label + " must not be HTTP 200");
  pass(label + " -> HTTP " + r.status + " code " + r.json.code);
}
function sqlFile(sql) {
  fs.writeFileSync("target/b1-test.sql", "USE travel_journal_p0;\n" + sql);
  const r = spawnSync("java", ["-Dfile.encoding=UTF-8", "-cp", fs.readFileSync("target/cp", "utf8").trim(), "tools/Database.java", "target/b1-test.sql"], { encoding: "utf8" });
  assert.equal(r.status, 0, "Database.java failed: " + (r.stderr || r.stdout).slice(0, 500));
}
function purgeCheck(accountId, phoneValue) {
  const r = spawnSync("java", ["-Dfile.encoding=UTF-8", "-cp", fs.readFileSync("target/cp", "utf8").trim(), "tools/B1PurgeCheck.java", accountId, phoneValue], { encoding: "utf8" });
  assert.equal(r.status, 0, "B1PurgeCheck failed: " + (r.stderr || r.stdout).slice(0, 500));
  const line = r.stdout.trim().split(/\r?\n/).filter(Boolean).pop();
  return JSON.parse(line);
}
async function sendCode(phoneValue, purpose, dev) {
  return ok(await req("POST", "/auth/challenges", { phone: phoneValue, purpose }, { dev, idemKey: idem() }), "sendCode " + purpose);
}
async function login(phoneValue, dev) {
  const ch = await sendCode(phoneValue, "login", dev);
  const s = ok(await req("POST", "/auth/sessions", {
    challengeId: ch.challengeId,
    code: fixedCode,
    consent: { termsVersion: "terms-v1", privacyVersion: "privacy-v1", decision: "confirmed" },
  }, { dev, idemKey: idem() }), "verifyLogin");
  assert.equal(s.role, "user");
  return { token: s.accessToken, refresh: s.refreshToken, accountId: s.accountId, phone: phoneValue, dev };
}
async function pollTask(task, auth, dev) {
  for (let i = 0; i < 150; i++) {
    const t = ok(await req("GET", "/tasks/" + task.taskId, undefined, { auth, dev }), "get account export task");
    if (["succeeded", "failed", "cancelled", "timeout"].includes(t.status)) return t;
    await sleep(200);
  }
  throw new Error("account export task timeout");
}
function unzip(buf) {
  let eocd = -1;
  for (let i = buf.length - 22; i >= Math.max(0, buf.length - 22 - 65535); i--) {
    if (buf.readUInt32LE(i) === 0x06054b50) { eocd = i; break; }
  }
  assert.ok(eocd >= 0, "zip EOCD present");
  const count = buf.readUInt16LE(eocd + 10);
  let p = buf.readUInt32LE(eocd + 16);
  const out = {};
  for (let i = 0; i < count; i++) {
    assert.equal(buf.readUInt32LE(p), 0x02014b50, "central directory signature");
    const method = buf.readUInt16LE(p + 10);
    const csize = buf.readUInt32LE(p + 20);
    const nl = buf.readUInt16LE(p + 28);
    const el = buf.readUInt16LE(p + 30);
    const cl = buf.readUInt16LE(p + 32);
    const lho = buf.readUInt32LE(p + 42);
    const name = buf.subarray(p + 46, p + 46 + nl).toString("utf8");
    const lnl = buf.readUInt16LE(lho + 26);
    const lel = buf.readUInt16LE(lho + 28);
    const start = lho + 30 + lnl + lel;
    const comp = buf.subarray(start, start + csize);
    out[name] = method === 0 ? Buffer.from(comp) : zlib.inflateRawSync(comp);
    p += 46 + nl + el + cl;
  }
  return out;
}

(async () => {
  const suffix = crypto.randomBytes(4).toString("hex");
  const A = await login(phone(), "b1-a-" + suffix);
  const B = await login(phone(), "b1-b-" + suffix);
  assert.notEqual(A.accountId, B.accountId);
  pass("two fresh accounts login");

  // ---------- account A fixture: trip, uploaded media, saved journal, public post ----------
  const meA = ok(await req("GET", "/me", undefined, { auth: A.token, dev: A.dev }), "me A");
  assert.equal(meA.accountId, A.accountId);
  const trip = ok(await req("POST", "/trips", {
    destination: "大理", days: 2, preferences: ["慢游", "古城"], travelers: 2,
  }, { auth: A.token, dev: A.dev, idemKey: idem() }), "createTrip A");
  const tid = trip.tripId;

  const ticket = ok(await req("POST", "/material-uploads", {
    tripId: tid, type: "image", ext: "png", mimeType: "image/png", size: png.length,
  }, { auth: A.token, dev: A.dev, idemKey: idem() }), "getUploadTicket A");
  const putRes = await fetch(ticket.parts[0].putUrl, { method: "PUT", headers: ticket.parts[0].headers, body: png });
  assert.equal(putRes.status, 200, "upload part");
  const etag = putRes.headers.get("etag");
  assert.ok(etag, "part ETag");
  const material = ok(await req("POST", "/material-uploads/complete", {
    tripId: tid, uploadId: ticket.uploadId, key: ticket.key, type: "image", size: png.length,
    parts: [{ partNumber: 1, etag }],
  }, { auth: A.token, dev: A.dev, idemKey: idem() }), "confirmUpload A");
  const mid = material.materialId;
  const privateMediaUrl = material.url;

  const journal = ok(await req("POST", "/journals", {
    tripId: tid, title: "洱海手帐", templateId: "tpl_clean", templateVersion: 1,
    blocks: [
      { blockId: "b_title", type: "title", runs: [{ text: "洱海手帐" }] },
      { blockId: "b_text", type: "text", runs: [{ text: "风吹过洱海，慢慢走。" }] },
      { blockId: "b_img", type: "image", materialId: mid, caption: "湖边留影" },
      { blockId: "b_obs", type: "observation", runs: [{ text: "路边的饵丝很好吃。" }] },
    ],
  }, { auth: A.token, dev: A.dev, idemKey: idem() }), "createJournal A");
  const jid = journal.journalId;
  const pub = ok(await req("PUT", "/community/publication", {
    journalId: jid, version: 1, visibility: "public", decision: "confirmed",
  }, { auth: A.token, dev: A.dev, idemKey: idem() }), "publish public journal");
  assert.equal(pub.status, "published");
  const postId = pub.postId;
  const detailBefore = ok(await req("GET", "/community/posts/" + postId, undefined, { auth: B.token, dev: B.dev }), "post detail before deletion");
  assert.equal(detailBefore.postId, postId);
  const coverBefore = detailBefore.cover;
  const mediaBefore = await fetch(privateMediaUrl);
  assert.equal(mediaBefore.status, 200, "private media URL works before erasure");
  pass("fixture: trip + material + journal + published post");

  // ---------- personalDownload validation / idempotency / ZIP / isolation ----------
  expectCode(await req("POST", "/me/data-exports", { decision: "confirmed" }, { dev: A.dev, idemKey: idem() }), 10401, "personalDownload without token -> 10401");
  expectCode(await req("POST", "/me/data-exports", { decision: "no" }, { auth: A.token, dev: A.dev, idemKey: idem() }), 10001, "personalDownload decision=no -> 10001");
  const exportKey = idem();
  const ack = ok(await req("POST", "/me/data-exports", { decision: "confirmed" }, { auth: A.token, dev: A.dev, idemKey: exportKey }), "personalDownload");
  assert.ok(ack.taskId && ack.taskId.length > 0);
  assert.equal(ack.taskType, "account_export");
  assert.equal(ack.status, "queued");
  const ackReplay = ok(await req("POST", "/me/data-exports", { decision: "confirmed" }, { auth: A.token, dev: A.dev, idemKey: exportKey }), "personalDownload idempotent replay");
  assert.deepEqual(ackReplay, ack);
  pass("personalDownload -> taskAck queued + idempotent replay");

  const task = await pollTask(ack, A.token, A.dev);
  assert.equal(task.status, "succeeded", "account export task succeeded: " + JSON.stringify(task).slice(0, 600));
  assert.equal(task.taskType, "account_export");
  assert.ok(Object.prototype.hasOwnProperty.call(task, "tripId"), "task.tripId key present");
  assert.equal(task.tripId, null);
  assert.equal(task.progress, 100);
  assert.equal(task.errorCode, null);
  assert.equal(task.result.account_exportResult.format, "account");
  assert.equal(task.result.account_exportResult.files.length, 1);
  pass("account_export task succeeded, tripId is null, result.account_exportResult");

  const file = task.result.account_exportResult.files[0];
  assert.ok(file.name.endsWith(".zip"));
  assert.equal(file.mimeType, "application/zip");
  assert.ok(file.size > 500);
  assert.ok(file.expireAt > Math.floor(Date.now() / 1000));
  const dl = await fetch(file.url);
  assert.equal(dl.status, 200, "download personal export ZIP");
  const zipBuf = Buffer.from(await dl.arrayBuffer());
  assert.equal(zipBuf.length, file.size);
  const entries = unzip(zipBuf);
  assert.ok(entries["account-export.json"], "ZIP includes account-export.json");
  assert.ok(entries["media-manifest.json"], "ZIP includes media-manifest.json");
  assert.ok(entries["README.txt"], "ZIP includes README.txt");
  const exportText = entries["account-export.json"].toString("utf8");
  const exported = JSON.parse(exportText);
  assert.equal(exported.accountId, A.accountId);
  assert.equal(exported.counts.trips, 1);
  assert.equal(exported.counts.journals, 1);
  assert.ok(exported.counts.authorizedMedia >= 1);
  assert.ok(exported.data.trip.some((t) => t.tripId === tid));
  assert.ok(exported.data.journal.some((j) => j.journalId === jid));
  for (const forbidden of ["filePath", "accessToken", "uploadToken", "packageToken", "publicFiles", "publicToken", "downloadUrl"]) {
    assert.equal(exportText.includes('"' + forbidden + '"'), false, "export must not leak " + forbidden);
  }
  const manifest = JSON.parse(entries["media-manifest.json"].toString("utf8"));
  assert.equal(manifest.schemaVersion, 1);
  assert.equal(manifest.accountId, A.accountId);
  assert.equal(manifest.authorizationBasis, "本人账号数据导出");
  assert.ok(manifest.items.some((m) => m.materialId === mid && m.authorized === true));
  pass("ZIP valid: account-export.json + media-manifest.json + README.txt, owner data only, no storage secrets");

  expectCode(await req("GET", "/tasks/" + ack.taskId, undefined, { auth: B.token, dev: B.dev }), 60007, "other account GET export task -> 60007");
  const badUrl = new URL(file.url);
  badUrl.searchParams.set("owner", B.accountId);
  const badDownload = await fetch(badUrl);
  assert.notEqual(badDownload.status, 200, "other account must not download export");
  pass("other account cannot query task or download export by changing owner");

  // ---------- eraseAccount preconditions ----------
  // Seed an unconsumed login-purpose challenge for A's own phone/device to verify purpose isolation.
  const loginChallengeId = "ch_login_" + idem().slice(0, 20);
  sqlFile(
    "INSERT INTO tj_challenge(challenge_id,phone,purpose,code_hash,device,expires,attempts,created_at) VALUES (" +
    "'" + loginChallengeId + "','" + A.phone + "','login',SHA2(CONCAT('" + loginChallengeId + "',':', '" + fixedCode + "'),256)," +
    "'" + A.dev + "',UNIX_TIMESTAMP()+300,0,UNIX_TIMESTAMP());"
  );
  expectCode(await req("POST", "/me/deletion", { challengeId: loginChallengeId, code: fixedCode, decision: "confirmed" }, { auth: A.token, dev: A.dev, idemKey: idem() }), 40004, "login-purpose code cannot erase account -> 40004");
  ok(await req("GET", "/me", undefined, { auth: A.token, dev: A.dev }), "account still active after rejected erase");
  pass("account remains active after login-purpose challenge rejection");

  expectCode(await req("POST", "/me/deletion", { challengeId: "x", code: "1", decision: "yes" }, { auth: A.token, dev: A.dev, idemKey: idem() }), 10001, "erase decision must be confirmed -> 10001");
  const delCh = await sendCode(A.phone, "delete_account", A.dev);
  expectCode(await req("POST", "/me/deletion", { challengeId: delCh.challengeId, code: "000000", decision: "confirmed" }, { auth: A.token, dev: A.dev, idemKey: idem() }), 40004, "delete_account wrong code -> 40004");
  ok(await req("GET", "/me", undefined, { auth: A.token, dev: A.dev }), "account still active after wrong delete code");
  const erase = ok(await req("POST", "/me/deletion", {
    challengeId: delCh.challengeId, code: fixedCode, decision: "confirmed",
  }, { auth: A.token, dev: A.dev, idemKey: idem() }), "eraseAccount");
  assert.equal(erase.done, true);
  assert.ok(erase.updatedAt > 0);
  pass("eraseAccount accepted (done=true, updatedAt present)");

  // ---------- immediate revocation ----------
  expectCode(await req("GET", "/me", undefined, { auth: A.token, dev: A.dev }), 10401, "old access token immediately -> 10401");
  expectCode(await req("POST", "/auth/refresh", { refreshToken: A.refresh }, { dev: A.dev, idemKey: idem() }), 40003, "old refresh token immediately -> 40003");
  expectCode(await req("GET", "/community/posts/" + postId, undefined, { auth: B.token, dev: B.dev }), 71003, "public post immediately withdrawn -> 71003");
  const feedAfter = ok(await req("GET", "/community/posts?sort=latest&pageSize=50", undefined, { auth: B.token, dev: B.dev }), "feed after erasure");
  assert.equal(feedAfter.list.some((p) => p.postId === postId), false, "withdrawn post absent from feed");
  pass("public post removed from detail and feed immediately");

  // ---------- background physical cleanup ----------
  let check;
  for (let i = 0; i < 80; i++) {
    check = purgeCheck(A.accountId, A.phone);
    if (check.ownedRows === 0 && check.accountRows === 0 && check.sessionRows === 0 && check.challengeRows === 0) break;
    await sleep(300);
  }
  assert.equal(check.ownedRows, 0, "all owner rows hard-deleted, remaining=" + JSON.stringify(check.remainingTables));
  assert.equal(check.accountRows, 0, "account row gone");
  assert.equal(check.sessionRows, 0, "session rows gone");
  assert.equal(check.challengeRows, 0, "challenge rows gone");
  pass("background worker physically removed all owner rows, account, sessions, challenges, deletion job");

  const deadExport = await fetch(file.url);
  assert.notEqual(deadExport.status, 200, "old export URL must fail after cleanup");
  const deadMedia = await fetch(privateMediaUrl);
  assert.notEqual(deadMedia.status, 200, "old private media URL must fail after cleanup");
  const deadCover = await fetch(coverBefore);
  assert.notEqual(deadCover.status, 200, "old public cover URL must fail after cleanup");
  pass("old export, private media, and public cover URLs all dead after cleanup");

  console.log("ALL B1 ACCOUNT TESTS PASSED (" + passed + " checks) owner=" + A.accountId);
})().catch((e) => { console.error("FAIL", e.stack || e); process.exitCode = 1; });
