/*
 * SPDX-FileCopyrightText: Copyright (c) 2013-2026 Yegor Bugayenko
 * SPDX-License-Identifier: MIT
 */
package org.xembly;

import com.jcabi.matchers.XhtmlMatchers;
import java.util.HashSet;
import java.util.Set;
import javax.xml.parsers.DocumentBuilderFactory;
import org.apache.commons.lang3.StringUtils;
import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;

/**
 * Test case for {@link XattrDirective}.
 *
 * @since 0.28
 */
final class XattrDirectiveTest {

    @Test
    void setsAttributesToCurrentNodes() throws Exception {
        final Document dom = DocumentBuilderFactory.newInstance()
            .newDocumentBuilder().newDocument();
        new Xembler(
            new Directives(
                StringUtils.join(
                    "ADD 'root'; ADD 'foo'; UP; ADD 'foo';",
                    "XPATH '//*'; XATTR 'bar', 'count(//foo)';"
                )
            )
        ).apply(dom);
        MatcherAssert.assertThat(
            "Can't set attributes to current nodes",
            XhtmlMatchers.xhtml(dom),
            XhtmlMatchers.hasXPaths("/root[@bar = 2]")
        );
    }

    @Test
    void distinguishesDirectivesByAttributeName() throws Exception {
        MatcherAssert.assertThat(
            "Directives with different attribute names must not be equal",
            new XattrDirective("first", "'value'"),
            Matchers.not(
                Matchers.equalTo(new XattrDirective("second", "'value'"))
            )
        );
    }

    @Test
    void keepsDirectivesWithDifferentAttributeNamesInSet() throws Exception {
        final Set<Directive> set = new HashSet<>(0);
        set.add(new XattrDirective("first", "'value'"));
        set.add(new XattrDirective("second", "'value'"));
        MatcherAssert.assertThat(
            "Set must keep directives with different attribute names",
            set,
            Matchers.hasSize(2)
        );
    }
}
