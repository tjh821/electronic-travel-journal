package com.traveljournal.ledger.service;

import static com.traveljournal.common.Data.*;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import com.traveljournal.common.*;
import java.util.*;

public class LedgerService extends Base {

  public LedgerService(Data c) {
    super(c);
  }

  public Object ledger() {
    int n = c.get("trip", trip).path("travelers").asInt();
    var budget = c.get("budget", trip);
    var totals = new LinkedHashMap<String, Long>();
    for (String k : "transport lodging food ticket other".split(" "))
      totals.put(k, 0L);
    for (var e : rows("expense"))
      totals.merge(
        e.path("category").asText(),
        e.path("amountMinor").asLong(),
        Long::sum
      );
    long sum = totals.values().stream().mapToLong(Long::longValue).sum();
    return obj(
      "tripId",
      trip,
      "budget",
      budget,
      "totalMinor",
      sum,
      "travelers",
      n,
      "perPersonMinor",
      (sum + n / 2) / n,
      "budgetStatus",
      !budget.hasNonNull("budgetMinor")
        ? "unset"
        : sum > budget.path("budgetMinor").asLong()
          ? "over"
          : "within",
      "categories",
      totals
        .entrySet()
        .stream()
        .map(e -> obj("category", e.getKey(), "amountMinor", e.getValue()))
        .toList()
    );
  }

  public Object budget() {
    var v = c.get("budget", trip);
    int next = version(v, 62002);
    check(
      s("currency").equals(v.path("currency").asText()) ||
        rows("expense").isEmpty(),
      62003
    );
    invalidate(trip);
    return c.put("budget", trip, trip, b.put("version", next));
  }

  public Object expenses() {
    var list = rows("expense");
    list.sort(
      Comparator.<ObjectNode>comparingLong(v -> v.path("occurredAt").asLong())
        .thenComparing(v -> v.path("expenseId").asText())
        .reversed()
    );
    return page(list);
  }

  private Object save(ObjectNode v, String t) {
    var tr = c.get("trip", t);
    int n = b.path("splitCount").asInt();
    check(
      n <= tr.path("travelers").asInt() &&
        (!s("splitMode").equals("personal") || n == 1),
      62001
    );
    check(
      s("currency").equals(c.get("budget", t).path("currency").asText()),
      62003
    );
    int next = v.has("version") ? version(v, 62002) : 1;
    v.setAll(b);
    invalidate(t);
    return c.put(
      "expense",
      v.path("expenseId").asText(),
      t,
      v.put("version", next).put("updatedAt", now())
    );
  }

  public Object createExpense() {
    return save(
      obj("expenseId", id(), "tripId", trip, "source", "manual"),
      trip
    );
  }

  public Object editExpense() {
    var v = c.get("expense", p("expenseId"));
    return save(v, v.path("tripId").asText());
  }

  public Object deleteExpense() {
    var v = c.get("expense", p("expenseId"));
    version(v, 62002);
    c.remove("expense", p("expenseId"));
    invalidate(v.path("tripId").asText());
    return done();
  }
}
