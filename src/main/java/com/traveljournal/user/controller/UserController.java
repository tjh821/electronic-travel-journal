package com.traveljournal.user.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.traveljournal.common.Api;
import com.traveljournal.user.service.UserService;
import com.traveljournal.user.service.SessionService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
public class UserController {

  private final Api api;

  private final SessionService sessions;

  public UserController(Api api, SessionService sessions) {
    this.sessions = sessions;
    this.api = api;
  }

  /** 14.1 获取最新协议 */
  @RequestMapping(path = "/policies", method = RequestMethod.GET)
  public Object policies(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("policies", request, path, body, c ->
      new UserService(c, sessions).policies()
    );
  }

  /** 14.4 进入游客模式 */
  @RequestMapping(path = "/auth/guests", method = RequestMethod.POST)
  public Object guest(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("guest", request, path, body, c ->
      new UserService(c, sessions).guest()
    );
  }

  /** 14.5 刷新登录状态 */
  @RequestMapping(path = "/auth/refresh", method = RequestMethod.POST)
  public Object refresh(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("refresh", request, path, body, c ->
      new UserService(c, sessions).refresh()
    );
  }

  /** 14.6 退出当前会话 */
  @RequestMapping(
    path = "/auth/sessions/current",
    method = RequestMethod.DELETE
  )
  public Object logout(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("logout", request, path, body, c ->
      new UserService(c, sessions).logout()
    );
  }

  /** 14.7 更新协议同意记录 */
  @RequestMapping(path = "/me/consents", method = RequestMethod.POST)
  public Object acceptPolicy(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("acceptPolicy", request, path, body, c ->
      new UserService(c, sessions).acceptPolicy()
    );
  }

  /** 14.8 读取当前账号 */
  @RequestMapping(path = "/me", method = RequestMethod.GET)
  public Object me(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("me", request, path, body, c -> new UserService(c, sessions).me());
  }

  /** 14.9 更新资料和授权 */
  @RequestMapping(path = "/me", method = RequestMethod.PUT)
  public Object updateMe(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("updateMe", request, path, body, c ->
      new UserService(c, sessions).updateMe()
    );
  }
}
