package com.traveljournal.community.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.traveljournal.common.Api;
import com.traveljournal.community.service.CommunityService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
public class CommunityController {

  private final Api api;

  public CommunityController(Api api) {
    this.api = api;
  }

  /** 22.2 查询作者发布状态 */
  @RequestMapping(
    path = "/journals/{id}/publication",
    method = RequestMethod.GET
  )
  public Object publication(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("publication", request, path, body, c ->
      new CommunityService(c).publication()
    );
  }

  /** 22.5 点赞、收藏或取消 */
  @RequestMapping(
    path = "/community/posts/{postId}/reaction",
    method = RequestMethod.PUT
  )
  public Object reaction(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("reaction", request, path, body, c ->
      new CommunityService(c).reaction()
    );
  }

  /** 22.6 举报公开内容 */
  @RequestMapping(
    path = "/community/posts/{postId}/reports",
    method = RequestMethod.POST
  )
  public Object flagPost(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("flagPost", request, path, body, c ->
      new CommunityService(c).flagPost()
    );
  }

  /** 22.1 公开或撤回作品 */
  @RequestMapping(path = "/community/publication", method = RequestMethod.PUT)
  public Object publish(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("publish", request, path, body, c ->
      new CommunityService(c).publish()
    );
  }

  /** 22.3 公开信息流 */
  @RequestMapping(path = "/community/posts", method = RequestMethod.GET)
  public Object feed(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("feed", request, path, body, c ->
      new CommunityService(c).feed()
    );
  }

  /** 22.4 公开作品详情 */
  @RequestMapping(path = "/community/posts/{postId}", method = RequestMethod.GET)
  public Object postDetail(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("postDetail", request, path, body, c ->
      new CommunityService(c).postDetail()
    );
  }
}
