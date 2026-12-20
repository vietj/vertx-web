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

import io.vertx.router.matcher.RegexParam;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * How the groups of the regex of a route are named.
 */
final class RegexParams {

  // Pattern for (?<token name>) in a regex
  private static final Pattern RE_TOKEN_NAME_SEARCH = Pattern.compile("\\(\\?<([A-Za-z][A-Za-z0-9]*)>");

  private RegexParams() {
  }

  /**
   * The path params of a regex: which group gives which param.
   *
   * @throws IllegalArgumentException when the regex is not valid
   * @param names the names set for the groups of the regex, {@code null} or empty when none was set
   */
  static List<RegexParam> of(String regex, List<String> names) {
    // validates the regex
    int groupCount = Pattern.compile(regex).matcher("").groupCount();
    Predicate<String> hasGroup = hasGroup(regex);
    List<RegexParam> params = new ArrayList<>();
    if (names != null && !names.isEmpty()) {
      int len = Math.min(names.size(), groupCount);
      for (int i = 0; i < len; i++) {
        String name = names.get(i);
        // The value is taken in three ways:
        // 1. group name of type p0, p1, pN
        // 2. group name inside the regex
        // 3. No group name
        if (hasGroup.test("p" + i)) {
          params.add(RegexParam.of(name, "p" + i));
        } else if (hasGroup.test(name)) {
          params.add(RegexParam.of(name, name));
        } else {
          params.add(RegexParam.of(name, i));
        }
      }
    } else {
      // the groups that have a name, then every group
      Matcher named = RE_TOKEN_NAME_SEARCH.matcher(regex);
      while (named.find()) {
        String name = named.group(1);
        if (hasGroup.test(name)) {
          params.add(RegexParam.of(name, name));
        }
      }
      for (int i = 0; i < groupCount; i++) {
        params.add(RegexParam.of("param" + i, i));
      }
    }
    return params;
  }

  /**
   * Gives what tells whether a regex has a group with a given name.
   * <p>
   * A matcher only tells its groups after a match, and throws an {@code IllegalArgumentException} for a name that
   * is not a group. The regex is wrapped as {@code (?:regex\n)|} so that it matches the empty string with the same
   * groups; the line break ends a comment the regex can end with.
   */
  private static Predicate<String> hasGroup(String regex) {
    Matcher m = Pattern.compile("(?:" + regex + "\n)|").matcher("");
    m.matches();
    return name -> {
      try {
        m.group(name);
        return true;
      } catch (IllegalArgumentException e) {
        return false;
      }
    };
  }
}
