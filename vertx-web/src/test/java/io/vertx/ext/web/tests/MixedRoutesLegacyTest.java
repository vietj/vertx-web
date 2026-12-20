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
package io.vertx.ext.web.tests;

import io.vertx.ext.web.MatchingEngine;

/**
 * Run {@link MixedRoutesTest} with {@link MatchingEngine#REGEX_LEGACY}.
 */
public class MixedRoutesLegacyTest extends MixedRoutesTest {

  @Override
  protected MatchingEngine matchingEngine() {
    return MatchingEngine.REGEX_LEGACY;
  }
}
