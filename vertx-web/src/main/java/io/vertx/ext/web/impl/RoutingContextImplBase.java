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

import io.vertx.core.internal.net.RFC3986;
import io.vertx.router.matcher.RouteMatcher;
import io.vertx.router.matcher.PathParam;
import io.vertx.router.matcher.RouteMatch;
import io.vertx.router.matcher.MatchResponse;
import io.vertx.ext.web.impl.routing.WebRoutingRequest;
import io.netty.handler.codec.http.HttpResponseStatus;
import io.vertx.core.Handler;
import io.vertx.core.http.HttpMethod;
import io.vertx.core.http.HttpServerRequest;
import io.vertx.core.internal.ContextInternal;
import io.vertx.core.internal.http.HttpServerRequestInternal;
import io.vertx.core.internal.logging.Logger;
import io.vertx.core.internal.logging.LoggerFactory;
import io.vertx.ext.auth.audit.SecurityAudit;
import io.vertx.ext.web.MIMEHeader;
import io.vertx.ext.web.Route;
import io.vertx.ext.web.Router;
import io.vertx.ext.web.RoutingContext;
import io.vertx.ext.web.handler.HttpException;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicIntegerFieldUpdater;

/**
 * @author <a href="http://tfox.org">Tim Fox</a>
 */
public abstract class RoutingContextImplBase implements WebRoutingRequest, MatchResponse, RoutingContextInternal {

  private static final AtomicIntegerFieldUpdater<RoutingContextImplBase> CURRENT_ROUTE_NEXT_HANDLER_INDEX =
    AtomicIntegerFieldUpdater.newUpdater(RoutingContextImplBase.class, "currentRouteNextHandlerIndex");
  private static final AtomicIntegerFieldUpdater<RoutingContextImplBase> CURRENT_ROUTE_NEXT_FAILURE_HANDLER_INDEX =
    AtomicIntegerFieldUpdater.newUpdater(RoutingContextImplBase.class, "currentRouteNextFailureHandlerIndex");

  protected static final Logger LOG = LoggerFactory.getLogger(RoutingContext.class);

  // How the routes of the request are found
  protected RouteMatcher<RouteImpl> routing;

  protected final Router currentRouter;
  protected final String mountPoint;
  private volatile int currentRouteNextHandlerIndex;
  private volatile int currentRouteNextFailureHandlerIndex;
  // The routes to try, created when the first route is needed
  // The routes of the request whose path matches, null until they are asked to the routing
  protected Iterator<RouteMatch<RouteImpl>> matches;
  // The route whose match is reported to this context
  private RouteState matchingRoute;
  protected RouteState currentRoute;
  // When Route#matches executes, if it returns != 0 this flag is configured
  // to write the correct status code at the end of routing process
  int matchFailure;
  // The normalized path after the mount point, computed when needed
  private String normalizedPathAfterMountPoint;
  // the current path matched string
  int matchRest = -1;
  boolean normalizedMatch;
  // internal runtime state
  private volatile long seen;
  // immutable security audit
  private SecurityAudit securityAudit;

  protected Set<HttpMethod> allowedMethods = new HashSet<>();

  protected Set<MIMEHeader> allowedContentTypes = new HashSet<>();

  RoutingContextImplBase(String mountPoint, RouteMatcher<RouteImpl> routing, Router currentRouter) {
    this.mountPoint = mountPoint;
    this.routing = routing;
    this.securityAudit = SecurityAudit.NOOP;

    this.currentRouter = currentRouter;
    resetMatchFailure();
  }

  @Override
  public synchronized RoutingContextInternal visitHandler(int id) {
    seen |= id;
    return this;
  }

  @Override
  public boolean seenHandler(int id) {
    return (seen & id) != 0;
  }

  @Override
  public int restIndex() {
    return matchRest;
  }

  @Override
  public boolean normalizedMatch() {
    return normalizedMatch;
  }

  @Override
  public void setSecurityAudit(SecurityAudit securityAudit) {
    Objects.requireNonNull(securityAudit, "SecurityAudit cannot be null");
    this.securityAudit = securityAudit;
  }

  @Override
  public SecurityAudit securityAudit() {
    return securityAudit;
  }

  @Override
  public synchronized RoutingContextInternal setMatchFailure(int matchFailure) {
    this.matchFailure = matchFailure;
    return this;
  }

  @Override
  public synchronized RoutingContextInternal addAllowedMethods(Set<HttpMethod> allowedMethods) {
    this.allowedMethods.addAll(allowedMethods);
    return this;
  }

  @Override
  public synchronized RoutingContextInternal addAllowedContentTypes(Set<MIMEHeader> allowedContentTypes) {
    this.allowedContentTypes.addAll(allowedContentTypes);
    return this;
  }

  @Override
  public String mountPoint() {
    return mountPoint;
  }

  @Override
  public Route currentRoute() {
    if (currentRoute == null) {
      return null;
    }
    return currentRoute.getRoute();
  }

  @Override
  public Router currentRouter() {
    return currentRouter;
  }

  int currentRouteNextHandlerIndex() {
    return currentRouteNextHandlerIndex;
  }

  int currentRouteNextFailureHandlerIndex() {
    return currentRouteNextFailureHandlerIndex;
  }

  // As a routing request, the context gives the normalized path

  @Override
  public String fullPath() {
    return normalizedPath();
  }

  @Override
  public String path() {
    String path = normalizedPathAfterMountPoint;
    if (path == null) {
      path = normalizedPathAfterMountPoint = afterMountPoint(normalizedPath());
    }
    return path;
  }

  private String afterMountPoint(String path) {
    String mountPoint = mountPoint();
    if (path != null && mountPoint != null) {
      int strip = mountPoint.length();
      // mount point can have significant slash
      if (mountPoint.charAt(strip - 1) == '/') {
        strip--;
      }
      path = strip < path.length() ? path.substring(strip) : "";
    }
    return path;
  }

  @Override
  public WebRoutingRequest rawRequest() {
    return new WebRoutingRequest() {
      @Override
      public String mountPoint() {
        return RoutingContextImplBase.this.mountPoint();
      }
      @Override
      public String fullPath() {
        return request().path();
      }
      @Override
      public String path() {
        return afterMountPoint(request().path());
      }
      @Override
      public WebRoutingRequest rawRequest() {
        return this;
      }
    };
  }

  /**
   * Set what remains of the path of the request after what the path of a route matched. The routing calls it
   * for the route that matches, when the route has a path.
   * <p>
   * The rest is also the path param {@code *}, for the applications that read it: this is the only place that
   * sets it.
   *
   * @param path the path that was matched
   * @param restIndex the index in the path where the rest starts, or -1 when the path of the route has no final
   *                  {@code *} and there is no rest
   * @param missingSlash whether the path of the route ends with {@code /*} and the path that was matched stops
   *                     before this slash: there is nothing after {@code restIndex}
   */
  @Override
  public void rest(String path, int restIndex, boolean missingSlash) {
    // the route that matches
    RouteState route = matchingRoute;
    this.matchRest = restIndex;
    this.normalizedMatch = route.isUseNormalizedPath();
    if (restIndex == -1) {
      pathParams()
        .remove("*");
    } else if (missingSlash) {
      // the path param is the slash that is missing
      pathParams()
        .put("*", "/");
    } else {
      String rest = path.substring(restIndex);
      // the path param is decoded for a path without params, and not for a path with params
      pathParams()
        .put("*", route.isPatternPath() ? rest : RFC3986.decodeURIComponent(rest, false));
    }
  }

  /**
   * Set a path param of the route that matches. The routing calls it for each param of the path of the route.
   * <p>
   * The value is decoded. It is also a param of the request, unless the request has a param with this name.
   *
   * @param param the param
   * @param value the value as it is in the path, not decoded
   */
  @Override
  public void param(PathParam param, String value) {
    String name = param.name();
    HttpServerRequest request = request();
    final String decodedValue = RFC3986.decodeURIComponent(value, false);
    if (!request.params().contains(name)) {
      request.params().add(name, decodedValue);
    }
    pathParams().put(name, decodedValue);
  }

  void restart() {
    this.matches = null;
    // the path of the request can have changed
    this.normalizedPathAfterMountPoint = null;
    currentRoute = null;
    next();
  }

  /**
   * This replace ContextInternal#dispatch in order to avoid breaking changes with the handler failure rerouting,
   * we still want to report the error to the context for proper unit testing.
   */
  private void dispatch(Handler<RoutingContext> handler) {
    try {
      handler.handle(this);
    } catch (AssertionError t) {
      // Report to Vert.x context for JUnit integration
      ContextInternal ctx = ((HttpServerRequestInternal) request()).context();
      try {
        ctx.reportException(t);
      } catch (Throwable ignore) {
      }
      // Rethrow as it is expected
      throw t;
    }
  }

  private void handleContext(RouteState route) {
    Handler<RoutingContext> handler = route.getContextHandlers().get(currentRouteNextHandlerIndex - 1);
    dispatch(handler);
  }

  private void handleFailure(RouteState route) {
    Handler<RoutingContext> handler = route.getFailureHandlers().get(currentRouteNextFailureHandlerIndex - 1);
    dispatch(handler);
  }

  boolean iterateNext() {
    boolean failed = failed();
    if (currentRoute != null) { // Handle multiple handlers inside route object
      try {
        if (!failed && currentRoute.hasNextContextHandler(this)) {
          CURRENT_ROUTE_NEXT_HANDLER_INDEX.incrementAndGet(this);
          resetMatchFailure();
          handleContext(currentRoute);
          return true;
        } else if (failed && currentRoute.hasNextFailureHandler(this)) {
          CURRENT_ROUTE_NEXT_FAILURE_HANDLER_INDEX.incrementAndGet(this);
          handleFailure(currentRoute);
          return true;
        }

        RouterImpl subRouter = (RouterImpl) currentRoute.getSubRouter();
        if (subRouter != null) {
          int statusCode = statusCode();
          if (statusCode == -1) {
            statusCode = failed ? 500 : matchFailure;
          }
          Handler<RoutingContext> errorHandler = subRouter.getErrorHandlerByStatusCode(statusCode);
          if (errorHandler != null) {
            errorHandler.handle(this);
            return true;
          }
        }
      } catch (Throwable t) {
        handleInHandlerRuntimeFailure(currentRoute.getRouter(), failed, t);
        return true;
      }
    }
    // Search for more handlers
    if (matches == null) {
      matches = routing.matches(this);
    }
    while (true) {
      // state is locked at this moment
      RouteMatch<RouteImpl> match;
      try {
        // the next route whose path matches
        match = matches.hasNext() ? matches.next() : null;
      } catch (Throwable e) {
        // Failure when matching the path, which is not valid when the exception is an IllegalArgumentException
        if (LOG.isTraceEnabled()) {
          LOG.trace("Throwable thrown during iteration", e);
        }
        if (!this.response().ended()) {
          unhandledFailure((e instanceof IllegalArgumentException) ? 400 : -1, e, (RouterImpl) currentRouter);
        }
        return true;
      }
      if (match == null) {
        break;
      }
      // the routing gives back what it was given: take the state the route has now
      RouteState routeState = match.route().state();

      CURRENT_ROUTE_NEXT_HANDLER_INDEX.set(this, 0);
      CURRENT_ROUTE_NEXT_FAILURE_HANDLER_INDEX.set(this, 0);
      if (!routeState.isEnabled()) {
        continue;
      }
      if (failed ? !routeState.hasNextFailureHandler(this) : !routeState.hasNextContextHandler(this)) {
        // The route has no handler for the request, or no failure handler when the request failed
        continue;
      }
      try {
        int matchResult;
        if (routeState.matchesMethod(request())) {
          // tell this context the rest of the path and the path params
          matchingRoute = routeState;
          match.update(this);
          matchResult = 0;
        } else {
          // the path matches, but the method is wrong
          matchResult = 405;
        }
        if (matchResult == 0) {
          matchResult = routeState.matchesHeaders(this);
        }
        if (matchResult == 0) {
          if (LOG.isTraceEnabled()) {
            LOG.trace("Route matches: " + routeState);
          }
          resetMatchFailure();
          try {
            currentRoute = routeState;
            request().routed(currentRoute.getName());
            if (LOG.isTraceEnabled()) {
              LOG.trace("Calling the " + (failed ? "failure" : "") + " handler");
            }
            if (failed) {
              CURRENT_ROUTE_NEXT_FAILURE_HANDLER_INDEX.incrementAndGet(this);
              handleFailure(routeState);
            } else {
              CURRENT_ROUTE_NEXT_HANDLER_INDEX.incrementAndGet(this);
              handleContext(routeState);
            }
          } catch (Throwable t) {
            handleInHandlerRuntimeFailure(routeState.getRouter(), failed, t);
          }
          return true;
        } else if (matchResult == 405) {
          //We need to add supported methods for route in case we need to send 405 at end
          allowedMethods.addAll(routeState.getMethods());
          // invalid method match, means that
          // we should "update" the failure if not found to be invalid method
          if (this.matchFailure == 404) {
            this.matchFailure = matchResult;
          }
        } else if (matchResult == 415) {
          // invalid content type
          // send allowed content types
          allowedContentTypes.addAll(routeState.getConsumes());
          this.matchFailure = matchResult;
        } else if (matchResult != 404) {
          this.matchFailure = matchResult;
        }
      } catch (Throwable e) {
        if (LOG.isTraceEnabled()) {
          LOG.trace("IllegalArgumentException thrown during iteration", e);
        }
        // Failure in matches algorithm (If the exception is instanceof IllegalArgumentException probably is a QueryStringDecoder error!)
        if (!this.response().ended()) {
          unhandledFailure((e instanceof IllegalArgumentException) ? 400 : -1, e, routeState.getRouter());
        }
        return true;
      }
    }
    return false;
  }

  private void handleInHandlerRuntimeFailure(RouterImpl router, boolean failed, Throwable t) {
    if (!failed) {
      if (LOG.isTraceEnabled()) {
        LOG.trace("Failing the routing");
      }
      fail(t);
    } else {
      // Failure in handling failure!
      if (LOG.isTraceEnabled()) {
        LOG.trace("Failure in handling failure");
      }
      unhandledFailure(-1, t, router);
    }
  }

  protected void unhandledFailure(int statusCode, Throwable failure, RouterImpl router) {
    int code = statusCode != -1 ?
      statusCode :
      (failure instanceof HttpException) ?
        ((HttpException) failure).getStatusCode() :
        500;

    Handler<RoutingContext> errorHandler = router.getErrorHandlerByStatusCode(code);
    if (errorHandler != null) {
      try {
        errorHandler.handle(this);
      } catch (Throwable t) {
        LOG.error("Error in error handler", t);
      }
    } else {
      // if there are no user defined handlers, we will log the exception
      LOG.error("Unhandled exception in router", failure);
    }

    if (!response().ended() && !response().closed()) {
      try {
        if (response().headWritten()) {
          response().reset(code);
        } else {
          response().setStatusCode(code);
        }
      } catch (IllegalArgumentException e) {
        // means that there are invalid chars in the status message
        response()
          .setStatusMessage(HttpResponseStatus.valueOf(code).reasonPhrase())
          .setStatusCode(code);
      } finally {
        if (!response().headWritten()) {
          response().end(response().getStatusMessage());
        }
      }
    }
  }

  private void resetMatchFailure() {
    this.matchFailure = 404;
  }
}
