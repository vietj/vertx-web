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

/**
 * How a route with a path is matched, for each matching engine.
 */
public final class PathRoutes {

  private PathRoutes() {
  }

  /**
   * Add a route with a path to the routing that is built.
   * <ul>
   *   <li>{@link MatchingEngine#TRIE_LINEAR}: the path is matched by the trie. A route on {@code /} or {@code /*}
   *   is not: in a sub router it is a route on the mount point itself, and the trie only matches what follows the
   *   mount point</li>
   *   <li>{@link MatchingEngine#REGEX_LINEAR} and {@link MatchingEngine#REGEX_LEGACY}: a path that declares params
   *   is matched with a regex that is generated for it, which differs with the engine</li>
   * </ul>
   *
   * @param path the path as it was written, with a final {@code *} when the path of a request can continue
   * @throws IllegalArgumentException when the path is not valid
   */
  public static <R> void add(RouteMatcherBuilder<R> builder, MatchingEngine engine, R route, String path) {
    if (engine == MatchingEngine.TRIE_LINEAR && !path.equals("/") && !path.equals("/*")) {
      builder.addPath(route, path);
    } else if (path.indexOf(':') != -1) {
      // the path declares params
      builder.add(route, new ParamPathMatcher(path, RouteRegexBuilder.create(engine)));
    } else {
      builder.add(route, new LiteralPathMatcher(path));
    }
  }
}
