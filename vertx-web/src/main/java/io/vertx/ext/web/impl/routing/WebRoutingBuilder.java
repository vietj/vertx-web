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
package io.vertx.ext.web.impl.routing;

import io.vertx.ext.web.MatchingEngine;
import io.vertx.router.matcher.RouteMatcherBuilder;
import io.vertx.router.matcher.RouteMatcher;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Builds the routing of the routes of a router of Vert.x Web: the routes are added in order, this is the only place
 * that tells how a route is matched.
 * <ul>
 *   <li>a route with a path is matched as its matching engine says, see {@link PathRoutes}</li>
 *   <li>the groups of the regex of a route are named, see {@link RegexParams}</li>
 *   <li>a route matches the normalized path of a request, or the path as it is: there is a routing for each when
 *   the router has both</li>
 * </ul>
 * A route is validated when it is added. The request of the routing is a {@link WebRoutingRequest}.
 *
 * @param <R> what a route is for who builds the routing: a match gives it back
 */
public final class WebRoutingBuilder<R> {

  private final MatchingEngine engine;
  private final RouteMatcherBuilder<R> normalized = new RouteMatcherBuilder<>();
  private final RouteMatcherBuilder<R> raw = new RouteMatcherBuilder<>();
  // The position of each route among the routes of the router
  private final Map<R, Integer> positions = new IdentityHashMap<>();
  // Whether a route matches the path as it is
  private boolean mixed;

  public WebRoutingBuilder(MatchingEngine engine) {
    this.engine = engine;
  }

  private RouteMatcherBuilder<R> builder(R route, boolean normalizedPath) {
    positions.put(route, positions.size());
    if (normalizedPath) {
      return normalized;
    }
    mixed = true;
    return raw;
  }

  /**
   * Add a route without a path.
   *
   * @param normalizedPath whether the route matches the normalized path of a request
   */
  public WebRoutingBuilder<R> add(R route, boolean normalizedPath) {
    builder(route, normalizedPath).add(route);
    return this;
  }

  /**
   * Add a route with a path.
   *
   * @param path the path as it was written, with a final {@code *} when the path of a request can continue
   * @param normalizedPath whether the route matches the normalized path of a request
   * @throws IllegalArgumentException when the path is not valid
   */
  public WebRoutingBuilder<R> addPath(R route, String path, boolean normalizedPath) {
    if (engine == MatchingEngine.TRIE_LINEAR && RouteRegexBuilder.EXTENDED_PARAM_NAMES && path.indexOf(':') != -1) {
      throw new IllegalArgumentException("The matching engine " + MatchingEngine.TRIE_LINEAR + " does not have the"
        + " extended names of path params");
    }
    PathRoutes.add(builder(route, normalizedPath), engine, route, path);
    return this;
  }

  /**
   * Add a route with a regex.
   *
   * @param groups the names set for the groups of the regex, {@code null} or empty when none was set
   * @param normalizedPath whether the route matches the normalized path of a request
   * @throws IllegalArgumentException when the regex is not valid
   */
  public WebRoutingBuilder<R> addRegex(R route, String regex, List<String> groups, boolean normalizedPath) {
    builder(route, normalizedPath).addRegex(route, regex, RegexParams.of(regex, groups));
    return this;
  }

  /**
   * @return the routing of the routes that were added
   */
  public RouteMatcher<R> build() {
    return mixed ? new MixedPathRouting<>(normalized.build(), raw.build(), positions) : normalized.build();
  }
}
