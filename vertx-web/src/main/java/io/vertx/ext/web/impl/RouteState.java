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
package io.vertx.ext.web.impl;

import io.vertx.core.Handler;
import io.vertx.core.http.HttpMethod;
import io.vertx.core.http.HttpServerRequest;
import io.vertx.core.internal.logging.Logger;
import io.vertx.core.internal.logging.LoggerFactory;
import io.vertx.core.net.HostAndPort;
import io.vertx.ext.web.MIMEHeader;
import io.vertx.ext.web.Router;
import io.vertx.ext.web.RoutingContext;
import io.vertx.ext.web.handler.*;

import java.util.*;
import java.util.regex.Pattern;

/**
 * This class encapsulates the route state, all mutations are atomic and return a new state with the mutation.
 * <p>
 * This class is thread-safe
 *
 * @author <a href="http://pmlopes@gmail.com">Paulo Lopes</a>
 */
public final class RouteState {

  private static final Logger LOG = LoggerFactory.getLogger(RouteState.class);


  enum Priority {
    PLATFORM,
    SECURITY_POLICY,
    BODY,
    MULTI_TENANT,
    AUTHENTICATION,
    INPUT_TRUST,
    AUTHORIZATION,
    USER
  }

  private static Priority weight(Handler<RoutingContext> handler) {
    if (handler instanceof PlatformHandler) {
      return Priority.PLATFORM;
    }
    if (handler instanceof SecurityPolicyHandler) {
      return Priority.SECURITY_POLICY;
    }
    if (handler instanceof BodyHandler) {
      return Priority.BODY;
    }
    if (handler instanceof MultiTenantHandler) {
      return Priority.MULTI_TENANT;
    }
    if (handler instanceof AuthenticationHandler) {
      return Priority.AUTHENTICATION;
    }
    if (handler instanceof InputTrustHandler) {
      return Priority.INPUT_TRUST;
    }
    if (handler instanceof AuthorizationHandler) {
      return Priority.AUTHORIZATION;
    }

    return Priority.USER;
  }

  private final RouteImpl route;

  private final Map<String, Object> metadata;
  private final String path;
  private final String name;
  private final int order;
  private final boolean enabled;
  private final Set<HttpMethod> methods;
  private final Set<MIMEHeader> consumes;
  private final boolean emptyBodyPermittedWithConsumes;
  private final Set<MIMEHeader> produces;
  private final List<Handler<RoutingContext>> contextHandlers;
  private final List<Handler<RoutingContext>> failureHandlers;
  private final boolean added;
  // The regex set as the path of the route, as it was set
  private final String regex;
  private final List<String> groups;
  private final boolean useNormalizedPath;
  private final Pattern virtualHostPattern;
  private final boolean pathEndsWithSlash;
  private final boolean exclusive;
  private final boolean exactPath;
  private final Router subRouter;

  private RouteState(RouteImpl route, Map<String, Object> metadata, String path, String name, int order, boolean enabled, Set<HttpMethod> methods, Set<MIMEHeader> consumes, boolean emptyBodyPermittedWithConsumes, Set<MIMEHeader> produces, List<Handler<RoutingContext>> contextHandlers, List<Handler<RoutingContext>> failureHandlers, boolean added, String regex, List<String> groups, boolean useNormalizedPath, Pattern virtualHostPattern, boolean pathEndsWithSlash, boolean exclusive, boolean exactPath, Router subRouter) {
    this.route = route;
    this.metadata = metadata;
    this.path = path;
    this.name = name;
    this.order = order;
    this.enabled = enabled;
    this.methods = methods;
    this.consumes = consumes;
    this.emptyBodyPermittedWithConsumes = emptyBodyPermittedWithConsumes;
    this.produces = produces;
    this.contextHandlers = contextHandlers;
    this.failureHandlers = failureHandlers;
    this.added = added;
    this.regex = regex;
    this.groups = groups;
    this.useNormalizedPath = useNormalizedPath;
    this.virtualHostPattern = virtualHostPattern;
    this.pathEndsWithSlash = pathEndsWithSlash;
    this.exclusive = exclusive;
    this.exactPath = exactPath;
    this.subRouter = subRouter;
  }

  RouteState(RouteImpl route, int order) {
    this(
      route,
      null,
      null,
      null,
      order,
      true,
      null,
      null,
      false,
      null,
      null,
      null,
      false,
      null,
      null,
      true,
      null,
      false,
      false,
      true,
      null);
  }

  public RouteImpl getRoute() {
    return route;
  }

  public RouterImpl getRouter() {
    return route.router();
  }

  public RouteState putMetadata(String key, Object value) {
    Map<String, Object> metadata = this.metadata == null ? new HashMap<>() : new HashMap<>(this.metadata);
    if (value == null) {
      metadata.remove(key);
    } else {
      metadata.put(key, value);
    }

    return new RouteState(
      this.route,
      Collections.unmodifiableMap(metadata),
      this.path,
      this.name,
      this.order,
      this.enabled,
      this.methods,
      this.consumes,
      this.emptyBodyPermittedWithConsumes,
      this.produces,
      this.contextHandlers,
      this.failureHandlers,
      this.added,
      this.regex,
      this.groups,
      this.useNormalizedPath,
      this.virtualHostPattern,
      this.pathEndsWithSlash,
      this.exclusive,
      this.exactPath,
      this.subRouter);
  }

  public Map<String, Object> getMetadata() {
    return metadata;
  }

  public String getPath() {
    return path;
  }

  RouteState setPath(String path) {
    return new RouteState(
      this.route,
      this.metadata,
      path,
      this.name,
      this.order,
      this.enabled,
      this.methods,
      this.consumes,
      this.emptyBodyPermittedWithConsumes,
      this.produces,
      this.contextHandlers,
      this.failureHandlers,
      this.added,
      this.regex,
      this.groups,
      this.useNormalizedPath,
      this.virtualHostPattern,
      this.pathEndsWithSlash,
      this.exclusive,
      this.exactPath,
      this.subRouter);
  }

  public int getOrder() {
    return order;
  }

  RouteState setOrder(int order) {
    return new RouteState(
      this.route,
      this.metadata,
      this.path,
      this.name,
      order,
      this.enabled,
      this.methods,
      this.consumes,
      this.emptyBodyPermittedWithConsumes,
      this.produces,
      this.contextHandlers,
      this.failureHandlers,
      this.added,
      this.regex,
      this.groups,
      this.useNormalizedPath,
      this.virtualHostPattern,
      this.pathEndsWithSlash,
      this.exclusive,
      this.exactPath,
      this.subRouter);
  }

  public boolean isEnabled() {
    return enabled;
  }

  RouteState setEnabled(boolean enabled) {
    return new RouteState(
      this.route,
      this.metadata,
      this.path,
      this.name,
      this.order,
      enabled,
      this.methods,
      this.consumes,
      this.emptyBodyPermittedWithConsumes,
      this.produces,
      this.contextHandlers,
      this.failureHandlers,
      this.added,
      this.regex,
      this.groups,
      this.useNormalizedPath,
      this.virtualHostPattern,
      this.pathEndsWithSlash,
      this.exclusive,
      this.exactPath,
      this.subRouter);
  }

  public Set<HttpMethod> getMethods() {
    return methods;
  }

  RouteState setMethods(Set<HttpMethod> methods) {
    return new RouteState(
      this.route,
      this.metadata,
      this.path,
      this.name,
      this.order,
      this.enabled,
      methods,
      this.consumes,
      this.emptyBodyPermittedWithConsumes,
      this.produces,
      this.contextHandlers,
      this.failureHandlers,
      this.added,
      this.regex,
      this.groups,
      this.useNormalizedPath,
      this.virtualHostPattern,
      this.pathEndsWithSlash,
      this.exclusive,
      this.exactPath,
      this.subRouter);
  }

  public RouteState addMethod(HttpMethod method) {
    RouteState newState = new RouteState(
      this.route,
      this.metadata,
      this.path,
      this.name,
      this.order,
      this.enabled,
      this.methods == null ? new HashSet<>() : new HashSet<>(this.methods),
      this.consumes,
      this.emptyBodyPermittedWithConsumes,
      this.produces,
      this.contextHandlers,
      this.failureHandlers,
      this.added,
      this.regex,
      this.groups,
      this.useNormalizedPath,
      this.virtualHostPattern,
      this.pathEndsWithSlash,
      this.exclusive,
      this.exactPath,
      this.subRouter);

    newState.methods.add(method);
    return newState;
  }

  public Set<MIMEHeader> getConsumes() {
    return consumes;
  }

  RouteState setConsumes(Set<MIMEHeader> consumes) {
    return new RouteState(
      this.route,
      this.metadata,
      this.path,
      this.name,
      this.order,
      this.enabled,
      this.methods,
      consumes,
      this.emptyBodyPermittedWithConsumes,
      this.produces,
      this.contextHandlers,
      this.failureHandlers,
      this.added,
      this.regex,
      this.groups,
      this.useNormalizedPath,
      this.virtualHostPattern,
      this.pathEndsWithSlash,
      this.exclusive,
      this.exactPath,
      this.subRouter);
  }

  RouteState addConsume(MIMEHeader mime) {
    RouteState newState = new RouteState(
      this.route,
      this.metadata,
      this.path,
      this.name,
      this.order,
      this.enabled,
      this.methods,
      this.consumes == null ? new LinkedHashSet<>() : new LinkedHashSet<>(this.consumes),
      this.emptyBodyPermittedWithConsumes,
      this.produces,
      this.contextHandlers,
      this.failureHandlers,
      this.added,
      this.regex,
      this.groups,
      this.useNormalizedPath,
      this.virtualHostPattern,
      this.pathEndsWithSlash,
      this.exclusive,
      this.exactPath,
      this.subRouter);

    newState.consumes.add(mime);
    return newState;
  }

  public boolean isEmptyBodyPermittedWithConsumes() {
    return emptyBodyPermittedWithConsumes;
  }

  RouteState setEmptyBodyPermittedWithConsumes(boolean emptyBodyPermittedWithConsumes) {
    return new RouteState(
      this.route,
      this.metadata,
      this.path,
      this.name,
      this.order,
      this.enabled,
      this.methods,
      this.consumes,
      emptyBodyPermittedWithConsumes,
      this.produces,
      this.contextHandlers,
      this.failureHandlers,
      this.added,
      this.regex,
      this.groups,
      this.useNormalizedPath,
      this.virtualHostPattern,
      this.pathEndsWithSlash,
      this.exclusive,
      this.exactPath,
      this.subRouter);
  }

  public Set<MIMEHeader> getProduces() {
    return produces;
  }

  RouteState setProduces(Set<MIMEHeader> produces) {
    return new RouteState(
      this.route,
      this.metadata,
      this.path,
      this.name,
      this.order,
      this.enabled,
      this.methods,
      this.consumes,
      this.emptyBodyPermittedWithConsumes,
      produces,
      this.contextHandlers,
      this.failureHandlers,
      this.added,
      this.regex,
      this.groups,
      this.useNormalizedPath,
      this.virtualHostPattern,
      this.pathEndsWithSlash,
      this.exclusive,
      this.exactPath,
      this.subRouter);
  }

  RouteState addProduce(MIMEHeader mime) {
    RouteState newState = new RouteState(
      this.route,
      this.metadata,
      this.path,
      this.name,
      this.order,
      this.enabled,
      this.methods,
      this.consumes,
      this.emptyBodyPermittedWithConsumes,
      this.produces == null ? new LinkedHashSet<>() : new LinkedHashSet<>(this.produces),
      this.contextHandlers,
      this.failureHandlers,
      this.added,
      this.regex,
      this.groups,
      this.useNormalizedPath,
      this.virtualHostPattern,
      this.pathEndsWithSlash,
      this.exclusive,
      this.exactPath,
      this.subRouter);

    newState.produces.add(mime);
    return newState;
  }

  public List<Handler<RoutingContext>> getContextHandlers() {
    return contextHandlers;
  }

  public int getContextHandlersLength() {
    return contextHandlers == null ? 0 : contextHandlers.size();
  }

  RouteState setContextHandlers(List<Handler<RoutingContext>> contextHandlers) {
    return new RouteState(
      this.route,
      this.metadata,
      this.path,
      this.name,
      this.order,
      this.enabled,
      this.methods,
      this.consumes,
      this.emptyBodyPermittedWithConsumes,
      this.produces,
      contextHandlers,
      this.failureHandlers,
      this.added,
      this.regex,
      this.groups,
      this.useNormalizedPath,
      this.virtualHostPattern,
      this.pathEndsWithSlash,
      this.exclusive,
      this.exactPath,
      this.subRouter);
  }

  RouteState addContextHandler(Handler<RoutingContext> contextHandler) {
    RouteState newState = new RouteState(
      this.route,
      this.metadata,
      this.path,
      this.name,
      this.order,
      this.enabled,
      this.methods,
      this.consumes,
      this.emptyBodyPermittedWithConsumes,
      this.produces,
      this.contextHandlers == null ? new ArrayList<>() : new ArrayList<>(this.contextHandlers),
      this.failureHandlers,
      this.added,
      this.regex,
      this.groups,
      this.useNormalizedPath,
      this.virtualHostPattern,
      this.pathEndsWithSlash,
      this.exclusive,
      this.exactPath,
      this.subRouter);

    int len = newState.contextHandlers.size();
    final Priority weight = weight(contextHandler);
    if (len > 0) {
      Handler<RoutingContext> lastHandler = newState.contextHandlers.get(len - 1);
      final Priority lastWeight = weight(lastHandler);
      if (lastWeight.ordinal() > weight.ordinal()) {
        failOrWarn("Cannot add [" + weight.name() + "] handler to route with [" + lastWeight.name() + "] handler at index " + (len - 1));
      }
      if (contextHandler instanceof ProtocolUpgradeHandler && newState.hasBodyHandler()) {
        failOrWarn("Cannot add [PROTOCOL_UPGRADE] handler to route with [BODY] handler");
      }
    }

    newState.contextHandlers.add(contextHandler);
    return newState;
  }

  private static void failOrWarn(String message) {
    // when lenient mode is disabled, throw IllegalStateException to signal that the setup is incorrect
    if (!Boolean.getBoolean("io.vertx.web.router.setup.lenient")) {
      throw new IllegalStateException(message);
    }
    LOG.warn(message);
  }

  private boolean hasBodyHandler() {
    for (Handler<RoutingContext> contextHandler : contextHandlers) {
      if (contextHandler instanceof BodyHandler) {
        return true;
      }
    }
    return false;
  }

  public List<Handler<RoutingContext>> getFailureHandlers() {
    return failureHandlers;
  }

  public int getFailureHandlersLength() {
    return failureHandlers == null ? 0 : failureHandlers.size();
  }

  RouteState setFailureHandlers(List<Handler<RoutingContext>> failureHandlers) {
    return new RouteState(
      this.route,
      this.metadata,
      this.path,
      this.name,
      this.order,
      this.enabled,
      this.methods,
      this.consumes,
      this.emptyBodyPermittedWithConsumes,
      this.produces,
      this.contextHandlers,
      failureHandlers,
      this.added,
      this.regex,
      this.groups,
      this.useNormalizedPath,
      this.virtualHostPattern,
      this.pathEndsWithSlash,
      this.exclusive,
      this.exactPath,
      this.subRouter);
  }

  RouteState addFailureHandler(Handler<RoutingContext> failureHandler) {
    RouteState newState = new RouteState(
      this.route,
      this.metadata,
      this.path,
      this.name,
      this.order,
      this.enabled,
      this.methods,
      this.consumes,
      this.emptyBodyPermittedWithConsumes,
      this.produces,
      this.contextHandlers,
      this.failureHandlers == null ? new ArrayList<>() : new ArrayList<>(this.failureHandlers),
      this.added,
      this.regex,
      this.groups,
      this.useNormalizedPath,
      this.virtualHostPattern,
      this.pathEndsWithSlash,
      this.exclusive,
      this.exactPath,
      this.subRouter);

    newState.failureHandlers.add(failureHandler);
    return newState;
  }

  public boolean isAdded() {
    return added;
  }

  RouteState setAdded(boolean added) {
    return new RouteState(
      this.route,
      this.metadata,
      this.path,
      this.name,
      this.order,
      this.enabled,
      this.methods,
      this.consumes,
      this.emptyBodyPermittedWithConsumes,
      this.produces,
      this.contextHandlers,
      this.failureHandlers,
      added,
      this.regex,
      this.groups,
      this.useNormalizedPath,
      this.virtualHostPattern,
      this.pathEndsWithSlash,
      this.exclusive,
      this.exactPath,
      this.subRouter);
  }

  /**
   * @return the regex set as the path of the route, as it was set, {@code null} when the route has none
   */
  public String getRegex() {
    return regex;
  }

  /**
   * @return whether the path of the route declares params, and the route has no regex
   */
  public boolean isParamPath() {
    return regex == null && path != null && path.indexOf(':') != -1;
  }

  /**
   * @return whether the path of the route is a pattern: a regex, or a path that declares params
   */
  public boolean isPatternPath() {
    return regex != null || (path != null && path.indexOf(':') != -1);
  }

  RouteState setRegex(String regex) {
    return new RouteState(
      this.route,
      this.metadata,
      this.path,
      this.name,
      this.order,
      this.enabled,
      this.methods,
      this.consumes,
      this.emptyBodyPermittedWithConsumes,
      this.produces,
      this.contextHandlers,
      this.failureHandlers,
      this.added,
      regex,
      this.groups,
      this.useNormalizedPath,
      this.virtualHostPattern,
      this.pathEndsWithSlash,
      this.exclusive,
      this.exactPath,
      this.subRouter);
  }

  /**
   * @return the names set for the groups of the regex of the route, {@code null} when none was set
   */
  public List<String> getGroups() {
    return groups;
  }

  RouteState setGroups(List<String> groups) {
    return new RouteState(
      this.route,
      this.metadata,
      this.path,
      this.name,
      this.order,
      this.enabled,
      this.methods,
      this.consumes,
      this.emptyBodyPermittedWithConsumes,
      this.produces,
      this.contextHandlers,
      this.failureHandlers,
      this.added,
      this.regex,
      groups,
      this.useNormalizedPath,
      this.virtualHostPattern,
      this.pathEndsWithSlash,
      this.exclusive,
      this.exactPath,
      this.subRouter);
  }

  RouteState addGroup(String group) {
    RouteState newState = new RouteState(
      this.route,
      this.metadata,
      this.path,
      this.name,
      this.order,
      this.enabled,
      this.methods,
      this.consumes,
      this.emptyBodyPermittedWithConsumes,
      this.produces,
      this.contextHandlers,
      this.failureHandlers,
      this.added,
      this.regex,
      this.groups == null ? new ArrayList<>() : new ArrayList<>(groups),
      this.useNormalizedPath,
      this.virtualHostPattern,
      this.pathEndsWithSlash,
      this.exclusive,
      this.exactPath,
      this.subRouter);

    newState.groups.add(group);
    return newState;
  }

  public boolean isUseNormalizedPath() {
    return useNormalizedPath;
  }

  RouteState setUseNormalizedPath(boolean useNormalizedPath) {
    return new RouteState(
      this.route,
      this.metadata,
      this.path,
      this.name,
      this.order,
      this.enabled,
      this.methods,
      this.consumes,
      this.emptyBodyPermittedWithConsumes,
      this.produces,
      this.contextHandlers,
      this.failureHandlers,
      this.added,
      this.regex,
      this.groups,
      useNormalizedPath,
      this.virtualHostPattern,
      this.pathEndsWithSlash,
      this.exclusive,
      this.exactPath,
      this.subRouter);
  }

  public Pattern getVirtualHostPattern() {
    return virtualHostPattern;
  }

  RouteState setVirtualHostPattern(Pattern virtualHostPattern) {
    return new RouteState(
      this.route,
      this.metadata,
      this.path,
      this.name,
      this.order,
      this.enabled,
      this.methods,
      this.consumes,
      this.emptyBodyPermittedWithConsumes,
      this.produces,
      this.contextHandlers,
      this.failureHandlers,
      this.added,
      this.regex,
      this.groups,
      this.useNormalizedPath,
      virtualHostPattern,
      this.pathEndsWithSlash,
      this.exclusive,
      this.exactPath,
      this.subRouter);
  }

  public boolean isPathEndsWithSlash() {
    return pathEndsWithSlash;
  }

  RouteState setPathEndsWithSlash(boolean pathEndsWithSlash) {
    return new RouteState(
      this.route,
      this.metadata,
      this.path,
      this.name,
      this.order,
      this.enabled,
      this.methods,
      this.consumes,
      this.emptyBodyPermittedWithConsumes,
      this.produces,
      this.contextHandlers,
      this.failureHandlers,
      this.added,
      this.regex,
      this.groups,
      this.useNormalizedPath,
      this.virtualHostPattern,
      pathEndsWithSlash,
      this.exclusive,
      this.exactPath,
      this.subRouter);
  }

  public boolean isExclusive() {
    return exclusive;
  }

  public Router getSubRouter() {
    return subRouter;
  }

  RouteState setSubRouter(Router subRouter) {
    return new RouteState(
      this.route,
      this.metadata,
      this.path,
      this.name,
      this.order,
      this.enabled,
      this.methods,
      this.consumes,
      this.emptyBodyPermittedWithConsumes,
      this.produces,
      this.contextHandlers,
      this.failureHandlers,
      this.added,
      this.regex,
      this.groups,
      this.useNormalizedPath,
      this.virtualHostPattern,
      this.pathEndsWithSlash,
      this.exclusive,
      this.exactPath,
      subRouter);
  }

  RouteState setExclusive(boolean exclusive) {
    return new RouteState(
      this.route,
      this.metadata,
      this.path,
      this.name,
      this.order,
      this.enabled,
      this.methods,
      this.consumes,
      this.emptyBodyPermittedWithConsumes,
      this.produces,
      this.contextHandlers,
      this.failureHandlers,
      this.added,
      this.regex,
      this.groups,
      this.useNormalizedPath,
      this.virtualHostPattern,
      this.pathEndsWithSlash,
      exclusive,
      this.exactPath,
      this.subRouter);
  }

  public boolean isExactPath() {
    return exactPath;
  }

  RouteState setExactPath(boolean exactPath) {
    return new RouteState(
      this.route,
      this.metadata,
      this.path,
      this.name,
      this.order,
      this.enabled,
      this.methods,
      this.consumes,
      this.emptyBodyPermittedWithConsumes,
      this.produces,
      this.contextHandlers,
      this.failureHandlers,
      this.added,
      this.regex,
      this.groups,
      this.useNormalizedPath,
      this.virtualHostPattern,
      this.pathEndsWithSlash,
      this.exclusive,
      exactPath,
      this.subRouter);
  }
  RouteState setName(String name) {
    return new RouteState(
      this.route,
      this.metadata,
      this.path,
      name,
      this.order,
      this.enabled,
      this.methods,
      this.consumes,
      this.emptyBodyPermittedWithConsumes,
      this.produces,
      this.contextHandlers,
      this.failureHandlers,
      this.added,
      this.regex,
      this.groups,
      this.useNormalizedPath,
      this.virtualHostPattern,
      this.pathEndsWithSlash,
      this.exclusive,
      this.exactPath,
      this.subRouter);
  }

  /**
   * @return whether the route has no methods, or has the method of the request
   */
  public boolean matchesMethod(HttpServerRequest request) {
    return isEmpty(methods) || methods.contains(request.method());
  }

  private static <T> boolean isEmpty(Collection<T> collection) {
    return collection == null || collection.isEmpty();
  }

  /**
   * Match the headers of the request: what the route consumes and produces, and its virtual host.
   *
   * @return 0 if the headers match, otherwise it return the status code
   */
  public int matchesHeaders(RoutingContextImplBase context) {
    if (!isEmpty(consumes)) {
      // Can this route consume the specified content type
      MIMEHeader contentType = context.parsedHeaders().contentType();
      MIMEHeader consumal = contentType.findMatchedBy(consumes);
      if (consumal == null && !(contentType.rawValue().isEmpty() && emptyBodyPermittedWithConsumes)) {
        return 415;
      }
    }
    if (!isEmpty(produces)) {
      List<MIMEHeader> acceptableTypes = context.parsedHeaders().accept();
      if(!acceptableTypes.isEmpty()) {
        MIMEHeader selectedAccept = context.parsedHeaders().findBestUserAcceptedIn(acceptableTypes, produces);
        if (selectedAccept != null) {
          context.setAcceptableContentType(selectedAccept.rawValue());
        } else {
          return 406;
        }
      }
    }
    if (!virtualHostMatches(context.request())) {
      return 404;
    }
    return 0;
  }

  /**
   * @return whether the path is {@code /} or {@code /*}. In a sub router this is a special case: such a route is
   *         a route on the mount point of the sub router, and not on what follows the mount point
   */
  public boolean isMountPointPath() {
    return path != null && path.length() == 1 && regex == null;
  }

  private boolean virtualHostMatches(HttpServerRequest request) {
    if (virtualHostPattern == null) {
      return true;
    }

    HostAndPort authority = request.authority();
    if (authority == null) {
      return false;
    }

    String host = authority.host();
    int len = host.length();

    // knowing that the shortest IPv6 is [::]
    if (len > 3 && host.charAt(0) == '[') {
      // attempt to parse IPv6
      int delim = host.indexOf(']');
      if (delim != -1) {
        // the delim must be the terminal character OR right before a ':'
        if (delim == len - 1 || host.charAt(delim + 1) == ':') {
          // OK
          host = host.substring(1, delim);
          return virtualHostPattern.matcher(host).matches();
        }
      }
    }

    // assume IPv4 or name
    int portSeparatorIdx = host.lastIndexOf(':');
    if (portSeparatorIdx != -1) {
      host = host.substring(0, portSeparatorIdx);
    }

    return virtualHostPattern.matcher(host).matches();
  }

  boolean hasNextContextHandler(RoutingContextImplBase context) {
    return context.currentRouteNextHandlerIndex() < getContextHandlersLength();
  }

  boolean hasNextFailureHandler(RoutingContextImplBase context) {
    return context.currentRouteNextFailureHandlerIndex() < getFailureHandlersLength();
  }

  public String getName() {
    if (name != null) {
      return name;
    }
    if (path != null) {
      return path;
    }
    if (regex != null) {
      return regex;
    }
    return null;
  }

  @Override
  public String toString() {
    return "RouteState{" +
      "metadata=" + metadata +
      ", path='" + path + '\'' +
      ", name=" + name +
      ", order=" + order +
      ", enabled=" + enabled +
      ", methods=" + methods +
      ", consumes=" + consumes +
      ", emptyBodyPermittedWithConsumes=" + emptyBodyPermittedWithConsumes +
      ", produces=" + produces +
      ", contextHandlers=" + contextHandlers +
      ", failureHandlers=" + failureHandlers +
      ", added=" + added +
      ", regex=" + regex +
      ", groups=" + groups +
      ", useNormalizedPath=" + useNormalizedPath +
      ", virtualHostPattern=" + virtualHostPattern +
      ", pathEndsWithSlash=" + pathEndsWithSlash +
      ", exclusive=" + exclusive +
      ", exactPath=" + exactPath +
      ", subRouter=" + subRouter +
      '}';
  }
}
