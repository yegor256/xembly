/*
 * SPDX-FileCopyrightText: Copyright (c) 2013-2026 Yegor Bugayenko
 * SPDX-License-Identifier: MIT
 */
package org.xembly;

import com.jcabi.immutable.ArrayMap;
import com.jcabi.matchers.XhtmlMatchers;
import com.jcabi.xml.XMLDocument;
import java.util.List;
import javax.xml.parsers.DocumentBuilderFactory;
import org.apache.commons.lang3.StringUtils;
import org.cactoos.experimental.Threads;
import org.cactoos.scalar.LengthOf;
import org.cactoos.scalar.Repeated;
import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Node;

/**
 * Test case for {@link Directives}.
 *
 * @since 0.1
 */
final class DirectivesTest {

    @Test
    void makesXmlDocument() throws Exception {
        MatcherAssert.assertThat(
            "Can't build XML document",
            XhtmlMatchers.xhtml(
                new Xembler(
                    new Directives()
                        .pi("xml-stylesheet", "none")
                        .add("page")
                        .attr("the-name", "with €")
                        .add("child-node")
                        .set(String.format(" the text%n")).up()
                        .add("big_text").cdata(
                            String.format("<<hello%n%n!!!>>")
                        ).up()
                ).xml()
            ),
            XhtmlMatchers.hasXPaths(
                "/page[@the-name]",
                String.format("/page/big_text[.='<<hello%n%n!!!>>']")
            )
        );
    }

    @Test
    void parsesIncomingGrammar() {
        MatcherAssert.assertThat(
            "Can't parse directives",
            new Directives("XPATH '//orders[@id=\"152\"]'; SET 'test';"),
            Matchers.iterableWithSize(2)
        );
    }

    @Test
    void throwsOnBrokenGrammar() {
        Assertions.assertThrows(
            SyntaxException.class,
            () -> new Directives("not a xembly at all"),
            "Can't detect broken grammar"
        );
    }

    @Test
    void throwsOnBrokenXmlContent() {
        Assertions.assertThrows(
            SyntaxException.class,
            () -> new Directives(String.format("ADD 't';%nADD '\033';")),
            "Can't detect broken XML content"
        );
    }

    @Test
    void throwsOnBrokenEscapedXmlContent() {
        Assertions.assertThrows(
            SyntaxException.class,
            () -> new Directives("ADD '&#27;';"),
            "Can't detect broken escaped XML content"
        );
    }

    @Test
    void throwsOnMalformedEntityInArgument() {
        Assertions.assertThrows(
            SyntaxException.class,
            () -> new Directives("ADD 'a'; SET 'x&;y';"),
            "Can't detect empty XML symbol in argument"
        );
        Assertions.assertThrows(
            SyntaxException.class,
            () -> new Directives("ADD 'a'; SET 'x&#xZZ;y';"),
            "Can't detect broken numeric XML symbol in argument"
        );
    }

    @Test
    void unescapesHexEntityInArgument() throws Exception {
        MatcherAssert.assertThat(
            "Hex entities must decode in directive arguments",
            new Directives("SET '&#x41;';").iterator().next().toString(),
            Matchers.equalTo("SET \"A\"")
        );
    }

    @Test
    void parsesEmptyArgumentInSingleQuotes() {
        MatcherAssert.assertThat(
            "Empty single-quoted argument must not be dropped",
            new Directives("SET '';").iterator().next().toString(),
            Matchers.equalTo("SET \"\"")
        );
    }

    @Test
    void parsesEmptyArgumentInDoubleQuotes() {
        MatcherAssert.assertThat(
            "Empty double-quoted argument must not be dropped",
            new Directives("SET \"\";").iterator().next().toString(),
            Matchers.equalTo("SET \"\"")
        );
    }

    @Test
    void roundTripsEmptyTextThroughPrinting() {
        MatcherAssert.assertThat(
            "Empty text must survive the round trip through printing",
            new Directives(new Directives().set("").toString()).iterator().next().toString(),
            Matchers.equalTo("SET \"\"")
        );
    }

    @Test
    void addsMapOfValues() throws Exception {
        final Document dom = DocumentBuilderFactory.newInstance()
            .newDocumentBuilder().newDocument();
        dom.appendChild(dom.createElement("root"));
        new Xembler(
            new Directives().xpath("/root").add(
                new ArrayMap<String, Object>()
                    .with("first", 1)
                    .with("second", "two")
            ).add("third")
        ).apply(dom);
        MatcherAssert.assertThat(
            "Can't add map of values",
            XhtmlMatchers.xhtml(dom),
            XhtmlMatchers.hasXPaths(
                "/root/first[.=1]",
                "/root/second[.='two']",
                "/root/third"
            )
        );
    }

    @Test
    void ignoresEmptyInput() {
        MatcherAssert.assertThat(
            "Can't ignore empty input",
            new Directives(String.format("%n\t   %n")),
            Matchers.emptyIterable()
        );
    }

    @Test
    void performsFullScaleModifications() throws Exception {
        final Document dom = DocumentBuilderFactory.newInstance()
            .newDocumentBuilder().newDocument();
        new Xembler(
            new Directives(
                new Directives()
                    .add("html").attr("xmlns", "http://www.w3.org/1999/xhtml")
                    .add("body")
                    .add("p")
                    .set("€ \\")
                    .toString()
            )
        ).apply(dom);
        MatcherAssert.assertThat(
            "Can't perform full-scale modifications",
            XhtmlMatchers.xhtml(dom),
            XhtmlMatchers.hasXPaths(
                "/xhtml:html",
                "/xhtml:html/body/p[.='€ \\']"
            )
        );
    }

    @Test
    void copiesExistingNode() throws Exception {
        final Document dom = DocumentBuilderFactory.newInstance()
            .newDocumentBuilder().newDocument();
        new Xembler(
            new Directives().add("dudes").append(
                Directives.copyOf(
                    new XMLDocument(
                        StringUtils.join(
                            "<jeff name='Jeffrey'><first/><second/>",
                            "<?some-pi test?>",
                            "<file a='x'><f><name>€</name></f></file>",
                            "<!-- some comment -->",
                            "<x><![CDATA[hey you]]></x>  </jeff>"
                        )
                    ).deepCopy()
                )
            )
        ).apply(dom);
        MatcherAssert.assertThat(
            "Can't copy existing node",
            XhtmlMatchers.xhtml(dom),
            XhtmlMatchers.hasXPaths(
                "/dudes/jeff[@name = 'Jeffrey']",
                "/dudes/jeff[first and second]",
                "/dudes/jeff/file[@a='x']/f[name='€']"
            )
        );
    }

    @Test
    void copiesLoneCdata() throws Exception {
        final Document source = DocumentBuilderFactory.newInstance()
            .newDocumentBuilder().newDocument();
        final Node root = source.appendChild(source.createElement("root"));
        root.appendChild(source.createCDATASection("a < b"));
        final Node child = new Xembler(
            new Directives().add("root").append(Directives.copyOf(root))
        ).dom().getDocumentElement().getFirstChild();
        MatcherAssert.assertThat(
            "Can't preserve a CDATA section when copying",
            List.of(child.getNodeType(), child.getNodeValue()),
            Matchers.is(List.of(Node.CDATA_SECTION_NODE, "a < b"))
        );
    }

    @Test
    void appendsExistingNode() throws Exception {
        final Document dom = DocumentBuilderFactory.newInstance()
            .newDocumentBuilder().newDocument();
        new Xembler(
            new Directives().add("guys").append(
                new XMLDocument(
                    StringUtils.join(
                        "<joe name='Joey'><first/><second/>",
                        "<io a='x'><f><name>€</name></f></io>",
                        "<x><![CDATA[hey you]]></x>  </joe>"
                    )
                ).deepCopy()
            )
        ).apply(dom);
        MatcherAssert.assertThat(
            "Can't append existing node",
            XhtmlMatchers.xhtml(dom),
            XhtmlMatchers.hasXPaths(
                "/guys/joe[@name = 'Joey']",
                "/guys/joe[first and second]",
                "/guys/joe/io[@a='x']/f[name='€']"
            )
        );
    }

    @Test
    void addsElementsCaseSensitively() throws Exception {
        MatcherAssert.assertThat(
            "Can't add elements case-sensitively",
            new Xembler(new Directives().add("XHtml").addIf("Body")).xml(),
            XhtmlMatchers.hasXPaths(
                "/XHtml",
                "/XHtml/Body"
            )
        );
    }

    @Test
    void convertsToString() {
        final Directives dirs = new Directives();
        for (int idx = 0; idx < 10; ++idx) {
            dirs.add("HELLO");
        }
        MatcherAssert.assertThat(
            "Can't convert to string",
            dirs,
            Matchers.hasToString(Matchers.containsString("8:"))
        );
    }

    @Test
    void parsesBackFromString() {
        final Directives dirs = new Directives();
        for (int idx = 0; idx < 10; ++idx) {
            dirs.add("HELLO");
        }
        MatcherAssert.assertThat(
            "Can't parse back from string",
            new Directives(dirs.toString()),
            Matchers.not(Matchers.emptyIterable())
        );
    }

    @Test
    void pushesAndPopsCursor() throws Exception {
        MatcherAssert.assertThat(
            "Can't push and pop cursor",
            XhtmlMatchers.xhtml(
                new Xembler(
                    new Directives()
                        .add("jeff")
                        .push().add("lebowski")
                        .push().xpath("/jeff").add("dude").pop()
                        .attr("birthday", "today").pop()
                        .add("los-angeles")
                ).xml()
            ),
            XhtmlMatchers.hasXPaths(
                "/jeff/lebowski[@birthday]",
                "/jeff/los-angeles",
                "/jeff/dude"
            )
        );
    }

    @Test
    void prefixesItemsWithNamespaces() throws Exception {
        MatcherAssert.assertThat(
            "Can't prefix items with namespaces",
            new Xembler(
                new Directives()
                    .add("bbb")
                    .attr("xmlns:x", "http://www.w3.org/1999/xhtml")
                    .add("x:node").set("HELLO WORLD!")
            ).xml(),
            XhtmlMatchers.hasXPath("//xhtml:node")
        );
    }

    @Test
    void acceptsFromMultipleThreads() throws Exception {
        MatcherAssert.assertThat(
            "Can't accept from multiple threads",
            XhtmlMatchers.xhtml(
                new Xembler(DirectivesTest.concurrent(50)).xml()
            ),
            XhtmlMatchers.hasXPath("/mt6[count(foo9[@yu])=50]")
        );
    }

    @Test
    void addsComments() throws Exception {
        MatcherAssert.assertThat(
            "Can't add comments",
            new Xembler(
                new Directives()
                    .add("victory")
                    .comment(Xembler.escape("Yes, we <win>!"))
            ).xml(),
            XhtmlMatchers.hasXPath("//comment()")
        );
    }

    @Test
    void appendsDirs() {
        MatcherAssert.assertThat(
            "Can't append directives",
            new Directives().add("0").append(
                new Directives().add("1")
            ).add("2").toString(),
            Matchers.equalTo("ADD \"0\";ADD \"1\";ADD \"2\";")
        );
    }

    @Test
    void hasUnknownCommand() {
        Assertions.assertThrows(
            SyntaxException.class,
            () -> new Directives("hello 'hey';"),
            "Can't detect unknown command"
        );
    }

    @Test
    void doesNotHaveQuoteInSimpleCommand() {
        Assertions.assertThrows(
            SyntaxException.class,
            () -> new Directives("ADD ;"),
            "Can't detect missing quote in simple command"
        );
    }

    @Test
    void containsWrongSymbolsAfterSimpleCommandArgument() {
        Assertions.assertThrows(
            SyntaxException.class,
            () -> new Directives("ADD 'o' wrong;"),
            "Can't detect wrong symbols after simple command argument"
        );
    }

    @Test
    void hasManyArgumentsForSimpleCommand() {
        Assertions.assertThrows(
            SyntaxException.class,
            () -> new Directives("ADD 'o' ' ;"),
            "Can't detect many arguments for simple command"
        );
    }

    @Test
    void containsSemicolonAfterFirstArgumentInComplexCommand() {
        Assertions.assertThrows(
            SyntaxException.class,
            () -> new Directives("ATTR 'o';"),
            "Can't detect semicolon after first argument in complex command"
        );
    }

    @Test
    void doesNotContainCommaAfterFirstArgumentInComplexCommand() {
        Assertions.assertThrows(
            SyntaxException.class,
            () -> new Directives("ATTR 'o' .;"),
            "Can't detect missing comma after first argument in complex command"
        );
    }

    @Test
    void containsUnexpectedSemicolonAfterCommaInComplexCommand() {
        Assertions.assertThrows(
            SyntaxException.class,
            () -> new Directives("ATTR 'o' , ;"),
            "Can't detect unexpected semicolon after comma in complex command"
        );
    }

    @Test
    void doesNotContainQuoteAfterFirstArgumentInComplexCommand() {
        Assertions.assertThrows(
            SyntaxException.class,
            () -> new Directives("ATTR 'o' , x ;"),
            "Can't detect missing quote after first argument in complex command"
        );
    }

    @Test
    void containsUnexpectedSymbolsAfterSecondArgumentInComplexCommand() {
        Assertions.assertThrows(
            SyntaxException.class,
            () -> new Directives("ATTR 'o' , \"x\" y ;"),
            "Can't detect unexpected symbols after second argument in complex command"
        );
    }

    private static Directives concurrent(final int tasks) throws Exception {
        final Directives result = new Directives().add("mt6");
        new LengthOf(
            new Threads<>(
                tasks / 10,
                new Repeated<>(
                    () -> {
                        result.append(
                            new Directives()
                                .add("foo9").attr("yu", "").set("some text 90").up()
                                .add("tr4").attr("s2w3", "").set("some other text 76")
                                .up()
                        );
                        return null;
                    },
                    tasks
                )
            )
        ).value();
        return result;
    }
}
