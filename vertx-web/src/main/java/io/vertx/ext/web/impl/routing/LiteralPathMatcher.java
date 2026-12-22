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

import io.vertx.router.matcher.MatchRequest;
import io.vertx.router.matcher.PathMatch;
import io.vertx.router.matcher.PathMatcher;

/**
 * Matches a path without params: the path of the request is compared with the path of the route.
 */
final class LiteralPathMatcher implements PathMatcher {

  private final String path;
  private final boolean exactPath;
  private final boolean pathEndsWithSlash;
  private final boolean mountPointPath;

  /**
   * @param routePath the path of a route, that declares no param
   */
  LiteralPathMatcher(String routePath) {
    // a final * means that the path of a request can continue
    boolean exactPath = !routePath.endsWith("*");
    String path = exactPath ? routePath : routePath.substring(0, routePath.length() - 1);
    this.path = path;
    this.exactPath = exactPath;
    this.pathEndsWithSlash = path.endsWith("/");
    // the route is on / or /*
    this.mountPointPath = path.length() == 1;
  }

  // What the match of a path gives, when it is not where the rest of the path starts
  private static final int NO_MATCH = -2;
  private static final int NO_REST = -1;

  @Override
  public PathMatch match(MatchRequest request) {
    WebRoutingRequest mounted = (WebRoutingRequest) request;
    String path = mounted.fullPath();
    if (path == null) {
      // the request has no path
      path = "/";
    }
    int rest = pathMatches(mounted.mountPoint(), path);
    return rest != NO_MATCH ? PathMatch.of(path, rest) : null;
  }

  /**
   * Match a path without params.
   *
   * @return {@link #NO_MATCH}, or {@link #NO_REST} for an exact path, or the index in the path of the request where
   *         the rest starts. The index is one more than the length of the path of the request when the request
   *         misses the final slash of the path of the route
   */
  private int pathMatches(String mountPoint, String requestPath) {
    if (mountPoint == null) {
      return pathMatches(requestPath, path, pathEndsWithSlash);
    }
    boolean mountPointEndsWithSlash = mountPoint.charAt(mountPoint.length() - 1) == '/';
    if (mountPointPath) {
      // special case: in a sub router, a route on / or /* is a route on the mount point itself and not on what
      // follows it. The mount point is always assumed to be a directory, with or without its final slash
      return pathMatches(requestPath, mountPoint, mountPointEndsWithSlash);
    }
    // solve the double slash when mount point ends with slash
    if (mountPointEndsWithSlash) {
      return pathMatches(requestPath, mountPoint + path.substring(1), pathEndsWithSlash);
    } else {
      return pathMatches(requestPath, mountPoint + path, pathEndsWithSlash);
    }
  }

  private int pathMatches(String requestPath, String thePath, boolean pathEndsWithSlash) {
    if (exactPath) {
      // exact path has no "rest"
      return pathMatchesExact(thePath, requestPath, pathEndsWithSlash) ? NO_REST : NO_MATCH;
    } else {
      if (pathEndsWithSlash) {
        // the route expects a path that ends in "/*". This is a special case
        // we need to optionally allow any request just like if it was a "*" but
        // treat the slash
        final int pathLen = thePath.length();
        final int reqLen = requestPath.length();

        if (reqLen < pathLen - 2) {
          // we miss at least 2 characters
          return NO_MATCH;
        }

        if (reqLen == pathLen - 1) {
          // request misses 1 character, there is the chance that this request doesn't include the final slash
          // because the mount path ended with a wildcard we are relaxed in the check
          if (thePath.regionMatches(0, requestPath, 0, pathLen - 1)) {
            // the rest starts after the slash that is missing
            return pathLen;
          }
        }
      }

      if (requestPath.startsWith(thePath)) {
        return thePath.length();
      }
      return NO_MATCH;
    }
  }

  private static boolean pathMatchesExact(String base, String other, boolean significantSlash) {
    // Ignore trailing slash when matching paths
    int len = other.length();

    if (significantSlash) {
      if (other.charAt(len -1) != '/') {
        // final slash is significant but missing
        return false;
      }
    } else {
      if (other.charAt(len -1) == '/') {
        // final slash is not significant, ignore it
        len--;
        if (base.length() != len) {
          return false;
        }
        // content must match
        return other.regionMatches(0, base, 0, len);
      }
    }
    // content must match
    return other.equals(base);
  }
}
