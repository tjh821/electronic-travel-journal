package com.traveljournal.trip.service;

import static com.traveljournal.common.Data.*;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import com.traveljournal.common.*;
import java.util.*;

public class TripService extends Base {

  public TripService(Data c) {
    super(c);
  }

  private ObjectNode counts(ObjectNode t) {
    String k = t.path("tripId").asText();
    return t
      .put("materialCount", c.list("material", k).size())
      .put("journalCount", c.list("journal", k).size());
  }

  private ObjectNode apply(ObjectNode t, JsonNode input) {
    t.setAll(select(input, "destination days"));
    check(!t.path("destination").asText().isBlank(), 10001);
    String date = input.path("startDate").asText(null);
    t.set(
      "preferences",
      input.path("preferences").isArray()
        ? input.get("preferences")
        : JSON.createArrayNode()
    );
    t.put("travelers", input.path("travelers").asInt(1))
      .put("startDate", date)
      .put(
        "endDate",
        date == null
          ? null
          : java.time.LocalDate.parse(date)
              .plusDays(t.path("days").asInt() - 1)
              .toString()
      )
      .put("updatedAt", now());
    String k = t.path("tripId").asText();
    return c.put("trip", k, k, counts(t));
  }

  public Object createTrip() {
    String k = id();
    c.put(
      "budget",
      k,
      k,
      obj("currency", "CNY", "budgetMinor", null, "version", 1)
    );
    return apply(
      obj(
        "tripId",
        k,
        "createdAt",
        now(),
        "version",
        1,
        "planVersion",
        0,
        "activeTaskId",
        null,
        "status",
        "draft"
      ),
      b
    );
  }

  public Object listTrips() {
    var all = c.list("trip", null);
    all.forEach(this::counts);
    return page(all);
  }

  public Object editTrip() {
    var t = c.get("trip", trip);
    check(t.path("planVersion").asInt() == 0, 52006);
    check(!t.hasNonNull("activeTaskId"), 52003);
    return apply(t.put("version", version(t, 52002)), b.get("requirements"));
  }

  public Object getTrip() {
    var out = obj("trip", counts(c.get("trip", trip)));
    var plan = c.find("plan", trip);
    if (plan != null) out.set("plan", plan);
    return out;
  }

  public Object changeTripState() {
    var t = counts(c.get("trip", trip));
    String state = s("status");
    check(
      switch (t.path("status").asText()) {
        case "draft" -> state.equals("active");
        case "active" -> state.equals("ended");
        case "ended" -> state.equals("archived") ||
          (state.equals("journaled") && t.path("journalCount").asInt() > 0);
        case "journaled" -> state.equals("archived");
        default -> false;
      },
      52006
    );
    return c.put(
      "trip",
      trip,
      trip,
      t
        .put("version", version(t, 52002))
        .put("status", state)
        .put("updatedAt", now())
    );
  }

  private void choose(String key) {
    var v = profile();
    c.put(
      "profile",
      c.user,
      "",
      v.put("currentTripId", key).put("version", v.path("version").asInt() + 1)
    );
  }

  public Object chooseTrip() {
    c.get("trip", trip);
    choose(trip);
    return dashboard();
  }

  public Object dashboard() {
    String current = profile().path("currentTripId").asText(null);
    var recent = JSON.createArrayNode();
    var home = obj("currentTripId", current);
    for (var t : c.list("trip", null)) {
      String k = t.path("tripId").asText();
      var card = select(counts(t), "materialCount journalCount");
      card.set("trip", t);
      card
        .put(
          "spentMinor",
          c
            .list("expense", k)
            .stream()
            .mapToLong(e -> e.path("amountMinor").asLong())
            .sum()
        )
        .put("currency", c.get("budget", k).path("currency").asText());
      if (k.equals(current)) home.set("current", card);
      if (recent.size() < 5) recent.add(card);
    }
    home.set("recent", recent);
    return home;
  }

  public Object eraseTrip() {
    version(c.get("trip", trip), 52002);
    if (trip.equals(profile().path("currentTripId").asText())) choose(null);
    for (String table : "trip budget expense message record receipt journal task material batch finding draft sample track publication post plan poi".split(
      " "
    ))
      c.db.documents(table).removeTrip(c.user, trip);
    return done();
  }
}
