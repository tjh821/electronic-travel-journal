package com.traveljournal.ledger.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.traveljournal.common.Api;
import com.traveljournal.ledger.service.LedgerService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
public class LedgerController {

  private final Api api;

  public LedgerController(Api api) {
    this.api = api;
  }

  /** 19.1 查询旅行统计与分类金额 */
  @RequestMapping(path = "/trips/{tripId}/ledger", method = RequestMethod.GET)
  public Object ledger(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("ledger", request, path, body, c ->
      new LedgerService(c).ledger()
    );
  }

  /** 19.2 修改旅行预算 */
  @RequestMapping(path = "/trips/{tripId}/budget", method = RequestMethod.PUT)
  public Object budget(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("budget", request, path, body, c ->
      new LedgerService(c).budget()
    );
  }

  /** 19.3 按类别查询流水 */
  @RequestMapping(path = "/trips/{tripId}/expenses", method = RequestMethod.GET)
  public Object expenses(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("expenses", request, path, body, c ->
      new LedgerService(c).expenses()
    );
  }

  /** 19.4 手动补记 */
  @RequestMapping(
    path = "/trips/{tripId}/expenses",
    method = RequestMethod.POST
  )
  public Object createExpense(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("createExpense", request, path, body, c ->
      new LedgerService(c).createExpense()
    );
  }

  /** 19.5 修改已确认流水 */
  @RequestMapping(path = "/expenses/{expenseId}", method = RequestMethod.PUT)
  public Object editExpense(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("editExpense", request, path, body, c ->
      new LedgerService(c).editExpense()
    );
  }

  /** 19.6 删除流水 */
  @RequestMapping(path = "/expenses/{expenseId}", method = RequestMethod.DELETE)
  public Object deleteExpense(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("deleteExpense", request, path, body, c ->
      new LedgerService(c).deleteExpense()
    );
  }
}
