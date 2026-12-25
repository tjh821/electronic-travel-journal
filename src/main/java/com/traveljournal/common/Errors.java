package com.traveljournal.common;

import static com.traveljournal.common.Data.*;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import com.traveljournal.common.*;
import jakarta.servlet.http.HttpServletRequest;
import java.util.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestControllerAdvice
public class Errors {

  @ExceptionHandler(
    org.springframework.web.servlet.resource.NoResourceFoundException.class
  )
  public ResponseEntity<?> missing(HttpServletRequest r) {
    return ResponseEntity.status(404).body(Api.response(10404, null, r));
  }

  @ExceptionHandler(Exception.class)
  public ResponseEntity<?> failure(Exception e, HttpServletRequest r) {
    org.slf4j.LoggerFactory.getLogger(Errors.class).error("Request failed", e);
    return ResponseEntity.status(500).body(Api.response(10500, null, r));
  }

  @ExceptionHandler({
    Fault.class,
    NumberFormatException.class,
    java.time.DateTimeException.class,
    org.springframework.http.converter.HttpMessageNotReadableException.class,
  })
  public ResponseEntity<?> handle(Exception e, HttpServletRequest r) {
    int code = e instanceof Fault f ? f.code : 10001;
    var builder = ResponseEntity.status(
      Api.spec.at("/errors/" + code + "/0").asInt(400)
    );
    if (e instanceof Fault f && f.retryAfter != null) {
      builder.header("Retry-After", String.valueOf(f.retryAfter));
    }
    return builder.body(Api.response(code, null, r));
  }
}
