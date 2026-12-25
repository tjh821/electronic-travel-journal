package com.traveljournal.notebook.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.traveljournal.common.Api;
import com.traveljournal.notebook.service.NotebookService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
public class NotebookController {

  private final Api api;

  public NotebookController(Api api) {
    this.api = api;
  }

  /** 12.1 加载手帐模板 */
  @RequestMapping(path = "/journal-templates", method = RequestMethod.GET)
  public Object listTemplates(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("listTemplates", request, path, body, c ->
      new NotebookService(c).listTemplates()
    );
  }

  /** 12.2 新建混排手帐 */
  @RequestMapping(path = "/journals", method = RequestMethod.POST)
  public Object createJournal(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("createJournal", request, path, body, c ->
      new NotebookService(c).createJournal()
    );
  }

  /** 12.3 保存整本手帐 */
  @RequestMapping(path = "/journals/{id}", method = RequestMethod.PUT)
  public Object saveJournal(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("saveJournal", request, path, body, c ->
      new NotebookService(c).saveJournal()
    );
  }

  /** 12.5 恢复手帐编辑内容 */
  @RequestMapping(path = "/journals/{id}", method = RequestMethod.GET)
  public Object getJournal(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("getJournal", request, path, body, c ->
      new NotebookService(c).getJournal()
    );
  }

  /** 12.6 删除手帐 */
  @RequestMapping(path = "/journals/{id}", method = RequestMethod.DELETE)
  public Object removeJournal(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("removeJournal", request, path, body, c ->
      new NotebookService(c).removeJournal()
    );
  }

  /** 12.4 查看旅行下的手帐 */
  @RequestMapping(path = "/trips/{tripId}/journals", method = RequestMethod.GET)
  public Object listJournals(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("listJournals", request, path, body, c ->
      new NotebookService(c).listJournals()
    );
  }
}
