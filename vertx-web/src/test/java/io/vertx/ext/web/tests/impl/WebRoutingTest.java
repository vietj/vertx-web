/*
 * Copyright 2025 Red Hat, Inc.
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
package io.vertx.ext.web.tests.impl;

import io.vertx.ext.web.MatchingEngine;
import io.vertx.ext.web.impl.routing.PathRoutes;
import io.vertx.router.matcher.RouteMatcherBuilder;
import io.vertx.router.matcher.MatchRequest;
import io.vertx.router.tests.matcher.RouteMatcherTest;
import org.junit.jupiter.api.Test;

import static io.vertx.router.tests.matcher.ExpectedMatch.route;

/**
 * {@link RouteMatcherTest} for the matching engines of Vert.x Web, with what Vert.x Web adds: a router can be mounted as a
 * sub router.
 * <p>
 * There is no router that mounts this one: a test says which mount point the request has, as the router that
 * mounts it would.
 */
public abstract class WebRoutingTest extends RouteMatcherTest {

  /**
   * @param mountPoint the mount point of the router
   * @param fullPath the whole path of the request, that starts with the mount point
   * @return the request of a sub router
   */
  private static MatchRequest mounted(String mountPoint, String fullPath) {
    return new MockMountedRoutingRequest(mountPoint, fullPath);
  }

  /**
   * @return the matching engine the tests run with
   */
  protected abstract MatchingEngine matchingEngine();

  /**
   * A route with a path is added as a router of Vert.x Web does.
   */
  @Override
  protected void addPath(RouteMatcherBuilder<Integer> builder, Integer route, String path) {
    PathRoutes.add(builder, matchingEngine(), route, path);
  }

  /**
   * The request of a router that is not mounted.
   */
  @Override
  protected MatchRequest request(String path) {
    return new MockMountedRoutingRequest(null, path);
  }

  // The routes match what follows the mount point

  @Test
  public void testMountedRouter() {
    router(path("/users/:id"), path("/files/*"), path("/exact"), noPath())
      .assertMatches(mounted("/api/", "/api/users/42"), route(0).param("id", "42"), route(3))
      .assertMatches(mounted("/api/", "/api/files/a/b"), route(1).rest("a/b"), route(3))
      .assertMatches(mounted("/api/", "/api/exact"), route(2), route(3))
      .assertMatches(mounted("/api/", "/api/other"), route(3))
      .assertMatches(mounted("/api/", "/api/"), route(3));
  }

  @Test
  public void testMountedRouterWithoutFinalSlash() {
    router(path("/users/:id"), path("/files/*"), path("/exact"))
      .assertMatches(mounted("/api", "/api/users/42"), route(0).param("id", "42"))
      .assertMatches(mounted("/api", "/api/files/a/b"), route(1).rest("a/b"))
      .assertMatches(mounted("/api", "/api/exact"), route(2))
      .assertMatches(mounted("/api", "/api/other"));
  }

  @Test
  public void testRegexOfMountedRouter() {
    router(regex("/users/(\\d+)", group("n", 0)))
      .assertMatches(mounted("/api/", "/api/users/42"), route(0).param("n", "42"))
      .assertMatches(mounted("/api", "/api/users/42"), route(0).param("n", "42"))
      .assertMatches(mounted("/api/", "/api/users/me"));
  }

  @Test
  public void testMixedRoutesOfMountedRouter() {
    router(noPath(), path("/users/me"), path("/users/:id"), regex("/users/(\\d+)", group("n", 0)), path("/users/*"),
      path("/"), noPath())
      .assertMatches(mounted("/api/", "/api/users/42"),
        route(0),
        route(2).param("id", "42"),
        route(3).param("n", "42"),
        route(4).rest("42"),
        route(6))
      .assertMatches(mounted("/api/", "/api/"), route(0), route(5), route(6))
      .assertMatches(mounted("/api/", "/api/other"), route(0), route(6));
  }

  // A route on / or /* is a route on the mount point itself

  @Test
  public void testRootOnMountPoint() {
    // the final slash of the mount point is significant
    router(path("/"))
      .assertMatches(mounted("/api/", "/api/"), route(0))
      .assertMatches(mounted("/api/", "/api"))
      .assertMatches(mounted("/api/", "/api/x"));
  }

  @Test
  public void testRootOnMountPointWithoutFinalSlash() {
    // one final slash is ignored
    router(path("/"))
      .assertMatches(mounted("/api", "/api"), route(0))
      .assertMatches(mounted("/api", "/api/"), route(0))
      .assertMatches(mounted("/api", "/api/x"));
  }

  @Test
  public void testPrefixOnMountPoint() {
    router(path("/*"))
      .assertMatches(mounted("/api/", "/api/"), route(0).rest(""))
      .assertMatches(mounted("/api/", "/api/x/y"), route(0).rest("x/y"))
      .assertMatches(mounted("/api/", "/api"), route(0).missingSlash());
  }

  @Test
  public void testPrefixOnMountPointWithoutFinalSlash() {
    // the rest starts after the mount point
    router(path("/*"))
      .assertMatches(mounted("/api", "/api"), route(0).rest(""))
      .assertMatches(mounted("/api", "/api/"), route(0).rest("/"))
      .assertMatches(mounted("/api", "/api/x/y"), route(0).rest("/x/y"));
  }

  @Test
  public void testRootAndPrefixWithoutMountPoint() {
    router(path("/"), path("/*"))
      .assertMatches("/", route(0), route(1).rest(""))
      .assertMatches("/x/y", route(1).rest("x/y"));
  }
}
