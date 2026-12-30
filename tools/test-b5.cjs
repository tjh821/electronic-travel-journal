const fs = require("fs");
const assert = require("assert/strict");
const crypto = require("crypto");
const zlib = require("zlib");
const base = "http://127.0.0.1:8091";
const env = JSON.parse(fs.readFileSync("http-client.private.env.json", "utf8")).local;
const token = env.access;
const device = "idea-local";
const idem = () => crypto.randomUUID().replaceAll("-", "");
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

async function call(method, path, body, opts = {}) {
  const headers = { Authorization: "Bearer " + token, "X-Device-Id": device, "X-Client": "local-1", "X-Request-Id": idem(), "Content-Type": "application/json" };
  if (opts.idem) headers["Idempotency-Key"] = opts.idem;
  const res = await fetch(base + path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) });
  const json = await res.json();
  return { status: res.status, ...json };
}
const ok = (r, label) => {
  assert.equal(r.code, 0, label + " -> HTTP " + r.status + " " + JSON.stringify(r).slice(0, 600));
  return r.data;
};
const expectCode = (r, code, label) => {
  assert.equal(r.code, code, label + " -> " + JSON.stringify(r).slice(0, 400));
  assert.notEqual(r.status, 200, label + " should be an error status");
  console.log("PASS", label, "-> HTTP " + r.status + " code " + r.code + " " + r.message);
};
async function poll(taskId, label) {
  for (let i = 0; i < 100; i++) {
    const t = ok(await call("GET", "/tasks/" + taskId), label + " getTask");
    if (["succeeded", "failed", "cancelled", "timeout"].includes(t.status)) return t;
    await sleep(250);
  }
  throw new Error(label + " timeout waiting task " + taskId);
}
async function setConsent(me, value) {
  const r = ok(await call("PUT", "/me", { version: me.version, profile: { ...me.profile, trackConsent: value } }, { idem: idem() }), "updateMe trackConsent=" + value);
  return r;
}
function pngAlphaStats(buf) {
  assert.equal(buf.readUInt32BE(0), 0x89504e47, "PNG signature");
  assert.equal(buf.subarray(1, 4).toString("latin1"), "PNG");
  let pos = 8, width = 0, height = 0, colorType = 0, bitDepth = 0;
  const idats = [];
  while (pos < buf.length) {
    const len = buf.readUInt32BE(pos), type = buf.subarray(pos + 4, pos + 8).toString("latin1");
    const data = buf.subarray(pos + 8, pos + 8 + len);
    if (type === "IHDR") { width = data.readUInt32BE(0); height = data.readUInt32BE(4); bitDepth = data[8]; colorType = data[9]; }
    if (type === "IDAT") idats.push(data);
    pos += 12 + len;
  }
  assert.equal(bitDepth, 8, "PNG bit depth");
  const channels = colorType === 6 ? 4 : colorType === 2 ? 3 : colorType === 4 ? 2 : 0;
  assert.ok(channels >= 2, "PNG has alpha channel, colorType=" + colorType);
  const raw = zlib.inflateSync(Buffer.concat(idats));
  const stride = width * channels;
  const out = Buffer.alloc(height * stride);
  let zero = 0, opaque = 0, nonzero = 0;
  for (let y = 0; y < height; y++) {
    const filter = raw[y * (stride + 1)];
    for (let x = 0; x < stride; x++) {
      const rawv = raw[y * (stride + 1) + 1 + x];
      const left = x >= channels ? out[y * stride + x - channels] : 0;
      const up = y > 0 ? out[(y - 1) * stride + x] : 0;
      const ul = y > 0 && x >= channels ? out[(y - 1) * stride + x - channels] : 0;
      let v;
      if (filter === 0) v = rawv;
      else if (filter === 1) v = rawv + left;
      else if (filter === 2) v = rawv + up;
      else if (filter === 3) v = rawv + Math.floor((left + up) / 2);
      else { const p = left + up - ul, pa = Math.abs(p - left), pb = Math.abs(p - up), pc = Math.abs(p - ul); v = rawv + (pa <= pb && pa <= pc ? left : pb <= pc ? up : ul); }
      out[y * stride + x] = v & 0xff;
    }
  }
  const hasAlpha = channels === 4 || channels === 2;
  for (let y = 0; y < height; y++) for (let x = 0; x < width; x++) {
    const a = hasAlpha ? out[y * stride + x * channels + channels - 1] : 255;
    if (a === 0) zero++; else { nonzero++; if (a === 255) opaque++; }
  }
  return { width, height, colorType, zero, opaque, nonzero };
}

(async () => {
  const origMe = ok(await call("GET", "/me"), "me0");
  let me = origMe;
  try {
    const trip = ok(await call("POST", "/trips", { destination: "大理", days: 2, preferences: ["慢游", "古城"], travelers: 2 }, { idem: idem() }), "createTrip");
    const tid = trip.tripId;
    console.log("TRIP", tid);
    const pAck = ok(await call("POST", `/trips/${tid}/plans/generate`, { version: trip.version, mode: "walk" }, { idem: idem() }), "startPlan");
    const pTask = await poll(pAck.taskId, "plan");
    assert.equal(pTask.status, "succeeded", "plan succeeded " + JSON.stringify(pTask).slice(0, 300));
    let detail = ok(await call("GET", `/trips/${tid}`), "getTrip");
    let plan = detail.plan;
    let tr = detail.trip;
    console.log("PLAN v" + plan.planVersion, "trip v" + tr.version, "planVersion " + tr.planVersion);
    const stop1 = plan.days[0].stops[0], stop2 = plan.days[0].stops[1];
    const from0 = { lng: 100.164, lat: 25.694 };

    // ---------- 20.1 previewNav ----------
    const pv = ok(await call("POST", `/trips/${tid}/navigation/preview`, { planVersion: plan.planVersion, from: from0, nextStopId: stop1.stopId, mode: "walk" }), "previewNav");
    assert.equal(pv.provider, "amap");
    assert.equal(pv.mode, "walk");
    assert.equal(pv.nextStop.stopId, stop1.stopId);
    assert.equal(pv.nextStop.poi.poiId, stop1.poi.poiId);
    assert.ok(pv.polyline.length >= 2, "preview polyline >=2");
    assert.ok(pv.steps.length >= 1 && pv.steps.every((s) => typeof s.instruction === "string" && s.instruction.length > 0 && s.distanceM >= 0 && s.durationSec >= 0), "preview steps");
    assert.equal(pv.alternatives.length, 4);
    assert.deepEqual(pv.alternatives.map((a) => a.mode), ["walk", "drive", "transit", "cycle"]);
    for (const a of pv.alternatives) assert.ok(a.durationSec === null || (Number.isInteger(a.durationSec) && a.durationSec >= 0), "alt duration " + a.mode);
    assert.equal(pv.trafficLights, null);
    assert.equal(pv.traffic, null);
    assert.equal(pv.navId, undefined);
    console.log("PASS 20.1 previewNav mode=walk dist=" + pv.distanceM + " dur=" + pv.durationSec + " alts=" + pv.alternatives.map((a) => a.mode + ":" + a.durationSec).join("/"));
    const pvDrive = ok(await call("POST", `/trips/${tid}/navigation/preview`, { planVersion: plan.planVersion, from: from0, nextStopId: stop1.stopId, mode: "drive" }), "previewNav drive");
    assert.equal(pvDrive.mode, "drive");
    assert.ok(pvDrive.steps.length >= 1 && pvDrive.steps[0].instruction.length > 0);
    assert.ok(pvDrive.trafficLights === null || (Number.isInteger(pvDrive.trafficLights) && pvDrive.trafficLights >= 0), "drive trafficLights real or null");
    assert.ok(pvDrive.traffic === null || typeof pvDrive.traffic === "string", "drive traffic real or null");
    assert.notEqual(pvDrive.polyline[1].lng, pv.polyline[1].lng, "drive polyline differs from walk");
    expectCode(await call("POST", `/trips/${tid}/navigation/preview`, { planVersion: 99, from: from0, nextStopId: stop1.stopId, mode: "walk" }), 63002, "previewNav stale planVersion");
    expectCode(await call("POST", `/trips/${tid}/navigation/preview`, { planVersion: plan.planVersion, from: from0, nextStopId: "st_missing", mode: "walk" }), 63002, "previewNav unknown nextStopId");
    expectCode(await call("POST", `/trips/${tid}/navigation/preview`, { planVersion: plan.planVersion, from: { ...stop1.poi.location }, nextStopId: stop1.stopId, mode: "walk" }), 51005, "previewNav same point -> 51005");
    const badBody = await call("POST", `/trips/${tid}/navigation/preview`, { planVersion: plan.planVersion, from: from0, nextStopId: stop1.stopId, mode: "fly" });
    assert.notEqual(badBody.code, 0, "invalid mode rejected");

    // ---------- 20.2 startNav: consent + session ----------
    me = ok(await call("GET", "/me"), "me");
    me = await setConsent(me, false);
    expectCode(await call("POST", `/trips/${tid}/navigation`, { planVersion: plan.planVersion, from: from0, nextStopId: stop1.stopId, mode: "walk" }, { idem: idem() }), 63001, "startNav without trackConsent");
    me = await setConsent(me, true);
    const startKey = idem();
    const navReq = { planVersion: plan.planVersion, from: from0, nextStopId: stop1.stopId, mode: "walk" };
    const nav = ok(await call("POST", `/trips/${tid}/navigation`, navReq, { idem: startKey }), "startNav");
    assert.ok(nav.navId.startsWith("nav_"));
    assert.equal(nav.tripId, tid);
    assert.equal(nav.planVersion, plan.planVersion);
    assert.equal(nav.status, "active");
    assert.equal(nav.version, 1);
    assert.equal(nav.provider, "amap");
    assert.equal(nav.mode, "walk");
    assert.equal(nav.nextStop.stopId, stop1.stopId);
    assert.ok(nav.polyline.length >= 2);
    assert.equal(nav.alternatives.length, 4);
    assert.equal(nav.from, undefined, "internal from not leaked");
    assert.equal(nav.deviations, undefined, "internal deviations not leaked");
    const navReplay = ok(await call("POST", `/trips/${tid}/navigation`, navReq, { idem: startKey }), "startNav replay");
    assert.equal(navReplay.navId, nav.navId, "idempotent replay same session");
    console.log("PASS 20.2 startNav navId=" + nav.navId + " version=1");
    expectCode(await call("POST", `/trips/${tid}/navigation`, { ...navReq, planVersion: 99 }, { idem: idem() }), 63002, "startNav stale planVersion");

    // ---------- 20.3 readNav ----------
    let got = ok(await call("GET", `/navigation/${nav.navId}`), "readNav");
    assert.equal(got.navId, nav.navId);
    assert.equal(got.version, 1);
    assert.equal(got.status, "active");
    assert.deepEqual(got.polyline, nav.polyline);
    assert.equal(got.from, undefined);
    console.log("PASS 20.3 readNav refreshed active version=" + got.version);

    // ---------- 20.4 offroute ----------
    const t0 = Math.floor(Date.now() / 1000);
    const off1 = { lng: from0.lng + 0.02, lat: from0.lat + 0.012 };
    const det = ok(await call("POST", `/navigation/${nav.navId}/deviations`, { point: off1, sampledAt: t0, accuracyM: 15 }, { idem: idem() }), "offroute");
    assert.ok(det.deviationId.startsWith("dev_"));
    assert.ok(Number.isInteger(det.distanceM) && det.distanceM > 100, "deviation distanceM " + det.distanceM);
    assert.ok(Number.isInteger(det.lateSec) && det.lateSec >= 0, "lateSec");
    assert.ok(typeof det.nearest.lng === "number" && typeof det.nearest.lat === "number");
    assert.ok(Array.isArray(det.choices));
    for (const c of det.choices) {
      assert.ok(c.poi.poiId && c.poi.name && c.poi.coordinateSystem === "GCJ02");
      assert.ok(Number.isInteger(c.distanceM) && c.distanceM >= 0 && c.distanceM <= 1500);
      assert.ok(Number.isInteger(c.etaSec) && c.etaSec >= 0);
      assert.equal(c.rating, null);
      assert.ok(c.stayMin >= 1);
    }
    console.log("PASS 20.4 offroute deviationId=" + det.deviationId + " distanceM=" + det.distanceM + " lateSec=" + det.lateSec + " nearest=" + det.nearest.lng + "," + det.nearest.lat + " choices=" + det.choices.length);
    const detAgain = ok(await call("POST", `/navigation/${nav.navId}/deviations`, { point: off1, sampledAt: t0 + 10, accuracyM: 12 }, { idem: idem() }), "offroute dedupe");
    assert.equal(detAgain.deviationId, det.deviationId, "same off-route event returns same deviationId without duplicate prompt");
    let st = ok(await call("GET", `/navigation/${nav.navId}`), "readNav deviated");
    assert.equal(st.status, "deviated");
    assert.equal(st.version, 1, "deviation reporting does not bump action version");
    let dCheck = ok(await call("GET", `/trips/${tid}`), "getTrip after deviation");
    assert.equal(dCheck.plan.planVersion, plan.planVersion, "off-route never edits plan");
    assert.equal(dCheck.plan.days[0].stops.length, plan.days[0].stops.length);

    // ---------- 20.5 ignore ----------
    expectCode(await call("POST", `/navigation/${nav.navId}/actions`, { version: 99, planVersion: nav.planVersion, action: "ignore", deviationId: det.deviationId }, { idem: idem() }), 63002, "navDecision stale nav version");
    expectCode(await call("POST", `/navigation/${nav.navId}/actions`, { version: 1, planVersion: 99, action: "ignore", deviationId: det.deviationId }, { idem: idem() }), 63002, "navDecision stale planVersion");
    const missingDev = await call("POST", `/navigation/${nav.navId}/actions`, { version: 1, planVersion: 1, action: "ignore" }, { idem: idem() });
    assert.notEqual(missingDev.code, 0, "ignore requires deviationId");
    const ign = ok(await call("POST", `/navigation/${nav.navId}/actions`, { version: 1, planVersion: nav.planVersion, action: "ignore", deviationId: det.deviationId }, { idem: idem() }), "navDecision ignore");
    assert.equal(ign.version, 2);
    assert.equal(ign.status, "active");
    assert.deepEqual(ign.polyline, nav.polyline, "ignore keeps route");
    dCheck = ok(await call("GET", `/trips/${tid}`), "getTrip after ignore");
    assert.equal(dCheck.plan.planVersion, nav.planVersion, "ignore never adds stop");
    assert.equal(dCheck.plan.days[0].stops.length, plan.days[0].stops.length);
    console.log("PASS 20.5 ignore -> active version=" + ign.version + " plan untouched");

    // ---------- 20.5 add (plan + nav together) ----------
    const off2 = { lng: from0.lng - 0.03, lat: from0.lat + 0.02 };
    const det2 = ok(await call("POST", `/navigation/${nav.navId}/deviations`, { point: off2, sampledAt: t0 + 200, accuracyM: 20 }, { idem: idem() }), "offroute #2");
    assert.notEqual(det2.deviationId, det.devianceId || det.deviationId, "new deviation event gets new id after previous handled");
    assert.equal(det2.choices.length > 0 ? det2.choices[0].poi.poiId !== stop1.poi.poiId : true, true);
    const poiSearch = ok(await call("GET", "/map/pois?keyword=" + encodeURIComponent("崇圣寺三塔") + "&city=" + encodeURIComponent("大理")), "find POI for add");
    assert.ok(poiSearch.list.length > 0, "poi found");
    const addPoi = poiSearch.list[0].poiId;
    assert.notEqual(addPoi, stop1.poi.poiId, "added poi differs from current next stop");
    const noConfirm = await call("POST", `/navigation/${nav.navId}/actions`, { version: 2, planVersion: nav.planVersion, action: "add", deviationId: det2.deviationId, poiId: addPoi, from: off2 }, { idem: idem() });
    assert.notEqual(noConfirm.code, 0, "add requires decision=confirmed");
    const added = ok(await call("POST", `/navigation/${nav.navId}/actions`, { version: 2, planVersion: nav.planVersion, action: "add", deviationId: det2.deviationId, poiId: addPoi, decision: "confirmed", from: off2 }, { idem: idem() }), "navDecision add");
    assert.equal(added.version, 3);
    assert.equal(added.status, "active");
    assert.equal(added.planVersion, nav.planVersion + 1, "nav planVersion bumped by add");
    assert.equal(added.nextStop.poi.poiId, addPoi, "nav nextStop is the added POI");
    assert.ok(added.polyline.length >= 2 && added.steps.length >= 1);
    const afterAdd = ok(await call("GET", `/trips/${tid}`), "getTrip after add");
    assert.equal(afterAdd.plan.planVersion, added.planVersion, "6.2 plan.planVersion == 20.3 nav.planVersion");
    assert.equal(afterAdd.trip.planVersion, added.planVersion);
    assert.equal(afterAdd.trip.version, tr.version + 1, "trip.version bumped by add");
    const day1Stops = afterAdd.plan.days[0].stops;
    assert.equal(day1Stops.length, plan.days[0].stops.length + 1, "new stop inserted in day plan");
    const newStop = day1Stops.find((s) => s.stopId === added.nextStop.stopId);
    assert.ok(newStop, "nav nextStop exists in stored plan");
    assert.equal(newStop.poi.poiId, addPoi);
    assert.equal(newStop.activity, "顺路游览");
    assert.ok(newStop.stayMin >= 1);
    assert.equal(day1Stops[day1Stops.length - 1].stopId, plan.days[0].stops[plan.days[0].stops.length - 1].stopId, "existing stops kept");
    assert.equal(afterAdd.plan.days[0].segments.length, day1Stops.length - 1, "day segments rebuilt");
    assert.equal(afterAdd.plan.days[1].segments.length, plan.days[1].segments.length, "other day untouched");
    for (const seg of afterAdd.plan.days[0].segments) assert.ok(seg.polyline && seg.polyline.length >= 2 && seg.distanceM >= 0);
    const gotAfterAdd = ok(await call("GET", `/navigation/${nav.navId}`), "readNav after add");
    assert.equal(gotAfterAdd.version, 3);
    assert.equal(gotAfterAdd.planVersion, added.planVersion);
    assert.equal(gotAfterAdd.nextStop.stopId, added.nextStop.stopId, "readNav consistent with 6.2 plan");
    assert.equal(afterAdd.plan.days[0].segments[0].fromPoiId, day1Stops[0].poi.poiId, "segment chain valid");
    tr = afterAdd.trip;
    console.log("PASS 20.5 add -> nav version=3 planVersion=" + added.planVersion + " trip.version=" + tr.version + " day1 stops=" + day1Stops.length + " segments=" + afterAdd.plan.days[0].segments.length);

    // ---------- 20.5 switch ----------
    const noMode = await call("POST", `/navigation/${nav.navId}/actions`, { version: 3, planVersion: added.planVersion, action: "switch" }, { idem: idem() });
    assert.notEqual(noMode.code, 0, "switch requires mode");
    const sw = ok(await call("POST", `/navigation/${nav.navId}/actions`, { version: 3, planVersion: added.planVersion, action: "switch", mode: "drive", from: off2 }, { idem: idem() }), "navDecision switch");
    assert.equal(sw.version, 4);
    assert.equal(sw.mode, "drive");
    assert.equal(sw.status, "active");
    assert.ok(sw.steps.length >= 1 && sw.steps[0].instruction.length > 0, "switch refreshes steps for drive");
    assert.notDeepEqual(sw.polyline, added.polyline, "drive polyline differs");
    assert.equal(sw.nextStop.stopId, added.nextStop.stopId, "switch keeps target");
    const rdSw = ok(await call("GET", `/navigation/${nav.navId}`), "readNav after switch");
    assert.equal(rdSw.mode, "drive");
    assert.deepEqual(rdSw.steps, sw.steps);
    console.log("PASS 20.5 switch -> mode=" + rdSw.mode + " version=" + rdSw.version + " instruction=" + rdSw.steps[0].instruction);

    // ---------- 20.5 correct ----------
    const off3 = { lng: newStop.poi.location.lng + 0.015, lat: newStop.poi.location.lat + 0.01 };
    const det3 = ok(await call("POST", `/navigation/${nav.navId}/deviations`, { point: off3, sampledAt: t0 + 400, accuracyM: 18 }, { idem: idem() }), "offroute #3");
    const cor = ok(await call("POST", `/navigation/${nav.navId}/actions`, { version: 4, planVersion: added.planVersion, action: "correct", deviationId: det3.deviationId, from: off3 }, { idem: idem() }), "navDecision correct");
    assert.equal(cor.version, 5);
    assert.equal(cor.status, "active");
    assert.equal(cor.mode, "drive");
    assert.equal(cor.nextStop.stopId, added.nextStop.stopId, "correct keeps next stop");
    assert.equal(cor.planVersion, added.planVersion, "correct does not change planVersion");
    assert.ok(Math.abs(cor.polyline[0].lng - off3.lng) < 0.01 && Math.abs(cor.polyline[0].lat - off3.lat) < 0.01, "correct route starts near reported position");
    const tripAfterCor = ok(await call("GET", `/trips/${tid}`), "getTrip after correct");
    assert.equal(tripAfterCor.plan.planVersion, added.planVersion);
    assert.equal(tripAfterCor.trip.version, tr.version, "correct does not change trip version");
    console.log("PASS 20.5 correct -> only navigation updated version=" + cor.version);

    // ---------- 20.5 next ----------
    const nxt = ok(await call("POST", `/navigation/${nav.navId}/actions`, { version: 5, planVersion: added.planVersion, action: "next" }, { idem: idem() }), "navDecision next");
    assert.equal(nxt.version, 6);
    assert.equal(nxt.status, "active");
    assert.equal(nxt.nextStop.stopId, stop1.stopId, "next advances to the original next stop after the inserted one");
    assert.equal(nxt.nextStop.poi.poiId, stop1.poi.poiId);
    assert.ok(nxt.steps.length >= 1);
    console.log("PASS 20.5 next -> nextStop=" + nxt.nextStop.poi.name + " version=" + nxt.version);

    // ---------- 20.5 end ----------
    const ended = ok(await call("POST", `/navigation/${nav.navId}/actions`, { version: 6, planVersion: added.planVersion, action: "end" }, { idem: idem() }), "navDecision end");
    assert.equal(ended.status, "ended");
    assert.equal(ended.version, 7);
    const rdEnded = ok(await call("GET", `/navigation/${nav.navId}`), "readNav ended");
    assert.equal(rdEnded.status, "ended");
    assert.equal(rdEnded.version, 7);
    expectCode(await call("POST", `/navigation/${nav.navId}/actions`, { version: 7, planVersion: added.planVersion, action: "ignore", deviationId: det3.deviationId }, { idem: idem() }), 63002, "action on ended session");
    expectCode(await call("POST", `/navigation/${nav.navId}/deviations`, { point: off3, sampledAt: t0 + 500, accuracyM: 10 }, { idem: idem() }), 63002, "offroute on ended session");
    console.log("PASS 20.5 end -> ended version=7, collection stops (offroute rejected)");

    // ---------- old session vs replan ----------
    const nav2 = ok(await call("POST", `/trips/${tid}/navigation`, { planVersion: afterAdd.plan.planVersion, from: { ...stop1.poi.location }, nextStopId: stop2.stopId, mode: "walk" }, { idem: idem() }), "startNav #2");
    const ra = ok(await call("POST", `/trips/${tid}/plans/replan`, { version: tr.version, planVersion: afterAdd.plan.planVersion, mode: "walk" }, { idem: idem() }), "replan");
    const rt = await poll(ra.taskId, "replan");
    assert.equal(rt.status, "succeeded", "replan succeeded");
    const d3 = ok(await call("GET", `/trips/${tid}`), "getTrip after replan");
    assert.equal(d3.plan.planVersion, afterAdd.plan.planVersion + 1);
    tr = d3.trip;
    plan = d3.plan;
    expectCode(await call("GET", `/navigation/${nav2.navId}`), 63002, "old nav session invalid after plan changed");
    expectCode(await call("POST", `/navigation/${nav2.navId}/actions`, { version: 1, planVersion: plan.planVersion, action: "end" }, { idem: idem() }), 63002, "old session cannot act/update plan after replan");
    const d3b = ok(await call("GET", `/trips/${tid}`), "getTrip unchanged");
    assert.equal(d3b.plan.planVersion, plan.planVersion);
    console.log("PASS old nav session rejected after replan (63002), planVersion=" + plan.planVersion);

    // ---------- 21.5 routePreview (planned) ----------
    let matBefore = ok(await call("GET", `/trips/${tid}/materials?pageSize=50`), "materials before preview");
    let jrBefore = ok(await call("GET", `/trips/${tid}/journals`), "journals before preview");
    const pvKey = idem();
    const prev = ok(await call("POST", `/trips/${tid}/route-previews`, { source: "planned", sourceVersion: plan.planVersion }, { idem: pvKey }), "routePreview planned");
    assert.ok(prev.previewId.startsWith("prev_"));
    assert.ok(prev.expireAt > Math.floor(Date.now() / 1000));
    const prevReplay = ok(await call("POST", `/trips/${tid}/route-previews`, { source: "planned", sourceVersion: plan.planVersion }, { idem: pvKey }), "routePreview replay");
    assert.equal(prevReplay.previewId, prev.previewId, "Idempotency-Key replay same preview");
    const imgRes = await fetch(prev.url);
    assert.equal(imgRes.status, 200, "preview url download");
    assert.ok((imgRes.headers.get("content-type") || "").includes("image/png"));
    const png = Buffer.from(await imgRes.arrayBuffer());
    const stats = pngAlphaStats(png);
    assert.ok(stats.zero > stats.width * stats.height * 0.5, "transparent background pixel count " + stats.zero);
    assert.ok(stats.opaque > 100, "route/nodes drawn opaque " + stats.opaque);
    assert.equal(stats.width, 800); assert.equal(stats.height, 600);
    console.log("PASS 21.5 routePreview planned PNG " + stats.width + "x" + stats.height + " colorType=" + stats.colorType + " transparentPx=" + stats.zero + " opaquePx=" + stats.opaque);
    let matAfter = ok(await call("GET", `/trips/${tid}/materials?pageSize=50`), "materials after preview");
    let jrAfter = ok(await call("GET", `/trips/${tid}/journals`), "journals after preview");
    assert.equal(matAfter.total, matBefore.total, "preview does not write materials");
    assert.equal(jrAfter.total, jrBefore.total, "preview does not write journals");
    expectCode(await call("POST", `/trips/${tid}/route-previews`, { source: "planned", sourceVersion: plan.planVersion + 5 }, { idem: idem() }), 63005, "routePreview planned version conflict");
    expectCode(await call("POST", `/trips/${tid}/route-reviews`, { source: "planned", sourceVersion: 1 }, { idem: idem() }), 10404, "unknown route returns 10404");

    // ---------- actual track + preview ----------
    const samplesBody = { samples: [
      { sampleId: "b5-s1-" + idem().slice(0, 6), point: { lng: 100.164, lat: 25.694 }, sampledAt: t0, source: "gps", staySec: 0 },
      { sampleId: "b5-s2-" + idem().slice(0, 6), point: { lng: 100.172, lat: 25.702 }, sampledAt: t0 + 60, source: "gps", staySec: 30 },
      { sampleId: "b5-s3-" + idem().slice(0, 6), point: { lng: 100.180, lat: 25.708 }, sampledAt: t0 + 120, source: "gps", staySec: 0 },
    ] };
    ok(await call("POST", `/trips/${tid}/track-samples`, samplesBody, { idem: idem() }), "addSamples");
    const tb = ok(await call("POST", `/trips/${tid}/tracks`, { baseVersion: 0, decision: "confirmed" }, { idem: idem() }), "buildTrack");
    const tt = await poll(tb.taskId, "track");
    assert.equal(tt.status, "succeeded", "track task succeeded");
    const track = tt.result.trackResult;
    assert.equal(track.version, 1);
    const prevA = ok(await call("POST", `/trips/${tid}/route-previews`, { source: "actual", sourceVersion: track.version }, { idem: idem() }), "routePreview actual");
    const imgA = Buffer.from(await (await fetch(prevA.url)).arrayBuffer());
    const statsA = pngAlphaStats(imgA);
    assert.ok(statsA.zero > 0 && statsA.opaque > 50, "actual preview transparent + drawn");
    expectCode(await call("POST", `/trips/${tid}/route-previews`, { source: "actual", sourceVersion: track.version + 3 }, { idem: idem() }), 63005, "routePreview actual version conflict");
    console.log("PASS 21.5 routePreview actual PNG transparentPx=" + statsA.zero + " opaquePx=" + statsA.opaque);

    // ---------- 21.6 importMap library ----------
    expectCode(await call("POST", `/trips/${tid}/route-imports`, { previewId: "prev_missing", target: "library", decision: "confirmed" }, { idem: idem() }), 71004, "importMap unknown preview");
    const impLib = ok(await call("POST", `/trips/${tid}/route-imports`, { previewId: prev.previewId, target: "library", decision: "confirmed" }, { idem: idem() }), "importMap library");
    assert.ok(impLib.materialId.startsWith("m_"));
    assert.equal(impLib.journal, undefined);
    assert.equal(impLib.blockId, undefined);
    const mat = ok(await call("GET", `/materials/${impLib.materialId}`), "getMaterial route");
    assert.equal(mat.source, "route");
    assert.equal(mat.type, "image");
    assert.equal(mat.mimeType, "image/png");
    assert.equal(mat.width, 800); assert.equal(mat.height, 600);
    assert.equal(mat.usedInJournal, false);
    assert.ok(mat.filePath === undefined && mat.accessToken === undefined, "no internal path/token leaked");
    const matDl = await fetch(mat.url);
    assert.equal(matDl.status, 200, "route material url downloads");
    const matDlBytes = Buffer.from(await matDl.arrayBuffer());
    assert.equal(matDlBytes.subarray(1, 4).toString("latin1"), "PNG");
    assert.equal(matDlBytes.length, mat.size);
    const matsNow = ok(await call("GET", `/trips/${tid}/materials?pageSize=50`), "materials after library import");
    assert.equal(matsNow.total, matBefore.total + 1, "library import adds exactly one material");
    console.log("PASS 21.6 importMap library materialId=" + impLib.materialId + " source=route size=" + mat.size);

    // ---------- journal + importMap journal ----------
    const jTitle = "大理慢游手帐";
    const jBlocks = [
      { blockId: "blk_text_1", type: "title", runs: [{ text: jTitle }] },
      { blockId: "blk_text_2", type: "text", runs: [{ text: "第一天，我们去了崇圣寺三塔，风很轻。" }] },
      { blockId: "blk_text_3", type: "observation", runs: [{ text: "路边小店的一碗饵丝，是这次旅行最想记住的味道。" }] },
    ];
    const jCreate = ok(await call("POST", "/journals", { tripId: tid, title: jTitle, templateId: "tpl_clean", templateVersion: 1, blocks: jBlocks }, { idem: idem() }), "createJournal");
    const jid = jCreate.journalId;
    assert.equal(jCreate.version, 1);
    const impKey = idem();
    const impJournal = ok(await call("POST", `/trips/${tid}/route-imports`, { previewId: prev.previewId, target: "journal", journalId: jid, version: 1, decision: "confirmed" }, { idem: impKey }), "importMap journal");
    assert.ok(impJournal.materialId.startsWith("m_"));
    assert.equal(impJournal.materialId !== impLib.materialId, true, "independent material for journal import");
    assert.equal(impJournal.journal.journalId, jid);
    assert.equal(impJournal.journal.version, 2);
    assert.equal(impJournal.journal.blockCount, 4);
    assert.ok(impJournal.journal.updatedAt > 0);
    assert.ok(impJournal.blockId);
    const jGot = ok(await call("GET", `/journals/${jid}`), "getJournal after import");
    assert.equal(jGot.version, 2);
    assert.equal(jGot.blocks.length, 4);
    const rBlock = jGot.blocks[3];
    assert.equal(rBlock.blockId, impJournal.blockId);
    assert.equal(rBlock.type, "route");
    assert.equal(rBlock.materialId, impJournal.materialId);
    assert.equal(rBlock.routeSource, "planned");
    const impReplay = ok(await call("POST", `/trips/${tid}/route-imports`, { previewId: prev.previewId, target: "journal", journalId: jid, version: 1, decision: "confirmed" }, { idem: impKey }), "importMap journal replay");
    assert.deepEqual(impReplay, impJournal, "idempotent replay returns same receipt");
    expectCode(await call("POST", `/trips/${tid}/route-imports`, { previewId: prev.previewId, target: "journal", journalId: jid, version: 1, decision: "confirmed" }, { idem: idem() }), 70002, "importMap journal stale version conflict");
    const jGot2 = ok(await call("GET", `/journals/${jid}`), "getJournal after conflict");
    assert.equal(jGot2.version, 2);
    assert.equal(jGot2.blocks.length, 4, "conflict does not duplicate route block");
    const noJournalParams = await call("POST", `/trips/${tid}/route-imports`, { previewId: prev.previewId, target: "journal", decision: "confirmed" }, { idem: idem() });
    assert.notEqual(noJournalParams.code, 0, "journal target requires journalId+version");
    console.log("PASS 21.6 importMap journal blockId=" + impJournal.blockId + " journal version=2 blocks=4; replay/conflict safe");

    // ---------- 12.3 saveJournal after transform ----------
    const moved = jGot2.blocks.map((b) => b.blockId === rBlock.blockId ? { ...b, transform: { x: 120, y: 80, scale: 1.25, rotation: 15 } } : b);
    const jSaved = ok(await call("PUT", `/journals/${jid}`, { tripId: tid, title: jTitle, templateId: "tpl_clean", templateVersion: 1, version: 2, blocks: moved }, { idem: idem() }), "saveJournal with route transform");
    assert.equal(jSaved.version, 3);
    assert.equal(jSaved.blockCount, 4);
    const jGot3 = ok(await call("GET", `/journals/${jid}`), "getJournal after save");
    const savedRoute = jGot3.blocks.find((b) => b.type === "route");
    assert.deepEqual(savedRoute.transform, { x: 120, y: 80, scale: 1.25, rotation: 15 });
    const mRefs = ok(await call("GET", `/materials/${impJournal.materialId}/references`), "material references");
    assert.ok(mRefs.journalIds.includes(jid), "route material referenced by journal");
    const jv = jSaved.version;
    console.log("PASS 12.3 saveJournal keeps route block with transform, version=" + jv);

    // ---------- 23.2 makeShare ----------
    expectCode(await call("POST", "/share-packages", { journalId: jid, version: 1, format: "pdf", includeArchive: false }, { idem: idem() }), 70002, "makeShare stale version");
    expectCode(await call("POST", "/share-packages", { journalId: "j_missing", version: 1, format: "pdf", includeArchive: false }, { idem: idem() }), 70007, "makeShare missing journal");
    const ackPng = ok(await call("POST", "/share-packages", { journalId: jid, version: jv, format: "long_image", includeArchive: true }, { idem: idem() }), "makeShare long_image+archive");
    assert.equal(ackPng.taskType, "package");
    assert.equal(ackPng.status, "queued");
    const tPng = await poll(ackPng.taskId, "package png");
    assert.equal(tPng.status, "succeeded", "package long_image succeeded " + JSON.stringify(tPng).slice(0, 500));
    const prPng = tPng.result.packageResult;
    assert.equal(prPng.format, "long_image");
    assert.ok(prPng.summary.includes(jTitle) && prPng.summary.includes("崇圣寺三塔") && prPng.summary.includes("饵丝"), "copyable summary: " + prPng.summary);
    assert.equal(prPng.files.length, 2, "main png + archive on includeArchive=true");
    const f0 = prPng.files[0], f1 = prPng.files[1];
    assert.equal(f0.mimeType, "image/png"); assert.ok(f0.name.endsWith(".png")); assert.ok(f0.size > 1000);
    const dl0 = await fetch(f0.url);
    assert.equal(dl0.status, 200, "download long_image");
    const longPng = Buffer.from(await dl0.arrayBuffer());
    assert.equal(longPng.length, f0.size);
    const longStats = pngAlphaStats(longPng);
    assert.ok(longStats.width === 1080 && longStats.height > 800, "long image dims " + longStats.width + "x" + longStats.height);
    assert.ok(longStats.opaque > 10000);
    assert.equal(f1.mimeType, "application/zip"); assert.ok(f1.name.endsWith(".zip"));
    const dl1 = await fetch(f1.url);
    assert.equal(dl1.status, 200, "download archive");
    const zipBytes = Buffer.from(await dl1.arrayBuffer());
    assert.equal(zipBytes.subarray(0, 2).toString("latin1"), "PK");
    assert.equal(zipBytes.length, f1.size);
    assert.ok(zipBytes.includes(Buffer.from("journal.json")) && zipBytes.includes(Buffer.from("文案.txt")), "archive contains journal.json/文案.txt");
    assert.ok(f1.expireAt > Math.floor(Date.now() / 1000));
    console.log("PASS 23.2 long_image PNG " + longStats.width + "x" + longStats.height + " (" + f0.size + "B) + archive ZIP (" + f1.size + "B) downloaded");

    // pdf
    const ackPdf = ok(await call("POST", "/share-packages", { journalId: jid, version: jv, format: "pdf", includeArchive: false }, { idem: idem() }), "makeShare pdf");
    const tPdf = await poll(ackPdf.taskId, "package pdf");
    assert.equal(tPdf.status, "succeeded");
    const prPdf = tPdf.result.packageResult;
    assert.equal(prPdf.format, "pdf");
    assert.equal(prPdf.files.length, 1, "includeArchive=false -> single main file");
    assert.equal(prPdf.files[0].mimeType, "application/pdf");
    const pdfBytes = Buffer.from(await (await fetch(prPdf.files[0].url)).arrayBuffer());
    assert.equal(pdfBytes.subarray(0, 8).toString("latin1"), "%PDF-1.4");
    assert.ok(pdfBytes.subarray(-10).toString("latin1").includes("%%EOF"), "pdf ends with %%EOF");
    assert.equal(pdfBytes.length, prPdf.files[0].size);
    assert.ok(pdfBytes.includes(Buffer.from("/Filter /DCTDecode")) && pdfBytes.includes(Buffer.from("/Type /Page")));
    console.log("PASS 23.2 pdf " + pdfBytes.length + "B, pages=" + (pdfBytes.toString("latin1").match(/\/Type \/Page\b/g) || []).length);

    // xiaohongshu
    const ackX = ok(await call("POST", "/share-packages", { journalId: jid, version: jv, format: "xiaohongshu", includeArchive: false }, { idem: idem() }), "makeShare xiaohongshu");
    const tX = await poll(ackX.taskId, "package xhs");
    assert.equal(tX.status, "succeeded");
    const prX = tX.result.packageResult;
    assert.equal(prX.format, "xiaohongshu");
    assert.equal(prX.files.length, 1);
    assert.equal(prX.files[0].mimeType, "application/zip");
    const xBytes = Buffer.from(await (await fetch(prX.files[0].url)).arrayBuffer());
    assert.equal(xBytes.subarray(0, 2).toString("latin1"), "PK");
    assert.ok(xBytes.includes(Buffer.from("文案.txt")) && xBytes.includes(Buffer.from("图片/01.png")), "xhs zip has images + copy");
    const jAfterShare = ok(await call("GET", `/journals/${jid}`), "journal unchanged by share");
    assert.equal(jAfterShare.version, jv, "share never edits journal/never auto-posts");
    console.log("PASS 23.2 xiaohongshu ZIP " + prX.files[0].size + "B images+copy only, no auto publish (journal version stays " + jv + ")");

    // archive only -> no duplicate packaging
    const ackA = ok(await call("POST", "/share-packages", { journalId: jid, version: jv, format: "archive", includeArchive: true }, { idem: idem() }), "makeShare archive");
    const tA = await poll(ackA.taskId, "package archive");
    assert.equal(tA.status, "succeeded");
    const prA = tA.result.packageResult;
    assert.equal(prA.format, "archive");
    assert.equal(prA.files.length, 1, "format=archive never duplicates archive file");
    assert.equal(prA.files[0].mimeType, "application/zip");
    const aBytes = Buffer.from(await (await fetch(prA.files[0].url)).arrayBuffer());
    assert.equal(aBytes.subarray(0, 2).toString("latin1"), "PK");
    assert.equal(aBytes.length, prA.files[0].size);
    console.log("PASS 23.2 archive ZIP " + prA.files[0].size + "B single file even with includeArchive=true");

    // export link expiry / wrong token rejection
    const badTok = await fetch(f0.url.replace(/token=[^&]+/, "token=wrong"));
    assert.equal(badTok.status, 404, "export link rejects wrong token");

    // final plan/version sanity: 6.2 still consistent
    const fin = ok(await call("GET", `/trips/${tid}`), "final getTrip");
    assert.equal(fin.plan.planVersion, tr.planVersion);
    console.log("ALL B5 TESTS PASSED trip=" + tid + " journal=" + jid + " planVersion=" + fin.plan.planVersion);
  } finally {
    try { await setConsent(ok(await call("GET", "/me"), "me"), !!origMe.profile.trackConsent); } catch (e) { console.log("restore consent failed", e.message); }
  }
})().catch((e) => { console.error("FAILED", e && e.stack || e); process.exitCode = 1; });
