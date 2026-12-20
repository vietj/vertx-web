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
package io.vertx.ext.web.tests.impl;

import io.vertx.ext.web.impl.routing.WebRoutingRequest;

/**
 * The routing request of a sub router, made of a mount point and the full path.
 */
final class MockMountedRoutingRequest implements WebRoutingRequest {

  private final String mountPoint;
  private final String fullPath;

  /**
   * @param mountPoint the mount point of the router, {@code null} when it is not mounted
   * @param fullPath the whole path of the request
   */
  MockMountedRoutingRequest(String mountPoint, String fullPath) {
    this.mountPoint = mountPoint;
    this.fullPath = fullPath;
  }

  @Override
  public String mountPoint() {
    return mountPoint;
  }

  @Override
  public String fullPath() {
    return fullPath;
  }

  @Override
  public WebRoutingRequest rawRequest() {
    return this;
  }

  @Override
  public String path() {
    if (mountPoint == null) {
      return fullPath;
    }
    // the final slash of the mount point is part of what follows
    int strip = mountPoint.endsWith("/") ? mountPoint.length() - 1 : mountPoint.length();
    return strip < fullPath.length() ? fullPath.substring(strip) : "";
  }
}
