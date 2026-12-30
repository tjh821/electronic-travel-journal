// B3: upload / material / live photo / image generation end-to-end checks
const fs = require("fs");
const assert = require("assert/strict");
const crypto = require("crypto");
const base = "http://127.0.0.1:8091";
const env = JSON.parse(fs.readFileSync("http-client.private.env.json", "utf8")).local;
const token = env.access;
const device = "idea-local";
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
const idem = () => crypto.randomUUID().replaceAll("-", "");
const md5 = (buf) => crypto.createHash("md5").update(buf).digest("hex");

async function call(method, path, body, opts = {}) {
  const headers = { Authorization: "Bearer " + token, "X-Device-Id": device, "X-Client": "local-1", "X-Request-Id": idem(), "Content-Type": "application/json" };
  if (opts.idem) headers["Idempotency-Key"] = opts.idem;
  const res = await fetch(base + path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) });
  const json = await res.json();
  return { status: res.status, ...json };
}
const ok = (r, label) => {
  assert.equal(r.code, 0, label + " -> " + JSON.stringify(r).slice(0, 400));
  return r.data;
};
const bad = (r, code, label) => {
  assert.equal(r.code, code, label + " expected " + code + " -> " + JSON.stringify(r).slice(0, 400));
  console.log("PASS " + label + " -> " + code);
};
async function poll(taskId, label, timeoutMs = 30000) {
  const deadline = Date.now() + timeoutMs;
  while (Date.now() < deadline) {
    const t = ok(await call("GET", "/tasks/" + taskId), label + " getTask");
    if (["succeeded", "failed", "cancelled", "timeout"].includes(t.status)) return t;
    await sleep(500);
  }
  throw new Error(label + " timeout waiting task " + taskId);
}
async function putPart(part, buf) {
  const res = await fetch(part.putUrl, { method: "PUT", headers: part.headers, body: buf });
  const etag = res.headers.get("etag");
  assert.equal(res.status, 200, "PUT part status " + res.status + " " + (await res.text()).slice(0, 200));
  return etag;
}
async function getRaw(url) {
  const res = await fetch(url);
  const ab = await res.arrayBuffer();
  return { status: res.status, type: res.headers.get("content-type"), buf: Buffer.from(ab) };
}

// 1x1 transparent PNG
const PNG = Buffer.from("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==", "base64");
function mp4(size) {
  const b = Buffer.alloc(size);
  const head = Buffer.from([0, 0, 0, 0x18, 0x66, 0x74, 0x79, 0x70, 0x6d, 0x70, 0x34, 0x32, 0, 0, 0, 0, 0x6d, 0x70, 0x34, 0x32, 0x69, 0x73, 0x6f, 0x6d]);
  head.copy(b, 0);
  for (let i = head.length; i < size; i++) b[i] = (i * 31 + 7) & 0xff;
  return b;
}
const MP3 = Buffer.concat([Buffer.from("ID3\x03\x00\x00\x00\x00\x00\x10", "binary"), Buffer.from(Array.from({ length: 96 }, (_, i) => (i * 13 + 5) & 0xff))]);

async function upload(tid, type, ext, mime, buf, purpose = "library") {
  const input = { tripId: tid, type, ext, mimeType: mime, size: buf.length, purpose };
  const tk = ok(await call("POST", "/material-uploads", input, { idem: idem() }), "ticket " + ext);
  assert.equal(tk.uploadId.length > 5, true);
  assert.equal(tk.maxSize > 0, true);
  assert.equal(tk.parts.length, tk.mode === "single" ? 1 : Math.ceil(buf.length / (5 * 1024 * 1024)));
  const receipts = [];
  for (const part of tk.parts) {
    const chunk = buf.subarray(part.offset, part.offset + part.size);
    const etag = await putPart(part, chunk);
    assert.equal(etag, md5(chunk), "etag matches md5");
    receipts.push({ partNumber: part.partNumber, etag });
  }
  const doneBody = { tripId: tid, uploadId: tk.uploadId, key: tk.key, type, size: buf.length, parts: receipts };
  const mid = idem();
  const m = ok(await call("POST", "/material-uploads/complete", doneBody, { idem: mid }), "confirm " + ext);
  const replay = ok(await call("POST", "/material-uploads/complete", doneBody, { idem: mid }), "confirm replay " + ext);
  assert.equal(replay.materialId, m.materialId, "idempotent confirm replays same material");
  return { m, tk, buf, doneBody };
}

(async () => {
  const trip = ok(await call("POST", "/trips", { destination: "大理", days: 3, preferences: ["慢游", "古城"], travelers: 2 }, { idem: idem() }), "createTrip");
  const tid = trip.tripId;
  console.log("TRIP", tid);

  // ---------- single upload: PNG ----------
  const input = { tripId: tid, type: "image", ext: "png", mimeType: "image/png", size: PNG.length, purpose: "library" };
  const tk = ok(await call("POST", "/material-uploads", input, { idem: idem() }), "ticket png");
  assert.equal(tk.mode, "single");
  assert.equal(tk.parts.length, 1);
  assert.ok(tk.key.includes(tk.uploadId) && tk.key.startsWith("private/" + tid + "/"));
  const resumed = ok(await call("POST", "/material-uploads", { ...input, uploadId: tk.uploadId }, { idem: idem() }), "resume ticket png");
  assert.equal(resumed.uploadId, tk.uploadId);
  assert.equal(resumed.parts.length, 1);
  bad(await call("POST", "/material-uploads", { ...input, size: PNG.length + 1, uploadId: tk.uploadId }, { idem: idem() }), 53003, "resume with different size");
  const st0 = ok(await call("GET", "/material-uploads/" + tk.uploadId), "state before put");
  assert.equal(st0.status, "uploading"); assert.equal(st0.completed.length, 0); assert.equal(st0.materialId, null);
  // confirm before any part uploaded -> 53004
  bad(await call("POST", "/material-uploads/complete", { tripId: tid, uploadId: tk.uploadId, key: tk.key, type: "image", size: PNG.length, parts: [{ partNumber: 1, etag: md5(PNG) }] }, { idem: idem() }), 53004, "confirm without uploaded part");
  const etag = await putPart(tk.parts[0], PNG);
  assert.equal(etag, md5(PNG));
  const st1 = ok(await call("GET", "/material-uploads/" + tk.uploadId), "state after put");
  assert.equal(st1.status, "uploaded"); assert.equal(st1.completed.length, 1); assert.equal(st1.completed[0].etag, etag);
  const pngDone = { tripId: tid, uploadId: tk.uploadId, key: tk.key, type: "image", size: PNG.length, parts: [{ partNumber: 1, etag }] };
  bad(await call("POST", "/material-uploads/complete", { ...pngDone, parts: [{ partNumber: 1, etag: "deadbeef" }] }, { idem: idem() }), 53004, "confirm with wrong etag");
  const pngIdem = idem();
  const pngMat = ok(await call("POST", "/material-uploads/complete", pngDone, { idem: pngIdem }), "confirm png");
  assert.equal(pngMat.type, "image"); assert.equal(pngMat.source, "upload"); assert.equal(pngMat.processing, "pending");
  assert.equal(pngMat.width, 1); assert.equal(pngMat.height, 1); assert.equal(pngMat.size, PNG.length);
  assert.ok(pngMat.url.startsWith(base + "/media/")); assert.ok(pngMat.expireAt > 0);
  assert.equal(pngMat.usedInJournal, false); assert.equal(pngMat.usedInGeneration, false);
  assert.ok(!("accessToken" in pngMat) && !("filePath" in pngMat));
  const pngReplay = ok(await call("POST", "/material-uploads/complete", pngDone, { idem: pngIdem }), "confirm png replay");
  assert.equal(pngReplay.materialId, pngMat.materialId);
  const st2 = ok(await call("GET", "/material-uploads/" + tk.uploadId), "state registered");
  assert.equal(st2.status, "registered"); assert.equal(st2.materialId, pngMat.materialId);
  const raw = await getRaw(pngMat.url);
  assert.equal(raw.status, 200); assert.equal(raw.type, "image/png"); assert.ok(raw.buf.equals(PNG));
  console.log("PASS 8.1-8.3 + 9.3 PNG single upload, resume ticket, state, confirm, replay, short-lived download", pngMat.materialId);
  // idempotent ticket replay (same key)
  const tkIdem = idem();
  const a1 = ok(await call("POST", "/material-uploads", input, { idem: tkIdem }), "ticket for replay");
  const a2 = ok(await call("POST", "/material-uploads", input, { idem: tkIdem }), "ticket replay");
  assert.equal(a2.uploadId, a1.uploadId);
  console.log("PASS 8.1 idempotent ticket replay");

  // ---------- validation errors ----------
  bad(await call("POST", "/material-uploads", { tripId: tid, type: "image", ext: "png", mimeType: "application/pdf", size: 10 }, { idem: idem() }), 53001, "mime mismatch");
  bad(await call("POST", "/material-uploads", { tripId: tid, type: "image", ext: "gif", mimeType: "image/png", size: 10 }, { idem: idem() }), 10001, "unsupported ext rejected by schema");
  bad(await call("POST", "/material-uploads", { tripId: tid, type: "image", ext: "png", mimeType: "image/png", size: 30 * 1024 * 1024 }, { idem: idem() }), 53002, "oversize image");
  // wrong magic bytes
  const junk = Buffer.from("this is definitely not a real png file content");
  const tkJ = ok(await call("POST", "/material-uploads", { tripId: tid, type: "image", ext: "png", mimeType: "image/png", size: junk.length }, { idem: idem() }), "ticket junk");
  const jEtag = await putPart(tkJ.parts[0], junk);
  bad(await call("POST", "/material-uploads/complete", { tripId: tid, uploadId: tkJ.uploadId, key: tkJ.key, type: "image", size: junk.length, parts: [{ partNumber: 1, etag: jEtag }] }, { idem: idem() }), 53005, "fake png magic rejected");

  // ---------- multipart: 5MB + 1KB mp4 ----------
  const big = mp4(5 * 1024 * 1024 + 1024);
  const tkm = ok(await call("POST", "/material-uploads", { tripId: tid, type: "video", ext: "mp4", mimeType: "video/mp4", size: big.length }, { idem: idem() }), "ticket mp4");
  assert.equal(tkm.mode, "multipart"); assert.equal(tkm.parts.length, 2);
  assert.equal(tkm.parts[0].offset, 0); assert.equal(tkm.parts[0].size, 5 * 1024 * 1024);
  assert.equal(tkm.parts[1].offset, 5 * 1024 * 1024); assert.equal(tkm.parts[1].size, 1024);
  const e1 = await putPart(tkm.parts[0], big.subarray(tkm.parts[0].offset, tkm.parts[0].offset + tkm.parts[0].size));
  console.log("DBG multipart part1 uploaded", e1, tkm.uploadId);
  const mid = ok(await call("GET", "/material-uploads/" + tkm.uploadId), "state mid");
  assert.equal(mid.status, "uploading"); assert.equal(mid.completed.length, 1); assert.equal(mid.completed[0].partNumber, 1);
  const resumedM = ok(await call("POST", "/material-uploads", { tripId: tid, type: "video", ext: "mp4", mimeType: "video/mp4", size: big.length, uploadId: tkm.uploadId }, { idem: idem() }), "resume multipart ticket");
  assert.equal(resumedM.uploadId, tkm.uploadId); assert.equal(resumedM.parts.length, 1); assert.equal(resumedM.parts[0].partNumber, 2);
  assert.equal(resumedM.completed.length, 1);
  console.log("DBG resumed ticket parts", resumedM.parts.length, resumedM.parts[0].putUrl.slice(0, 120));
  const e2 = await putPart(resumedM.parts[0], big.subarray(tkm.parts[1].offset));
  // confirm with missing part -> 53004
  bad(await call("POST", "/material-uploads/complete", { tripId: tid, uploadId: tkm.uploadId, key: tkm.key, type: "video", size: big.length, parts: [{ partNumber: 1, etag: e1 }] }, { idem: idem() }), 53004, "multipart missing part");
  const vIdem = idem();
  const vDone = { tripId: tid, uploadId: tkm.uploadId, key: tkm.key, type: "video", size: big.length, parts: [{ partNumber: 1, etag: e1 }, { partNumber: 2, etag: e2 }] };
  const vid = ok(await call("POST", "/material-uploads/complete", vDone, { idem: vIdem }), "confirm mp4");
  assert.equal(vid.type, "video"); assert.equal(vid.mimeType, "video/mp4"); assert.equal(vid.size, big.length); assert.equal(vid.durationMs, 5000);
  const vidBytes = await getRaw(vid.url);
  assert.equal(vidBytes.status, 200); assert.equal(vidBytes.buf.length, big.length);
  const vr = ok(await call("POST", "/material-uploads/complete", vDone, { idem: vIdem }), "confirm mp4 replay");
  assert.equal(vr.materialId, vid.materialId);
  console.log("PASS 8.x multipart resume + merge 5MB mp4 ->", vid.materialId);

  // small video for live photo + audio sample
  const mp4Small = mp4(2048);
  const motionUp = await upload(tid, "video", "mp4", "video/mp4", mp4Small);
  const motion = motionUp.m;
  assert.equal(motion.durationMs, 5000);
  const aud = await upload(tid, "audio", "mp3", "audio/mpeg", MP3);
  assert.equal(aud.m.type, "audio"); assert.equal(aud.m.durationMs, 3000); assert.ok(Array.isArray(aud.m.waveform) && aud.m.waveform.length > 0);
  assert.equal(aud.m.thumbnailUrl, null);
  console.log("PASS audio upload waveform + null thumbnail");

  // ---------- live photo ----------
  const stillId = pngMat.materialId;
  const plIdem = idem();
  const paired = ok(await call("POST", `/trips/${tid}/live-photos`, { stillId, motionId: motion.materialId, pairKey: "pk_" + tid }, { idem: plIdem }), "pairLive");
  assert.equal(paired.type, "live_photo"); assert.equal(paired.motionMaterialId, motion.materialId); assert.equal(paired.version, 2);
  const plReplay = ok(await call("POST", `/trips/${tid}/live-photos`, { stillId, motionId: motion.materialId, pairKey: "pk_" + tid }, { idem: plIdem }), "pairLive replay");
  assert.equal(plReplay.materialId, stillId);
  bad(await call("POST", `/trips/${tid}/live-photos`, { stillId, motionId: vid.materialId, pairKey: "other" }, { idem: idem() }), 53010, "pair still with second motion");
  const liveList = ok(await call("GET", `/trips/${tid}/materials?type=live_photo&page=1&pageSize=20`), "materials live_photo");
  const listed = liveList.list || liveList.items || [];
  assert.ok(listed.some((m) => m.materialId === stillId));
  assert.ok(!listed.some((m) => m.materialId === motion.materialId), "paired motion hidden from list");
  bad(await call("POST", `/trips/${tid}/live-photos`, { stillId: motion.materialId, motionId: stillId, pairKey: "x" }, { idem: idem() }), 53010, "pair reversed types");
  console.log("PASS 9.5 live photo pair + replay + hidden motion + invalid pair");

  // ---------- remove material ----------
  bad(await call("DELETE", `/materials/${stillId}?version=1&decision=confirmed`, undefined, { idem: idem() }), 53008, "delete with stale version");
  const delIdem = idem();
  const del = ok(await call("DELETE", `/materials/${stillId}?version=2&decision=confirmed`, undefined, { idem: delIdem }), "delete live photo");
  assert.equal(del.done, true);
  const delReplay = ok(await call("DELETE", `/materials/${stillId}?version=2&decision=confirmed`, undefined, { idem: delIdem }), "delete replay");
  assert.equal(delReplay.done, true);
  bad(await call("GET", "/materials/" + stillId), 53007, "get deleted still");
  bad(await call("GET", "/materials/" + motion.materialId), 53007, "paired motion removed with live photo");
  console.log("PASS 9.7 delete with version/decision + replay + paired removal");

  // ---------- AI image generation ----------
  const genIdem = idem();
  const genBody = { tripId: tid, mode: "text_to_image", prompt: "清晨的大理洱海，水彩风景", styleId: "watercolor" };
  const gack = ok(await call("POST", "/ai/images/generate", genBody, { idem: genIdem }), "generateImage");
  assert.equal(gack.taskType, "image"); assert.equal(gack.status, "queued");
  const gReply = ok(await call("POST", "/ai/images/generate", genBody, { idem: genIdem }), "generateImage replay");
  assert.equal(gReply.taskId, gack.taskId);
  const gt = await poll(gack.taskId, "image", 240000);
  assert.equal(gt.status, "succeeded", JSON.stringify(gt).slice(0, 600));
  assert.equal(gt.progress, 100); assert.equal(gt.errorCode, null);
  const ir = gt.result.imageResult;
  assert.equal(ir.provider, "seedream"); assert.equal(ir.styleId, "watercolor"); assert.ok(ir.expireAt > 0);
  const gb = await getRaw(ir.url);
  assert.equal(gb.status, 200); assert.equal(gb.type, "image/png");
  assert.ok(gb.buf[0] === 0x89 && gb.buf.toString("ascii", 1, 4) === "PNG");
  const gw = gb.buf.readUInt32BE(16), gh = gb.buf.readUInt32BE(20);
  assert.ok(gw >= 512 && gh >= 512, "real generated PNG dimensions " + gw + "x" + gh);
  const gm = ok(await call("GET", "/materials/" + ir.materialId), "get generated material");
  assert.equal(gm.source, "ai"); assert.equal(gm.type, "image"); assert.equal(gm.width, gw); assert.equal(gm.height, gh);
  assert.equal(gm.processing, "pending"); assert.equal(gm.originTaskId, gack.taskId);
  assert.equal(gm.usedInGeneration, false); assert.equal(gm.usedInJournal, false);
  assert.equal(gm.size, gb.buf.length);
  console.log("PASS 10.2 text-to-image task + real Seedream PNG " + gw + "x" + gh + " + material registered", ir.materialId);

  bad(await call("POST", "/ai/images/generate", { tripId: tid, mode: "text_to_image", prompt: "x", styleId: "oil" }, { idem: idem() }), 60001, "unsupported style");
  bad(await call("POST", "/ai/images/generate", { tripId: tid, mode: "image_to_image", prompt: "x", styleId: "watercolor", referenceMaterialId: vid.materialId }, { idem: idem() }), 60008, "image_to_image with video reference");
  const noRef = await call("POST", "/ai/images/generate", { tripId: tid, mode: "image_to_image", prompt: "x", styleId: "watercolor" }, { idem: idem() });
  assert.notEqual(noRef.code, 0, "image_to_image without reference must fail");
  console.log("PASS 10.2 invalid mode/style/reference rejected ->", noRef.code);

  const overPrompt = await call("POST", "/ai/images/generate", { tripId: tid, mode: "text_to_image", prompt: "长".repeat(301), styleId: "watercolor" }, { idem: idem() });
  assert.equal(overPrompt.code, 10001, "prompt over 300 rejected");
  console.log("PASS prompt >300 rejected -> 10001");
  console.log("ALL B3 TESTS PASSED trip=" + tid);
})().catch((e) => { console.error("FAIL", e.stack || e.message); process.exitCode = 1; });
