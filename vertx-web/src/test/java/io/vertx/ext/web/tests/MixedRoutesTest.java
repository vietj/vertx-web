/*
 * Copyright 2026 Red Hat, Inc.
 *
 *  All rights reserved. This program and the accompanying materials
 *  are made available under the terms of the Eclipse Public License v1.0
 *  and Apache License v2.0 which accompanies this distribution.
 *
 *  The Eclipse Public License is available at
 *  http://www.eclipse.org/legal/epl-v10.html
 *
 *  The Apache License v2.0 is available at
 *  http://www.opensource.org/licenses/apache2.0.php
 *
 *  You may elect to redistribute this code under either of these licenses.
 */
package io.vertx.ext.web.tests;

import io.vertx.core.http.HttpMethod;
import io.vertx.ext.web.Router;
import io.vertx.ext.web.RoutingContext;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

/**
 * A router that has routes of every kind at once: without a path, with an exact path, with a path param, with a
 * prefix path, with a regex and with a path that is not normalized. Each route records itself and passes the
 * request on, the last route answers with the routes that were called, in order.
 */
public class MixedRoutesTest extends WebTestBase {

  private static void record(RoutingContext ctx, String what) {
    List<String> called = ctx.get("called");
    if (called == null) {
      called = new ArrayList<>();
      ctx.put("called", called);
    }
    called.add(what);
    ctx.next();
  }

  private static void declare(Router router) {
    router.route().handler(ctx -> record(ctx, "any"));
    router.route("/users/me").handler(ctx -> record(ctx, "exact"));
    router.route("/users/:id").handler(ctx -> record(ctx, "param=" + ctx.pathParam("id")));
    router.routeWithRegex("/users/(\\d+)").handler(ctx -> record(ctx, "regex=" + ctx.pathParam("param0")));
    router.route("/users/*").handler(ctx -> record(ctx, "prefix=" + ctx.pathParam("*")));
    router.route("/users/me").useNormalizedPath(false).handler(ctx -> record(ctx, "raw"));
    router.route("/").handler(ctx -> record(ctx, "root"));
    router.route().handler(ctx -> {
      List<String> called = ctx.get("called");
      ctx.response().end(String.join(",", called));
    });
  }

  @Test
  public void testExactPath() throws Exception {
    declare(router);
    testRequest(HttpMethod.GET, "/users/me", 200, "OK", "any,exact,param=me,prefix=me,raw");
  }

  @Test
  public void testNormalizedPathOnly() throws Exception {
    declare(router);
    // the normalized path is /users/me, the path as it is does not match the route that is not normalized
    testRequest(HttpMethod.GET, "/users/x/../me", 200, "OK", "any,exact,param=me,prefix=me");
  }

  @Test
  public void testParamAndRegex() throws Exception {
    declare(router);
    testRequest(HttpMethod.GET, "/users/42", 200, "OK", "any,param=42,regex=42,prefix=42");
  }

  @Test
  public void testPrefixOnly() throws Exception {
    declare(router);
    testRequest(HttpMethod.GET, "/users/42/orders", 200, "OK", "any,prefix=42/orders");
  }

  @Test
  public void testRoot() throws Exception {
    declare(router);
    testRequest(HttpMethod.GET, "/", 200, "OK", "any,root");
  }

  @Test
  public void testNoPathOnly() throws Exception {
    declare(router);
    testRequest(HttpMethod.GET, "/other", 200, "OK", "any");
  }

  @Test
  public void testSubRouter() throws Exception {
    Router sub = Router.router(vertx).pathMatching(matchingEngine());
    declare(sub);
    router.route("/api/*").subRouter(sub);
    testRequest(HttpMethod.GET, "/api/users/42", 200, "OK", "any,param=42,regex=42,prefix=42");
    testRequest(HttpMethod.GET, "/api/", 200, "OK", "any,root");
    testRequest(HttpMethod.GET, "/api/other", 200, "OK", "any");
  }

  /**
   * A known and accepted limitation: a route that takes the path as it is comes first and matches, but the path
   * cannot be normalized, and the request fails before this route is called. The routes that take the normalized
   * path are looked at before the first route is given.
   * <p>
   * Before, the route was called: it only happens with a route that is not normalized, that has no final
   * {@code *}, and whose path has an escape that is not valid.
   */
  @Test
  public void testRawRouteBeforeInvalidPath() throws Exception {
    // %zz is not an escape: the path cannot be normalized
    router.route("/legacy/report%zz").useNormalizedPath(false).handler(ctx -> ctx.response().end("raw"));
    router.route("/api/health").handler(ctx -> ctx.response().end("health"));
    testRequest(HttpMethod.GET, "/legacy/report%zz", 400, "Bad Request");
  }
}
