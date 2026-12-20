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

import io.vertx.router.matcher.PathMatch;

import io.vertx.router.matcher.PathParam;
import io.vertx.router.matcher.MatchResponse;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The match of the path of a request with the regex that is generated for a path that declares params. The rest of the path is what the group {@code rest} captures.
 */
final class RegexPathMatch implements PathMatch {

  /**
   * Reports the path params that the groups of a regex capture.
   */
  interface Params {
    void apply(MatchResponse response, Matcher m);
  }

  /**
   * @param path the path of the request, {@code null} when there is none
   * @param exactPath whether the path of the route has no rest
   * @param params reports the path params of the regex
   * @return the match, or {@code null} when the path does not match
   */
  static RegexPathMatch match(Pattern pattern, String path, boolean exactPath, Params params) {
    Matcher m;
    if (path == null || !(m = pattern.matcher(path)).matches()) {
      return null;
    }
    int rest;
    if (m.groupCount() == 0 || exactPath) {
      rest = -1;
    } else {
      rest = m.start("rest");
      if (rest == -1) {
        // the request misses the final slash, same as a path without params
        rest = path.length() + 1;
      }
    }
    return new RegexPathMatch(path, rest, m, params);
  }

  /**
   * Report the path params of the groups of a regex, given the param of each group.
   */
  static void namedParams(MatchResponse response, Matcher m, List<PathParam> groups) {
    // Pattern - named params
    final int len = Math.min(groups.size(), m.groupCount());
    for (int i = 0; i < len; i++) {
      final PathParam param = groups.get(i);
      String undecodedValue;
      // We try to take value in three ways:
      // 1. group name of type p0, p1, pN (most frequent and used by vertx params)
      // 2. group name inside the regex
      // 3. No group name
      try {
        undecodedValue = m.group("p" + i);
      } catch (IllegalArgumentException e) {
        try {
          undecodedValue = m.group(param.name());
        } catch (IllegalArgumentException e1) {
          // Groups starts from 1 (0 group is total match)
          undecodedValue = m.group(i + 1);
        }
      }
      if (undecodedValue != null) {
        response.param(param, undecodedValue);
      }
    }
  }

  private final String path;
  private final int rest;
  private final Matcher matcher;
  private final Params params;

  private RegexPathMatch(String path, int rest, Matcher matcher, Params params) {
    this.path = path;
    this.rest = rest;
    this.matcher = matcher;
    this.params = params;
  }

  @Override
  public void update(MatchResponse response) {
    PathMatch.rest(response, path, rest);
    if (matcher.groupCount() > 0) {
      params.apply(response, matcher);
    }
  }
}
