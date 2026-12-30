const fs = require("fs");
const assert = require("assert/strict");
const crypto = require("crypto");
const base = "http://127.0.0.1:8091";
const env = JSON.parse(fs.readFileSync("http-client.private.env.json", "utf8")).local;
const token = env.access;
const device = "idea-local";
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

async function call(method, path, body, opts = {}) {
  const headers = { Authorization: "Bearer " + token, "X-Device-Id": device, "X-Client": "local-1", "X-Request-Id": idem(), "Content-Type": "application/json" };
  if (opts.idem) headers["Idempotency-Key"] = opts.idem;
  const res = await fetch(base + path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) });
  const json = await res.json();
  return { status: res.status, ...json };
}
const idem = () => crypto.randomUUID().replaceAll("-", "");
const ok = (r, label) => {
  assert.equal(r.code, 0, label + " -> " + JSON.stringify(r).slice(0, 300));
  return r.data;
};
async function poll(taskId, label) {
  for (let i = 0; i < 60; i++) {
    const t = ok(await call("GET", "/tasks/" + taskId), label + " getTask");
    if (["succeeded", "failed", "cancelled", "timeout"].includes(t.status)) return t;
    await sleep(300);
  }
  throw new Error(label + " timeout waiting task " + taskId);
}

(async () => {
  // 5.1 search
  const q = new URLSearchParams({ keyword: "古城", city: "大理", pageNum: "1", pageSize: "5" });
  const page = ok(await call("GET", "/map/pois?" + q), "searchPois");
  assert.ok(page.list.length >= 1 && page.list.length <= 5);
  assert.ok(page.list.every((p) => p.coordinateSystem === "GCJ02" && p.location.lng && p.location.lat));
  assert.ok(page.list.some((p) => p.name.includes("古城")));
  console.log("PASS 5.1 searchPois", page.list.map((p) => p.name).join(","), "total=" + page.total);
  const empty = ok(await call("GET", "/map/pois?keyword=zzzz不存在&city=大理"), "empty search");
  assert.equal(empty.total, 0);
  assert.deepEqual(empty.list, []);
  console.log("PASS 5.1 empty search -> empty page");
  // 5.2 nearby
  const near = ok(await call("GET", "/map/pois/nearby?lng=100.164&lat=25.694&radiusM=3000&pageSize=50"), "nearby");
  assert.ok(near.total >= 1);
  for (let i = 1; i < near.list.length; i++) assert.ok(near.list[i - 1].distanceM <= near.list[i].distanceM);
  assert.ok(near.list.every((p) => p.distanceM <= 3000));
  console.log("PASS 5.2 nearby sorted", near.list.slice(0, 3).map((p) => p.name + ":" + p.distanceM).join(" "));
  const bad = await call("GET", "/map/pois/nearby?lng=200&lat=25");
  assert.equal(bad.code, 10001);
  console.log("PASS 5.2 invalid lng rejected", bad.code);
  // 5.3 route
  const a = near.list[0], b = near.list[1];
  const seg = ok(await call("POST", "/map/routes", { fromPoiId: a.poiId, toPoiId: b.poiId, mode: "walk" }), "route");
  assert.equal(seg.fromPoiId, a.poiId); assert.equal(seg.mode, "walk"); assert.ok(seg.distanceM > 0 && seg.durationSec > 0);
  assert.ok(seg.polyline.length >= 2); assert.equal(seg.coordinateSystem, "GCJ02");
  console.log("PASS 5.3 route", seg.distanceM + "m/" + seg.durationSec + "s", "polyline=" + seg.polyline.length);
  const nr = await call("POST", "/map/routes", { fromPoiId: a.poiId, toPoiId: a.poiId, mode: "walk" });
  assert.equal(nr.code, 51005);
  console.log("PASS 5.3 unreachable -> 51005");

  // create trip
  const trip = ok(await call("POST", "/trips", { destination: "大理", days: 3, preferences: ["慢游", "古城"], travelers: 1 }, { idem: idem() }), "createTrip");
  const tid = trip.tripId;
  assert.equal(trip.version, 1); assert.equal(trip.planVersion, 0);
  console.log("TRIP", tid, "version=" + trip.version);
  // 6.1
  const ack = ok(await call("POST", `/trips/${tid}/plans/generate`, { version: 1, mode: "walk" }, { idem: idem() }), "startPlan");
  assert.equal(ack.taskType, "plan"); assert.equal(ack.status, "queued");
  console.log("PASS 6.1 accepted", JSON.stringify(ack));
  // stale version rejected
  const stale = await call("POST", `/trips/${tid}/plans/generate`, { version: 9, mode: "walk" }, { idem: idem() });
  assert.equal(stale.code, 52002);
  console.log("PASS 6.1 stale version -> 52002");
  const t1 = await poll(ack.taskId, "plan");
  assert.equal(t1.status, "succeeded", JSON.stringify(t1).slice(0, 400));
  const plan1 = t1.result.planResult;
  assert.equal(plan1.planVersion, 1); assert.equal(plan1.mode, "walk"); assert.equal(plan1.days.length, 3);
  for (const d of plan1.days) {
    assert.equal(d.stops.length - 1, d.segments.length, "segments count day " + d.day);
    for (const s of d.segments) assert.ok(s.fromPoiId && s.toPoiId && s.distanceM > 0 && s.polyline.length >= 2 && s.mode === "walk");
  }
  console.log("PASS 6.1 plan succeeded planVersion=1 days=" + plan1.days.map((d) => d.stops.length).join("/"));
  let detail = ok(await call("GET", "/trips/" + tid), "getTrip");
  assert.equal(detail.trip.version, 2); assert.equal(detail.trip.planVersion, 1); assert.ok(!detail.trip.activeTaskId);
  assert.equal(detail.plan.planVersion, 1);
  console.log("PASS 6.2 reads plan; trip.version=2 planVersion=1 activeTaskId cleared");
  const again = await call("POST", `/trips/${tid}/plans/generate`, { version: 2, mode: "walk" }, { idem: idem() });
  assert.equal(again.code, 52006);
  console.log("PASS 6.1 with existing plan -> 52006");

  // 6.3 replan with schedule: day1 keep first stop, replace second with new POI, drop third; keep day2/3
  const all = ok(await call("GET", "/map/pois?keyword=洱海&city=大理"), "search 洱海");
  const newPoi = all.list.find((p) => !plan1.days[0].stops.some((s) => s.poi.poiId === p.poiId)) || all.list[0];
  const schedule = plan1.days.map((d) => ({
    day: d.day, theme: d.theme + (d.day === 1 ? "·改" : ""),
    stops: d.day === 1
      ? [
          { stopId: d.stops[0].stopId, poiId: d.stops[0].poi.poiId, activity: "慢逛古城", stayMin: 150 },
          { poiId: newPoi.poiId, activity: "洱海边散步", stayMin: 120 },
        ]
      : d.stops.map((s) => ({ stopId: s.stopId, poiId: s.poi.poiId, activity: s.activity, stayMin: s.stayMin })),
  }));
  const idemReplan = idem();
  const ack2 = ok(await call("POST", `/trips/${tid}/plans/replan`, { version: 2, planVersion: 1, mode: "drive", schedule }, { idem: idemReplan }), "replan");
  assert.equal(ack2.taskType, "replan");
  const replay = ok(await call("POST", `/trips/${tid}/plans/replan`, { version: 2, planVersion: 1, mode: "drive", schedule }, { idem: idemReplan }), "replan replay");
  assert.equal(replay.taskId, ack2.taskId);
  console.log("PASS 6.3 accepted + idempotent replay");
  const t2 = await poll(ack2.taskId, "replan");
  assert.equal(t2.status, "succeeded", JSON.stringify(t2).slice(0, 400));
  const plan2 = t2.result.planResult;
  assert.equal(plan2.planId, plan1.planId); assert.equal(plan2.planVersion, 2); assert.equal(plan2.mode, "drive"); assert.equal(plan2.days.length, 3);
  const d1 = plan2.days[0];
  assert.equal(d1.theme, plan1.days[0].theme + "·改");
  assert.equal(d1.stops.length, 2); assert.equal(d1.segments.length, 1);
  assert.equal(d1.stops[0].stopId, plan1.days[0].stops[0].stopId);
  assert.equal(d1.stops[0].activity, "慢逛古城"); assert.equal(d1.stops[0].stayMin, 150);
  assert.equal(d1.stops[1].poi.poiId, newPoi.poiId); assert.ok(d1.stops[1].stopId !== plan1.days[0].stops[1].stopId);
  assert.equal(d1.segments[0].mode, "drive"); assert.equal(d1.segments[0].fromPoiId, d1.stops[0].poi.poiId); assert.equal(d1.segments[0].toPoiId, newPoi.poiId);
  // day2/3 stop ids preserved and recomputed as drive
  for (let i = 1; i < 3; i++) {
    assert.deepEqual(plan2.days[i].stops.map((s) => s.stopId), plan1.days[i].stops.map((s) => s.stopId));
    assert.ok(plan2.days[i].segments.every((s) => s.mode === "drive"));
  }
  detail = ok(await call("GET", "/trips/" + tid), "getTrip 2");
  assert.equal(detail.trip.version, 3); assert.equal(detail.trip.planVersion, 2); assert.ok(!detail.trip.activeTaskId);
  assert.equal(detail.plan.planVersion, 2);
  console.log("PASS 6.3 replan succeeded: stopId kept, new stop added, segments N-1, drive, versions 3/2");
  const staleReplan = await call("POST", `/trips/${tid}/plans/replan`, { version: 2, planVersion: 2, mode: "walk" }, { idem: idem() });
  assert.equal(staleReplan.code, 52002);
  console.log("PASS 6.3 stale version -> 52002");
  const badReplan = await call("POST", `/trips/${tid}/plans/replan`, { version: 3, planVersion: 2, mode: "walk", schedule: [{ day: 1, theme: "x", stops: [] }] }, { idem: idem() });
  assert.equal(badReplan.code, 52004);
  console.log("PASS 6.3 incomplete days -> 52004");
  // requirements only (preferences changed), same day count -> keeps schedule
  const ack3 = ok(await call("POST", `/trips/${tid}/plans/replan`, { version: 3, planVersion: 2, mode: "walk", requirements: { destination: "大理", days: 3, preferences: ["美食"], travelers: 2, startDate: "2027-01-01" } }, { idem: idem() }), "replan requirements");
  const t3 = await poll(ack3.taskId, "replan req");
  assert.equal(t3.status, "succeeded", JSON.stringify(t3).slice(0, 400));
  assert.equal(t3.result.planResult.planVersion, 3);
  assert.deepEqual(t3.result.planResult.days[0].stops.map((s) => s.stopId), plan2.days[0].stops.map((s) => s.stopId));
  const tripAfter = ok(await call("GET", "/trips/" + tid), "getTrip 3");
  assert.equal(tripAfter.trip.travelers, 2); assert.equal(tripAfter.trip.startDate, "2027-01-01"); assert.equal(tripAfter.trip.endDate, "2027-01-03");
  assert.deepEqual(tripAfter.trip.preferences, ["美食"]);
  console.log("PASS 6.3 requirements applied at commit; planVersion=3; itinerary preserved");
  const destChange = await call("POST", `/trips/${tid}/plans/replan`, { version: 4, planVersion: 3, mode: "walk", requirements: { destination: "丽江", days: 3 } }, { idem: idem() });
  assert.equal(destChange.code, 52004);
  console.log("PASS 6.3 destination change rejected -> 52004");

  // cancel: enqueue replan then cancel
  const ack4 = ok(await call("POST", `/trips/${tid}/plans/replan`, { version: 4, planVersion: 3, mode: "drive" }, { idem: idem() }), "replan for cancel");
  const cancelled = ok(await call("POST", `/tasks/${ack4.taskId}/cancel`, undefined, { idem: idem() }), "cancel");
  assert.equal(cancelled.status, "cancelled"); assert.equal(cancelled.errorCode, 60003);
  const afterCancel = ok(await call("GET", "/trips/" + tid));
  assert.ok(!afterCancel.trip.activeTaskId);
  await sleep(1800);
  const t4 = ok(await call("GET", "/tasks/" + ack4.taskId));
  assert.equal(t4.status, "cancelled");
  const afterCancel2 = ok(await call("GET", "/trips/" + tid));
  assert.equal(afterCancel2.plan.planVersion, 3); assert.equal(afterCancel2.trip.version, 4);
  console.log("PASS cancel queued plan job: not executed, old plan kept, version unchanged");

  // 15.5 recommendations
  const rec = ok(await call("POST", "/destinations/recommendations", { description: "5天，预算3000元，喜欢慢游和古城" }), "recommend");
  assert.equal(rec.parsed.days, 5); assert.equal(rec.parsed.budgetMinor, 300000); assert.ok(rec.parsed.preferences.includes("慢游") && rec.parsed.preferences.includes("古城"));
  assert.ok(rec.list.length >= 2); for (const it of rec.list) { assert.ok(it.match >= 0 && it.match <= 100 && it.reason.length > 5 && it.perPersonMinor >= 0); }
  console.log("PASS 15.5 recommend", rec.list.map((i) => `${i.destination}:${i.match}`).join(" "));
  const rec2 = ok(await call("POST", "/destinations/recommendations", { description: "5天，预算3000元，喜欢慢游和古城", exclude: rec.list.map((i) => i.destination) }), "recommend exclude");
  assert.ok(rec2.list.length >= 2); assert.ok(rec2.list.every((i) => !rec.list.some((x) => x.destination === i.destination)));
  assert.deepEqual(rec2.parsed.exclude.sort(), rec.list.map((i) => i.destination).sort());
  console.log("PASS 15.5 exclude honored; 换一批 ->", rec2.list.map((i) => i.destination).join(","));
  const rec3 = ok(await call("POST", "/destinations/recommendations", { description: "想去暖和的地方躺平", days: 7, budgetMinor: 500000, preferences: ["海边", "亲子"] }), "recommend overrides");
  assert.equal(rec3.parsed.days, 7); assert.equal(rec3.parsed.budgetMinor, 500000); assert.deepEqual(rec3.parsed.preferences, ["海边", "亲子"]);
  assert.ok(rec3.list.length >= 2);
  console.log("PASS 15.5 overrides", rec3.list.map((i) => `${i.destination}:${i.match}`).join(" "));
  console.log("ALL B2 TESTS PASSED trip=" + tid);
})().catch((e) => { console.error("FAILED", e); process.exit(1); });
