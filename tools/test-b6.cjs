const fs = require("fs");
const assert = require("assert/strict");
const crypto = require("crypto");
const base = "http://127.0.0.1:8091";
const env = JSON.parse(fs.readFileSync("http-client.private.env.json", "utf8")).local;
const token = env.access;
const device = "idea-local";
const guestDevice = "b6-guest-" + crypto.randomUUID().slice(0, 8);
const idem = () => crypto.randomUUID().replaceAll("-", "");
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

async function raw(method, path, body, { auth = token, dev = device, idemKey, idem: legacyIdem, headers = {} } = {}) {
  const h = { "X-Client": "local-1", "X-Request-Id": idem(), "X-Device-Id": dev, ...headers };
  if (auth) h.Authorization = "Bearer " + auth;
  if (body !== undefined) h["Content-Type"] = "application/json";
  const requestKey = idemKey || legacyIdem;
  if (requestKey) h["Idempotency-Key"] = requestKey;
  const res = await fetch(base + path, { method, headers: h, body: body === undefined ? undefined : JSON.stringify(body) });
  const text = await res.text();
  let json;
  try { json = JSON.parse(text); } catch { json = { parseError: true, raw: text.slice(0, 300) }; }
  return { status: res.status, headers: res.headers, ...json };
}
const call = (method, path, body, opts = {}) => raw(method, path, body, opts);
const ok = (r, label) => {
  assert.equal(r.code, 0, label + " -> HTTP " + r.status + " " + JSON.stringify(r).slice(0, 700));
  return r.data;
};
const expectCode = (r, code, label) => {
  assert.equal(r.code, code, label + " -> " + JSON.stringify(r).slice(0, 500));
  assert.notEqual(r.status, 200, label + " should be an error status");
  console.log("PASS", label, "-> HTTP " + r.status + " code " + r.code);
};
const u = (path) => "/trips/" + encodeURIComponent(path);
const polls = async (fn, label) => {
  for (let i = 0; i < 100; i++) {
    const v = await fn();
    if (["succeeded", "failed", "cancelled", "timeout"].includes(v.status)) return v;
    await sleep(200);
  }
  throw new Error(label + " timeout");
};
const pngInfo = (buf) => {
  assert.equal(buf.readUInt32BE(0), 0x89504e47, "PNG signature");
  return { width: buf.readUInt32BE(16), height: buf.readUInt32BE(20) };
};
const forbids = (obj, label) => {
  const s = JSON.stringify(obj);
  for (const k of ["authorAccountId", "publicToken", "publicFiles", "materialId", "filePath", "journalVersion", "_preview", "_poster", "tripId", "accessToken"]) {
    assert.equal(s.includes('"' + k + '"'), false, label + " leaks internal key " + k);
  }
};

(async () => {
  let me = ok(await call("GET", "/me"), "me");
  // Create a trip and upload one real PNG material through the normal ticket/PUT/complete flow.
  const trip = ok(await call("POST", "/trips", { destination: "大理", days: 2, preferences: ["慢游", "古城"], travelers: 2 }, { idem: idem() }), "createTrip");
  const tid = trip.tripId;
  const png = Buffer.from("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=", "base64");
  const ticket = ok(await call("POST", "/material-uploads", { tripId: tid, type: "image", ext: "png", mimeType: "image/png", size: png.length }, { idem: idem() }), "getUploadTicket");
  const putRes = await fetch(ticket.parts[0].putUrl, { method: "PUT", headers: ticket.parts[0].headers, body: png });
  assert.equal(putRes.status, 200, "PUT part");
  const etag = putRes.headers.get("etag");
  assert.ok(etag, "part ETag");
  const material = ok(await call("POST", "/material-uploads/complete", { tripId: tid, uploadId: ticket.uploadId, key: ticket.key, type: "image", size: png.length, parts: [{ partNumber: 1, etag }] }, { idem: idem() }), "confirmUpload");
  const mid = material.materialId;
  console.log("PASS upload fixture materialId=" + mid);

  // ---------- empty journal album export rejects 70003 ----------
  const emptyJ = ok(await call("POST", "/journals", { tripId: tid, title: "空手帐", templateId: "tpl_clean", templateVersion: 1, blocks: [] }, { idem: idem() }), "create empty journal");
  expectCode(await call("POST", "/album-exports", { journalId: emptyJ.journalId, version: 1 }, { idem: idem() }), 70003, "album export empty journal -> 70003");
  expectCode(await call("POST", "/album-exports", { journalId: "j_missing", version: 1 }, { idem: idem() }), 70007, "album export missing journal -> 70007");
  expectCode(await call("POST", "/album-exports", { journalId: emptyJ.journalId, version: 9 }, { idem: idem() }), 70002, "album export stale version -> 70002");
  expectCode(await call("GET", "/album-exports/exp_missing"), 70008, "album get missing export -> 70008");
  expectCode(await call("POST", "/album-exports/exp_missing/cancel", undefined, { idem: idem() }), 70008, "album cancel missing export -> 70008");

  // ---------- album export: snapshot, multi-page PNGs, downloads ----------
  const blocks = [];
  const longText = "今天沿着洱海慢慢走，风把云吹到很远的地方。我们在古城的小巷里停了很久，喝一碗热汤，记下一段只想留给自己看的旅行心情。".repeat(10).slice(0, 900);
  for (let i = 0; i < 8; i++) blocks.push({ blockId: "blk_album_" + i, type: i === 0 ? "title" : "text", runs: [{ text: i === 0 ? "洱海边的慢旅行" : longText }] });
  const jAlbum = ok(await call("POST", "/journals", { tripId: tid, title: "洱海边的慢旅行", templateId: "tpl_clean", templateVersion: 1, blocks }, { idem: idem() }), "create album journal");
  const albumStartKey = idem();
  const albumAck = ok(await call("POST", "/album-exports", { journalId: jAlbum.journalId, version: 1 }, { idem: albumStartKey }), "startAlbumExport");
  assert.ok(albumAck.exportId);
  assert.equal(albumAck.status, "queued");
  const replayAck = ok(await call("POST", "/album-exports", { journalId: jAlbum.journalId, version: 1 }, { idem: albumStartKey }), "startAlbumExport idempotent replay");
  assert.deepEqual(replayAck, albumAck, "same Idempotency-Key returns same export");
  // Edit the journal immediately after accepting the job. The queued album export must still render v1.
  const smallBlocks = [{ blockId: "blk_after", type: "text", runs: [{ text: "编辑后的短手帐" }] }];
  const savedV2 = ok(await call("PUT", "/journals/" + jAlbum.journalId, { tripId: tid, title: "洱海边的慢旅行", templateId: "tpl_clean", templateVersion: 1, version: 1, blocks: smallBlocks }, { idem: idem() }), "edit journal immediately after album enqueue");
  assert.equal(savedV2.version, 2);
  const album = await polls(async () => ok(await call("GET", "/album-exports/" + albumAck.exportId), "getAlbumExport"), "album export");
  assert.equal(album.status, "succeeded", "album export succeeded: " + JSON.stringify(album).slice(0, 500));
  assert.equal(album.exportId, albumAck.exportId);
  assert.equal(album.journalId, jAlbum.journalId);
  assert.equal(album.version, 1, "snapshot remains version 1");
  assert.equal(album.mimeType, "image/png");
  assert.equal(album.progress, 100);
  assert.equal(album.errorCode, null); assert.equal(album.errorMessage, null); assert.equal(album.retryAfterSec, null);
  assert.ok(album.files.length >= 2, "long journal split at block boundaries, pages=" + album.files.length);
  let prevH = 0, imgIndex = 0;
  for (const f of album.files) {
    imgIndex++;
    assert.equal(f.index, imgIndex);
    assert.ok(f.fileName.endsWith(".png") && f.fileName.includes(String(imgIndex).padStart(2, "0")), "filename has sequence: " + f.fileName);
    assert.ok(f.fileSize > 1000 && f.expireAt > Date.now() / 1000);
    const dl = await fetch(f.downloadUrl);
    assert.equal(dl.status, 200, "album file download " + f.fileName);
    const bytes = Buffer.from(await dl.arrayBuffer());
    assert.equal(bytes.length, f.fileSize);
    const info = pngInfo(bytes);
    assert.equal(info.width, 1080, "album width 1080");
    assert.ok(info.height <= 2400, "page height not over target: " + info.height);
    assert.ok(info.height >= 400);
    if (imgIndex === 1) prevH = info.height;
  }
  // If the edited v2 (one small block) had been used, only one page would exist.
  assert.ok(album.files.length >= 2, "pages rendered from original snapshot, not edited journal");
  console.log("PASS album export snapshot pages=" + album.files.length + " firstHeight=" + prevH + " downloads PNG");
  // Cancel finished export -> 70010.
  expectCode(await call("POST", "/album-exports/" + albumAck.exportId + "/cancel", undefined, { idem: idem() }), 70010, "album cancel terminal succeeded -> 70010");

  // ---------- album cancel queued + idempotent cancel ----------
  let cancelled = null;
  for (let attempt = 0; attempt < 4 && !cancelled; attempt++) {
    const jSmall = ok(await call("POST", "/journals", { tripId: tid, title: "可取消", templateId: "tpl_clean", templateVersion: 1, blocks: smallBlocks }, { idem: idem() }), "create cancel journal");
    const a = ok(await call("POST", "/album-exports", { journalId: jSmall.journalId, version: 1 }, { idem: idem() }), "start cancel export");
    const c = await call("POST", `/album-exports/${a.exportId}/cancel`, undefined, { idem: idem() });
    if (c.code === 0) cancelled = { ack: a, view: c.data };
    else assert.equal(c.code, 70010, "unexpected cancel response " + JSON.stringify(c));
  }
  assert.ok(cancelled, "managed to cancel a queued album export");
  const cv = cancelled.view;
  assert.equal(cv.status, "cancelled"); assert.equal(cv.errorCode, 70011); assert.equal(cv.errorMessage, "任务已取消");
  assert.equal(cv.retryAfterSec, null); assert.deepEqual(cv.files, []);
  const cancelAgain = ok(await call("POST", `/album-exports/${cancelled.ack.exportId}/cancel`, undefined, { idem: idem() }), "cancel again with new key");
  assert.equal(cancelAgain.status, "cancelled"); assert.equal(cancelAgain.errorCode, 70011);
  const cancelledGet = ok(await call("GET", "/album-exports/" + cancelled.ack.exportId), "get cancelled export");
  assert.equal(cancelledGet.status, "cancelled"); assert.equal(cancelledGet.errorCode, 70011); assert.deepEqual(cancelledGet.files, []);
  await sleep(1200);
  const stillCancelled = ok(await call("GET", "/album-exports/" + cancelled.ack.exportId), "cancelled task not processed");
  assert.equal(stillCancelled.status, "cancelled");
  console.log("PASS album cancel queued -> 70011, repeated cancel idempotent, files=[]");

  // ---------- community fixtures ----------
  const j = ok(await call("POST", "/journals", {
    tripId: tid, title: "洱海手帐", templateId: "tpl_clean", templateVersion: 1,
    blocks: [
      { blockId: "b_title", type: "title", runs: [{ text: "洱海手帐" }] },
      { blockId: "b_text", type: "text", runs: [{ text: "风吹过洱海。", bold: true }, { text: "慢慢走，记下这一刻。", italic: true, color: "#336699" }] },
      { blockId: "b_img", type: "image", materialId: mid, caption: "湖边留影" },
      { blockId: "b_obs", type: "observation", runs: [{ text: "路边的饵丝很好吃。" }] },
    ],
  }, { idem: idem() }), "create journal for publishing");
  const jid = j.journalId;
  const pub0 = ok(await call("GET", `/journals/${jid}/publication`), "publication initial");
  assert.deepEqual(pub0, { postId: null, status: "private" });
  const guest = ok(await call("POST", "/auth/guests", { termsVersion: "terms-v1", privacyVersion: "privacy-v1", decision: "confirmed" }, { auth: null, dev: guestDevice, idem: idem() }), "create guest token");
  assert.equal(guest.role, "guest");
  const gtok = guest.accessToken;

  // Stale publish and empty-content checks.
  expectCode(await call("PUT", "/community/publication", { journalId: jid, version: 99, visibility: "public", decision: "confirmed" }, { idem: idem() }), 70002, "publish stale journal version -> 70002");
  const emptyPub = await call("PUT", "/community/publication", { journalId: emptyJ.journalId, version: 1, visibility: "public", decision: "confirmed" }, { idem: idem() });
  expectCode(emptyPub, 71002, "publish empty journal -> 71002");
  expectCode(await call("GET", "/community/posts", undefined, { auth: null }), 10401, "feed without token rejected");

  // ---------- publish public ----------
  const pubKey = idem();
  const pub = ok(await call("PUT", "/community/publication", { journalId: jid, version: 1, visibility: "public", decision: "confirmed" }, { idem: pubKey }), "publish public");
  assert.equal(pub.status, "published");
  assert.ok(pub.postId && pub.postId.startsWith("post_"));
  const postId = pub.postId;
  const pubReplay = ok(await call("PUT", "/community/publication", { journalId: jid, version: 1, visibility: "public", decision: "confirmed" }, { idem: pubKey }), "publish idempotent replay");
  assert.deepEqual(pubReplay, pub);
  const pubAgain = ok(await call("PUT", "/community/publication", { journalId: jid, version: 1, visibility: "public", decision: "confirmed" }, { idem: idem() }), "publish same version again");
  assert.equal(pubAgain.postId, postId, "same version remains published as the same snapshot");
  const pubState = ok(await call("GET", `/journals/${jid}/publication`), "publication published");
  assert.equal(pubState.status, "published"); assert.equal(pubState.postId, postId);
  console.log("PASS publish public postId=" + postId);

  // ---------- feed: user, guest, recommend alias, filters, pagination, internal field hiding ----------
  const feedUser = ok(await call("GET", "/community/posts?sort=latest&pageNum=1&pageSize=10"), "feed user latest");
  const cardUser = feedUser.list.find((p) => p.postId === postId);
  assert.ok(cardUser, "published post in latest feed");
  assert.equal(cardUser.title, "洱海手帐"); assert.equal(cardUser.visibility, "public");
  assert.equal(cardUser.liked, false); assert.equal(cardUser.favorited, false); assert.equal(cardUser.mine, true);
  assert.ok(cardUser.cover.startsWith(base + "/media/public/" + postId + "/"));
  assert.ok(cardUser.pageCount >= 1);
  assert.equal(feedUser.pageNum, 1); assert.equal(feedUser.pageSize, 10);
  assert.equal(feedUser.pages, Math.ceil(feedUser.total / 10));
  forbids(cardUser, "feed card");
  const coverRes = await fetch(cardUser.cover);
  assert.equal(coverRes.status, 200, "public cover downloads");
  assert.equal(pngInfo(Buffer.from(await coverRes.arrayBuffer())).width > 0, true);
  const feedGuest = ok(await call("GET", "/community/posts?sort=recommend", undefined, { auth: gtok, dev: guestDevice }), "feed guest recommend alias");
  const cardGuest = feedGuest.list.find((p) => p.postId === postId);
  assert.ok(cardGuest, "guest sees public post");
  assert.equal(cardGuest.mine, false); assert.equal(cardGuest.liked, false);
  expectCode(await call("GET", "/community/posts?sort=favorites", undefined, { auth: gtok, dev: guestDevice }), 40005, "guest cannot sort by favorites -> 40005");
  expectCode(await call("GET", "/community/posts?pageSize=51"), 10001, "feed pageSize > 50 -> 10001");
  expectCode(await call("GET", "/community/posts?sort=hot"), 10001, "feed invalid sort -> 10001");
  console.log("PASS feed latest/recommend/filters/pagination/cover; guest access works");

  // ---------- detail: order, sanitized blocks, independent media URL, guest access ----------
  const detail = ok(await call("GET", "/community/posts/" + postId, undefined, { auth: gtok, dev: guestDevice }), "postDetail guest");
  assert.equal(detail.postId, postId); assert.equal(detail.title, "洱海手帐"); assert.equal(detail.visibility, "public");
  assert.ok(detail.author && detail.author !== ""); assert.equal(detail.blocks.length, 4);
  assert.deepEqual(detail.blocks.map((b) => b.type), ["title", "text", "image", "observation"]);
  assert.equal(detail.blocks[1].runs.length, 2);
  assert.equal(detail.blocks[1].runs[0].bold, true);
  assert.equal(detail.blocks[1].runs[1].color, "#336699");
  assert.equal(detail.blocks[2].caption, "湖边留影");
  assert.ok(detail.blocks[2].previewUrl.startsWith(base + "/media/public/" + postId + "/"));
  assert.equal(detail.blocks[2].previewUrl.startsWith(base + "/media/" + mid), false, "not author private media url");
  const publicImgRes = await fetch(detail.blocks[2].previewUrl);
  assert.equal(publicImgRes.status, 200, "public snapshot media downloads");
  const pubImgBytes = Buffer.from(await publicImgRes.arrayBuffer());
  assert.equal(pubImgBytes.subarray(1, 4).toString("latin1"), "PNG");
  assert.ok(detail.template && detail.template.templateId === "tpl_clean");
  assert.ok(detail.shareUrl.startsWith(base + "/community/posts/" + postId));
  assert.ok(detail.expireAt > Date.now() / 1000);
  forbids(detail, "postDetail");
  expectCode(await call("GET", "/community/posts/post_missing", undefined, { auth: gtok, dev: guestDevice }), 71003, "unknown post -> 71003");
  console.log("PASS postDetail guest, ordered blocks, 4 sanitized blocks, shareUrl, public previewUrl downloadable");

  // ---------- reactions: user liked+favorited, guest sees public fields and own state false ----------
  const react = ok(await call("PUT", `/community/posts/${postId}/reaction`, { liked: true, favorited: true }, { idem: idem() }), "react like+favorite");
  assert.equal(react.likes, 1); assert.equal(react.favorites, 1); assert.equal(react.liked, true); assert.equal(react.favorited, true);
  forbids(react, "reaction response");
  const feedUser2 = ok(await call("GET", "/community/posts?sort=latest"), "feed after reaction");
  const cu2 = feedUser2.list.find((p) => p.postId === postId);
  assert.equal(cu2.likes, 1); assert.equal(cu2.saved, undefined); assert.equal(cu2.favorites, 1); assert.equal(cu2.liked, true); assert.equal(cu2.favorited, true);
  const feedGuest2 = ok(await call("GET", "/community/posts?sort=latest", undefined, { auth: gtok, dev: guestDevice }), "guest feed after reaction");
  const cg2 = feedGuest2.list.find((p) => p.postId === postId);
  assert.equal(cg2.likes, 1); assert.equal(cg2.favorites, 1); assert.equal(cg2.liked, false); assert.equal(cg2.favorited, false);
  const favFeed = ok(await call("GET", "/community/posts?sort=favorites"), "user favorites feed");
  assert.ok(favFeed.list.some((p) => p.postId === postId), "favorited post appears in favorites feed");
  assert.ok(favFeed.list.every((p) => p.favorited === true));
  console.log("PASS reaction counts + viewer-specific liked/favorited + favorites feed");

  // ---------- editing original does not change snapshot; explicit republish creates new post ----------
  const editedBlocks = [
    { blockId: "b2_title", type: "title", runs: [{ text: "第二版手帐" }] },
    { blockId: "b2_text", type: "text", runs: [{ text: "这是后来修改的内容。" }] },
  ];
  const jv2 = ok(await call("PUT", "/journals/" + jid, { tripId: tid, title: "第二版手帐", templateId: "tpl_clean", templateVersion: 1, version: 1, blocks: editedBlocks }, { idem: idem() }), "edit journal after publish");
  assert.equal(jv2.version, 2);
  const stillOld = ok(await call("GET", "/community/posts/" + postId), "detail after original edit");
  assert.equal(stillOld.title, "洱海手帐", "snapshot unaffected by journal edit");
  assert.equal(stillOld.blocks.length, 4);
  const pubV2 = ok(await call("PUT", "/community/publication", { journalId: jid, version: 2, visibility: "public", decision: "confirmed" }, { idem: idem() }), "republish edited journal");
  assert.equal(pubV2.status, "published"); assert.notEqual(pubV2.postId, postId, "explicit republish creates new snapshot id");
  const postId2 = pubV2.postId;
  expectCode(await call("GET", "/community/posts/" + postId), 71003, "old snapshot retired after republish -> 71003");
  const oldCover = await fetch(cardUser.cover);
  assert.notEqual(oldCover.status, 200, "old public cover URL no longer serves");
  const newDetail = ok(await call("GET", "/community/posts/" + postId2), "detail of v2");
  assert.equal(newDetail.title, "第二版手帐"); assert.equal(newDetail.blocks.length, 2);
  assert.equal(newDetail.likes, 0); assert.equal(newDetail.favorites, 0);
  console.log("PASS journal edit leaves snapshot intact; republish v2 -> new post " + postId2 + ", old post/media invalid");

  // ---------- withdraw -> immediate removal, idempotent private, old detail/media invalid ----------
  const withdrawKey = idem();
  const w1 = ok(await call("PUT", "/community/publication", { journalId: jid, version: 2, visibility: "private", decision: "confirmed" }, { idem: withdrawKey }), "withdraw public -> private");
  assert.equal(w1.status, "private"); assert.equal(w1.postId, postId2);
  const w2 = ok(await call("PUT", "/community/publication", { journalId: jid, version: 2, visibility: "private", decision: "confirmed" }, { idem: withdrawKey }), "withdraw idempotent replay");
  assert.deepEqual(w2, w1);
  const feedAfterWithdraw = ok(await call("GET", "/community/posts?sort=latest"), "feed after withdraw");
  assert.equal(feedAfterWithdraw.list.some((p) => p.postId === postId2 || p.postId === postId), false, "withdrawn post absent from feed");
  expectCode(await call("GET", "/community/posts/" + postId2), 71003, "withdrawn detail -> 71003");
  const newCover = await fetch(newDetail.cover);
  assert.notEqual(newCover.status, 200, "withdrawn cover no longer serves");
  const mediaAfter = await fetch(detail.blocks.find((b) => b.previewUrl).previewUrl);
  assert.notEqual(mediaAfter.status, 200, "retired post media no longer serves");
  expectCode(await call("PUT", `/community/posts/${postId2}/reaction`, { liked: true, favorited: true }, { idem: idem() }), 71003, "reaction after withdraw -> 71003");
  const pubStateW = ok(await call("GET", `/journals/${jid}/publication`), "publication after withdraw");
  assert.deepEqual(pubStateW, { postId: postId2, status: "private" });
  console.log("PASS withdraw removes from feed/detail/media/reaction; publication private");

  // ---------- republish after withdraw -> new snapshot, old id remains invalid ----------
  const repub = ok(await call("PUT", "/community/publication", { journalId: jid, version: 2, visibility: "public", decision: "confirmed" }, { idem: idem() }), "republish after withdraw");
  assert.equal(repub.status, "published"); assert.notEqual(repub.postId, postId2);
  expectCode(await call("GET", "/community/posts/" + postId2), 71003, "old post after withdraw remains invalid after republish");
  const detail3 = ok(await call("GET", "/community/posts/" + repub.postId), "detail new post after republish");
  assert.equal(detail3.title, "第二版手帐"); assert.equal(detail3.likes, 0);
  // final cleanup: withdraw again
  const wFinal = ok(await call("PUT", "/community/publication", { journalId: jid, version: 2, visibility: "private", decision: "confirmed" }, { idem: idem() }), "final withdraw");
  assert.equal(wFinal.status, "private");
  console.log("PASS republish after withdraw got fresh post; previous post still 71003; final state private");

  console.log("ALL ALBUM + COMMUNITY TESTS PASSED");
})().catch((e) => { console.error("TEST FAILED:", e.stack || e); process.exitCode = 1; });
