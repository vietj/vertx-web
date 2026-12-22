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

/**
 * The routing request of a router of Vert.x Web.
 * <p>
 * The router can be mounted as a sub router: the path that the routes match is what follows the mount point. It
 * starts with the final slash of the mount point when the mount point has one. A route on {@code /} or {@code /*}
 * is matched with the mount point and the full path.
 * <p>
 * A route matches the normalized path of the request, or the path as it is: the request gives both.
 */
public interface WebRoutingRequest extends MatchRequest {

  /**
   * @return the mount point of the router when it is mounted as a sub router, otherwise {@code null}
   */
  String mountPoint();

  /**
   * @return the whole path of the request, {@code null} when the request has no path
   * @throws IllegalArgumentException when the path of the request is not valid
   */
  String fullPath();

  /**
   * @return this request with the path as it is, for the routes that do not match the normalized path
   */
  WebRoutingRequest rawRequest();

}
