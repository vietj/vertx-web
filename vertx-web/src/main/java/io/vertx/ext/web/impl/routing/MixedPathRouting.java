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
package io.vertx.ext.web.impl.routing;

import io.vertx.router.matcher.RouteMatch;
import io.vertx.router.matcher.RouteMatcher;
import io.vertx.router.matcher.MatchRequest;

import java.util.Iterator;
import java.util.Map;

/**
 * The routing of a router that has routes that match the normalized path of a request, and routes that match the
 * path as it is: a routing for each, merged in the order of the routes. A routing does not know which path it is
 * given.
 */
final class MixedPathRouting<R> implements RouteMatcher<R> {

  private final RouteMatcher<R> normalized;
  private final RouteMatcher<R> raw;
  // The position of each route among the routes of the router
  private final Map<R, Integer> positions;

  MixedPathRouting(RouteMatcher<R> normalized, RouteMatcher<R> raw, Map<R, Integer> positions) {
    this.normalized = normalized;
    this.raw = raw;
    this.positions = positions;
  }

  @Override
  public Iterator<RouteMatch<R>> matches(MatchRequest request) {
    Iterator<RouteMatch<R>> normalizedMatches = normalized.matches(request);
    Iterator<RouteMatch<R>> rawMatches = raw.matches(((WebRoutingRequest) request).rawRequest());
    return new Iterator<>() {

      // The next match of each routing, null when it is not known or when there is none
      private RouteMatch<R> normalizedMatch;
      private RouteMatch<R> rawMatch;

      @Override
      public boolean hasNext() {
        if (normalizedMatch == null && normalizedMatches.hasNext()) {
          normalizedMatch = normalizedMatches.next();
        }
        if (rawMatch == null && rawMatches.hasNext()) {
          rawMatch = rawMatches.next();
        }
        return normalizedMatch != null || rawMatch != null;
      }

      @Override
      public RouteMatch<R> next() {
        hasNext();
        RouteMatch<R> match;
        if (rawMatch == null
          || (normalizedMatch != null && positions.get(normalizedMatch.route()) < positions.get(rawMatch.route()))) {
          match = normalizedMatch;
          normalizedMatch = null;
        } else {
          match = rawMatch;
          rawMatch = null;
        }
        return match;
      }
    };
  }
}
