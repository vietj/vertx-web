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

import io.vertx.router.matcher.PathParam;
import io.vertx.router.matcher.MatchRequest;
import io.vertx.router.matcher.PathMatch;
import io.vertx.router.matcher.PathMatcher;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Matches a path that declares params, e.g. {@code /files/:name.:ext/*}, with a regex that is generated for it:
 * which regex depends on the matching engine, that gives the builder of the regex.
 */
final class ParamPathMatcher implements PathMatcher {

  private final boolean exactPath;
  private final Pattern pattern;
  // The names of the params, the param at index i is captured by the group pi
  private final RegexPathMatch.Params params;

  /**
   * @param path the path of a route, that declares params
   * @param regexBuilder the builder of the regex of the path
   * @throws IllegalArgumentException when the path of the route is not valid
   */
  ParamPathMatcher(String path, RouteRegexBuilder regexBuilder) {
    // each ":" of the path declares a param, or the type of a param
    int params = 0;
    for (int i = 0; i < path.length(); i++) {
      if (path.charAt(i) == ':') {
        params++;
      }
    }
    Pattern pattern = Pattern.compile(regexBuilder.pathRegex(path));
    int found = regexBuilder.colons();
    if (params != found) {
      throw new IllegalArgumentException("path param does not follow the variable naming rules, expected (" + params + ") found (" + found + ")");
    }
    this.exactPath = !path.endsWith("*");
    this.pattern = pattern;
    List<PathParam> groups = new ArrayList<>();
    for (String name : regexBuilder.groups()) {
      groups.add(PathParam.of(name));
    }
    this.params = (response, m) -> RegexPathMatch.namedParams(response, m, groups);
  }

  @Override
  public PathMatch match(MatchRequest request) {
    return RegexPathMatch.match(pattern, request.path(), exactPath, params);
  }
}
