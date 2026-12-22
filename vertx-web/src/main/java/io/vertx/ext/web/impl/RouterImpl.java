/*
 * Copyright 2014 Red Hat, Inc.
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

package io.vertx.ext.web.impl;

import io.vertx.router.matcher.RouteMatcher;
import io.vertx.ext.web.impl.routing.WebRoutingBuilder;
import io.vertx.core.Handler;
import io.vertx.core.Vertx;
import io.vertx.core.http.HttpMethod;
import io.vertx.core.http.HttpServerRequest;
import io.vertx.core.internal.logging.Logger;
import io.vertx.core.internal.logging.LoggerFactory;
import io.vertx.ext.web.AllowForwardHeaders;
import io.vertx.ext.web.MatchingEngine;
import io.vertx.ext.web.Route;
import io.vertx.ext.web.Router;
import io.vertx.ext.web.RoutingContext;

import java.util.*;
import java.util.function.Function;

/**
 * This class is thread-safe
 *
 * @author <a href="http://tfox.org">Tim Fox</a>
 */
public class RouterImpl implements Router {

  private static final Logger LOG = LoggerFactory.getLogger(RouterImpl.class);

  private final Vertx vertx;

  private volatile RouterState state;
  // The routing of the routes, created when needed and dropped when the routes change
  private volatile RouteMatcher<RouteImpl> routing;

  // Read by a route when it generates its regex
  private volatile MatchingEngine matchingEngine = MatchingEngine.REGEX_LINEAR;
  public RouterImpl(Vertx vertx) {
    this.vertx = vertx;
    this.state = new RouterState(this);
  }

  @Override
  public synchronized Router putMetadata(String key, Object value) {
    state = state.putMetadata(key, value);
    return this;
  }

  @Override
  public Map<String, Object> metadata() {
    Map<String, Object> metadata = state.getMetadata();
    return metadata != null ? metadata : Collections.emptyMap();
  }

  @Override
  public void handle(HttpServerRequest request) {
    if (LOG.isTraceEnabled()) {
      LOG.trace("Router: " + System.identityHashCode(this) + " accepting request " + request.method() + " " + request.absoluteURI());
    }

    RoutingContextImpl routingContext = new RoutingContextImpl(null, this, request, routing());
    routingContext.route();
  }

  @Override
  public synchronized Route route() {
    state = state.incrementOrderSequence();
    return new RouteImpl(this, state.getOrderSequence());
  }

  @Override
  public synchronized Route route(HttpMethod method, String path) {
    state = state.incrementOrderSequence();
    return new RouteImpl(this, state.getOrderSequence(), method, path);
  }

  @Override
  public synchronized Route route(String path) {
    state = state.incrementOrderSequence();
    return new RouteImpl(this, state.getOrderSequence(), path);
  }

  @Override
  public synchronized Route routeWithRegex(HttpMethod method, String regex) {
    state = state.incrementOrderSequence();
    return new RouteImpl(this, state.getOrderSequence(), method, regex, true);
  }

  @Override
  public synchronized Route routeWithRegex(String regex) {
    state = state.incrementOrderSequence();
    return new RouteImpl(this, state.getOrderSequence(), regex, true);
  }

  @Override
  public Route get() {
    return route().method(HttpMethod.GET);
  }

  @Override
  public Route get(String path) {
    return route(HttpMethod.GET, path);
  }

  @Override
  public Route getWithRegex(String path) {
    return route().method(HttpMethod.GET).pathRegex(path);
  }

  @Override
  public Route head() {
    return route().method(HttpMethod.HEAD);
  }

  @Override
  public Route head(String path) {
    return route(HttpMethod.HEAD, path);
  }

  @Override
  public Route headWithRegex(String path) {
    return route().method(HttpMethod.HEAD).pathRegex(path);
  }

  @Override
  public Route options() {
    return route().method(HttpMethod.OPTIONS);
  }

  @Override
  public Route options(String path) {
    return route(HttpMethod.OPTIONS, path);
  }

  @Override
  public Route optionsWithRegex(String path) {
    return route().method(HttpMethod.OPTIONS).pathRegex(path);
  }

  @Override
  public Route put() {
    return route().method(HttpMethod.PUT);
  }

  @Override
  public Route put(String path) {
    return route(HttpMethod.PUT, path);
  }

  @Override
  public Route putWithRegex(String path) {
    return route().method(HttpMethod.PUT).pathRegex(path);
  }

  @Override
  public Route post() {
    return route().method(HttpMethod.POST);
  }

  @Override
  public Route post(String path) {
    return route(HttpMethod.POST, path);
  }

  @Override
  public Route postWithRegex(String path) {
    return route().method(HttpMethod.POST).pathRegex(path);
  }

  @Override
  public Route query() {
    return route().method(HttpMethod.QUERY);
  }

  @Override
  public Route query(String path) {
    return route(HttpMethod.QUERY, path);
  }

  @Override
  public Route queryWithRegex(String path) {
    return route().method(HttpMethod.QUERY).pathRegex(path);
  }

  @Override
  public Route delete() {
    return route().method(HttpMethod.DELETE);
  }

  @Override
  public Route delete(String path) {
    return route(HttpMethod.DELETE, path);
  }

  @Override
  public Route deleteWithRegex(String path) {
    return route().method(HttpMethod.DELETE).pathRegex(path);
  }

  @Override
  public Route trace() {
    return route().method(HttpMethod.TRACE);
  }

  @Override
  public Route trace(String path) {
    return route(HttpMethod.TRACE, path);
  }

  @Override
  public Route traceWithRegex(String path) {
    return route().method(HttpMethod.TRACE).pathRegex(path);
  }

  @Override
  public Route connect() {
    return route().method(HttpMethod.CONNECT);
  }

  @Override
  public Route connect(String path) {
    return route(HttpMethod.CONNECT, path);
  }

  @Override
  public Route connectWithRegex(String path) {
    return route().method(HttpMethod.CONNECT).pathRegex(path);
  }

  @Override
  public Route patch() {
    return route().method(HttpMethod.PATCH);
  }

  @Override
  public Route patch(String path) {
    return route(HttpMethod.PATCH, path);
  }

  @Override
  public Route patchWithRegex(String path) {
    return route().method(HttpMethod.PATCH).pathRegex(path);
  }

  @Override
  public List<Route> getRoutes() {
    return new ArrayList<>(state.getRoutes());
  }

  @Override
  public synchronized Router clear() {
    state = state.clearRoutes();
    routing = null;
    return this;
  }

  @Override
  public void handleContext(RoutingContext ctx) {
    final RoutingContextInternal ctxi = (RoutingContextInternal) ctx;
    new RoutingContextWrapper(getAndCheckRoutePath(ctxi), routing(), ctxi, this).next();
  }

  @Override
  public void handleFailure(RoutingContext ctx) {
    final RoutingContextInternal ctxi = (RoutingContextInternal) ctx;
    new RoutingContextWrapper(getAndCheckRoutePath(ctxi), routing(), ctxi, this).next();
  }

  @Override
  public synchronized Router modifiedHandler(Handler<Router> handler) {
    if (state.getModifiedHandler() == null) {
      state = state.setModifiedHandler(handler);
    } else {
      // chain the handler
      final Handler<Router> previousHandler = state.getModifiedHandler();
      state = state.setModifiedHandler(router -> {
        try {
          previousHandler.handle(router);
        } catch (RuntimeException e) {
          LOG.error("Router modified notification failed", e);
        }
        // invoke the next
        try {
          handler.handle(router);
        } catch (RuntimeException e) {
          LOG.error("Router modified notification failed", e);
        }
      });
    }
    return this;
  }

  @Override
  public synchronized Router allowForward(AllowForwardHeaders allowForwardHeaders) {
    state = state.setAllowForward(allowForwardHeaders);
    return this;
  }

  public AllowForwardHeaders getAllowForward() {
    return state.getAllowForward();
  }

  @Override
  public synchronized Router allowEncodedPathSeparators(boolean allow) {
    state = state.setAllowEncodedPathSeparators(allow);
    return this;
  }

  public boolean isAllowEncodedPathSeparators() {
    return state.isAllowEncodedPathSeparators();
  }

  /**
   * Add a route to the routing that is built.
   *
   * @throws IllegalArgumentException when the path of the route is not valid
   */
  private static void add(WebRoutingBuilder<RouteImpl> builder, RouteState route) {
    if (route.getRegex() != null) {
      builder.addRegex(route.getRoute(), route.getRegex(), route.getGroups(), route.isUseNormalizedPath());
    } else if (route.getPath() != null) {
      // the path as it was written
      String path = route.isExactPath() ? route.getPath() : route.getPath() + "*";
      builder.addPath(route.getRoute(), path, route.isUseNormalizedPath());
    } else {
      builder.add(route.getRoute(), route.isUseNormalizedPath());
    }
  }

  /**
   * Validate the path of a route for a matching engine: the route is added to a routing that is not built.
   *
   * @throws IllegalArgumentException when the path of the route is not valid
   */
  private static void validate(MatchingEngine matchingEngine, RouteState route) {
    add(new WebRoutingBuilder<>(matchingEngine), route);
  }

  @Override
  public synchronized Router pathMatching(MatchingEngine engine) {
    Objects.requireNonNull(engine);
    // the routes that exist are matched by the new engine
    for (RouteImpl route : state.getRoutes()) {
      validate(engine, route.state());
    }
    this.matchingEngine = engine;
    this.routing = null;
    return this;
  }

  public MatchingEngine matchingEngine() {
    return matchingEngine;
  }

  @Override
  public synchronized Router errorHandler(int statusCode, Handler<RoutingContext> errorHandler) {
    state = state.putErrorHandler(statusCode, errorHandler);
    return this;
  }

  @Override
  public synchronized Router uncaughtErrorHandler(Handler<RoutingContext> errorHandler) {
    state = state.setUncaughtErrorHandler(errorHandler);
    return this;
  }

  synchronized void add(RouteImpl route) {
    // the matching engine can have changed since the path of the route was set
    validate(matchingEngine, route.state());
    state = state.addRoute(route);
    routing = null;
    // notify the listeners as the routes are changed
    if (state.getModifiedHandler() != null) {
      state.getModifiedHandler().handle(this);
    }
  }

  synchronized void remove(RouteImpl route) {
    state = state.removeRoute(route);
    routing = null;
    // notify the listeners as the routes are changed
    if (state.getModifiedHandler() != null) {
      state.getModifiedHandler().handle(this);
    }
  }

  Vertx vertx() {
    return vertx;
  }

  /**
   * The path of a route changed.
   */
  synchronized void routeChanged() {
    routing = null;
  }

  /**
   * Validate the path of a route of this router, when it is set.
   *
   * @throws IllegalArgumentException when the path of the route is not valid
   */
  void validateRoute(RouteState route) {
    validate(matchingEngine, route);
  }

  /**
   * @return the routing of the routes
   */
  RouteMatcher<RouteImpl> routing() {
    RouteMatcher<RouteImpl> routing = this.routing;
    if (routing == null) {
      synchronized (this) {
        routing = this.routing;
        if (routing == null) {
          WebRoutingBuilder<RouteImpl> builder = new WebRoutingBuilder<>(matchingEngine);
          for (RouteImpl route : state.getRoutes()) {
            add(builder, route.state());
          }
          routing = builder.build();
          this.routing = routing;
        }
      }
    }
    return routing;
  }

  Handler<RoutingContext> getErrorHandlerByStatusCode(int statusCode) {
    return state.getErrorHandler(statusCode);
  }

  private String getAndCheckRoutePath(RoutingContextInternal ctx) {
    final Route route = ctx.currentRoute();

    if (!route.isRegexPath()) {
      if (route.getPath() == null) {
        // null route
        return "/";
      } else {
        // static route e.g.: /foo
        return route.getPath();
      }
    }
    // regex
    if (ctx.restIndex() != -1) {
      // if we're on a sub router already we need to skip the matched path
      String basePath = ctx.basePath();
      String routePath = route.getPath();
      if (routePath != null && routePath.endsWith("/") && !basePath.endsWith("/")) {
        // the request misses the final slash of the mount path, the mount point keeps it
        // like it does for a path without params
        basePath += "/";
      }
      return basePath;
    } else {
      // failure did not match
      throw new IllegalStateException("Sub routers must be mounted on paths (constant or parameterized)");
    }
  }

  @Override
  public String toString() {
    return "RouterImpl@" + System.identityHashCode(this) +
      "{" +
      "vertx=" + vertx +
      ", state=" + state +
      '}';
  }
}
