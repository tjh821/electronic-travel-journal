package com.traveljournal.assistant.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.traveljournal.assistant.service.AssistantService;
import com.traveljournal.common.Api;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
public class AssistantController {

  private final Api api;

  public AssistantController(Api api) {
    this.api = api;
  }

  /** 16.1 发送图文、语音、视频或指令 */
  @RequestMapping(path = "/assistant/messages", method = RequestMethod.POST)
  public Object sendMessage(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("sendMessage", request, path, body, c ->
      new AssistantService(c).sendMessage()
    );
  }

  /** 16.2 分页读取聊天历史 */
  @RequestMapping(path = "/trips/{tripId}/messages", method = RequestMethod.GET)
  public Object history(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("history", request, path, body, c ->
      new AssistantService(c).history()
    );
  }

  /** 16.4 查看待整理和已整理记录 */
  @RequestMapping(path = "/trips/{tripId}/records", method = RequestMethod.GET)
  public Object records(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("records", request, path, body, c ->
      new AssistantService(c).records()
    );
  }

  /** 16.5 补充原始记录 */
  @RequestMapping(
    path = "/records/{recordId}/notes",
    method = RequestMethod.POST
  )
  public Object appendNote(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("appendNote", request, path, body, c ->
      new AssistantService(c).appendNote()
    );
  }

  /** 16.6 删除原始记录 */
  @RequestMapping(path = "/records/{recordId}", method = RequestMethod.DELETE)
  public Object removeRecord(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("removeRecord", request, path, body, c ->
      new AssistantService(c).removeRecord()
    );
  }

  /** 16.3 补充信息或确认指令 */
  @RequestMapping(
    path = "/assistant/commands/{commandId}/decision",
    method = RequestMethod.POST
  )
  public Object answerCommand(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("answerCommand", request, path, body, c ->
      new AssistantService(c).answerCommand()
    );
  }
}
