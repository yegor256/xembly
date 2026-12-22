/*
 * SPDX-FileCopyrightText: Copyright (c) 2013-2026 Yegor Bugayenko
 * SPDX-License-Identifier: MIT
 */
package org.xembly;

import com.jcabi.matchers.XhtmlMatchers;
import javax.xml.parsers.DocumentBuilderFactory;
import org.hamcrest.MatcherAssert;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;

/**
 * Test case for {@link UpDirective}.
 *
 * @since 0.1
 */
final class UpDirectiveTest {

    @Test
    void jumpsToParentsWhenTheyExist() throws Exception {
        final Document dom = DocumentBuilderFactory.newInstance()
            .newDocumentBuilder().newDocument();
        new Xembler(
            new Directives(
                "ADD 'root'; ADD 'foo'; ADD 'bar'; UP; UP; STRICT '1';"
            )
        ).apply(dom);
        MatcherAssert.assertThat(
            "Can't jump to parents when they exist",
            XhtmlMatchers.xhtml(dom),
            XhtmlMatchers.hasXPath("/root/foo/bar")
        );
    }

    @Test
    void jumpsFromAttributeToOwningElement() throws Exception {
        MatcherAssert.assertThat(
            "Cannot modify the owning element after moving up from its attribute",
            XhtmlMatchers.xhtml(
                new Xembler(
                    new Directives().add("root").attr("id", "460")
                        .xpath("/root/@id").strict(1).up().attr("done", "yes")
                ).dom()
            ),
            XhtmlMatchers.hasXPath("/root[@id='460' and @done='yes']")
        );
    }

    @Test
    void throwsWhenNoParents() {
        Assertions.assertThrows(
            ImpossibleModificationException.class,
            () -> {
                final Document dom = DocumentBuilderFactory.newInstance()
                    .newDocumentBuilder().newDocument();
                dom.appendChild(dom.createElement("boom"));
                new Xembler(
                    new Directives("ADD 'foo'; UP; UP; UP;")
                ).apply(dom);
            },
            "Can't jump to parents when they don't exist"
        );
    }
}
