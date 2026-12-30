package com.traveljournal.user.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.traveljournal.common.Api;
import com.traveljournal.user.mapper.AccountMapper;
import com.traveljournal.user.mapper.ChallengeMapper;
import com.traveljournal.user.service.AccountService;
import com.traveljournal.user.service.ChallengeFailureRecorder;
import com.traveljournal.user.service.LoginService;
import com.traveljournal.user.service.UserService;
import com.traveljournal.user.service.SessionService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
public class UserController {

  private final Api api;

  private final SessionService sessions;

  private final LoginService login;
  private final AccountMapper accounts;
  private final ChallengeMapper challenges;
  private final ChallengeFailureRecorder failures;

  public UserController(
    Api api,
    SessionService sessions,
    LoginService login,
    AccountMapper accounts,
    ChallengeMapper challenges,
    ChallengeFailureRecorder failures
  ) {
    this.sessions = sessions;
    this.api = api;
    this.login = login;
    this.accounts = accounts;
    this.challenges = challenges;
    this.failures = failures;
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

  /** 14.2 申请验证码（本地联调使用固定验证码替身） */
  @RequestMapping(path = "/auth/challenges", method = RequestMethod.POST)
  public Object sendCode(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("sendCode", request, path, body, c ->
      login.sendCode(c)
    );
  }

  /** 14.3 注册或登录 */
  @RequestMapping(path = "/auth/sessions", method = RequestMethod.POST)
  public Object verifyLogin(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("verifyLogin", request, path, body, c ->
      login.verifyLogin(c)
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

  /** 14.10 确认注销账号 */
  @RequestMapping(path = "/me/deletion", method = RequestMethod.POST)
  public Object eraseAccount(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("eraseAccount", request, path, body, c ->
      new AccountService(c, accounts, challenges, sessions, failures).erase()
    );
  }

  /** 14.11 导出个人数据 */
  @RequestMapping(path = "/me/data-exports", method = RequestMethod.POST)
  public Object personalDownload(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("personalDownload", request, path, body, c ->
      new AccountService(c).personalDownload()
    );
  }
}
