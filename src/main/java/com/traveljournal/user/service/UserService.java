package com.traveljournal.user.service;

import static com.traveljournal.common.Data.*;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import com.traveljournal.common.*;
import java.util.*;

public class UserService extends Base {

  private final SessionService sessions;

  public UserService(Data c, SessionService sessions) {
    super(c);
    this.sessions = sessions;
  }

  public ObjectNode policies() {
    return obj(
      "termsVersion",
      "terms-v1",
      "privacyVersion",
      "privacy-v1",
      "termsUrl",
      "https://media.example.invalid/terms",
      "privacyUrl",
      "https://media.example.invalid/privacy"
    );
  }

  private ObjectNode consent() {
    check(
      s("termsVersion").equals("terms-v1") &&
        s("privacyVersion").equals("privacy-v1"),
      40002
    );
    return c.put("consent", id(), "", b.deepCopy().put("acceptedAt", now()));
  }

  public Object guest() {
    c.user = "guest_" + id();
    consent();
    return sessions.issue(c.user, c.device, true);
  }

  public Object refresh() {
    return sessions.rotate(s("refreshToken"), c.device);
  }

  public Object logout() {
    sessions.revoke(c.token);
    return done();
  }

  public Object acceptPolicy() {
    var v = profile();
    v.setAll(select(consent(), "termsVersion privacyVersion acceptedAt"));
    save(v);
    return done();
  }

  private ObjectNode save(ObjectNode v) {
    return c.put(
      "profile",
      c.user,
      "",
      v.put("version", v.path("version").asInt() + 1)
    );
  }

  public Object me() {
    return profile();
  }

  public Object updateMe() {
    var v = profile();
    version(v, 40006);
    var avatar = b.at("/profile/avatarMaterialId");
    if (!avatar.isNull() && !avatar.isMissingNode()) check(
      c.get("material", avatar.asText()).path("type").asText().equals("image"),
      70006
    );
    v.set("profile", b.get("profile"));
    return save(v);
  }
}
