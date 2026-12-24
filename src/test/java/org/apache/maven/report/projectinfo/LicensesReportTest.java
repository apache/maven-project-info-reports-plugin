/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.apache.maven.report.projectinfo;

import javax.inject.Inject;

import java.io.File;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.meterware.httpunit.GetMethodWebRequest;
import com.meterware.httpunit.TextBlock;
import com.meterware.httpunit.WebConversation;
import com.meterware.httpunit.WebLink;
import com.meterware.httpunit.WebRequest;
import com.meterware.httpunit.WebResponse;
import org.apache.maven.api.plugin.testing.Basedir;
import org.apache.maven.api.plugin.testing.InjectMojo;
import org.apache.maven.api.plugin.testing.MojoTest;
import org.apache.maven.execution.MavenSession;
import org.eclipse.aether.SessionData;
import org.junit.jupiter.api.Test;

import static org.apache.maven.api.plugin.testing.MojoExtension.getTestFile;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * @author Edwin Punzalan
 * @author <a href="mailto:vincent.siveton@gmail.com">Vincent Siveton</a>
 * @version $Id$
 */
@MojoTest(realRepositorySession = true)
@Basedir("/plugin-configs")
class LicensesReportTest extends AbstractProjectInfoTest {
    /**
     * WebConversation object
     */
    private static final WebConversation WEB_CONVERSATION = new WebConversation();

    @Inject
    private MavenSession mavenSession;

    /**
     * Test report
     *
     * @throws Exception if any
     */
    @Test
    @InjectMojo(goal = "licenses", pom = "licenses-plugin-config.xml")
    void testReport(LicensesReport mojo) throws Exception {
        readMavenProjectModel(mavenProject, "licenses-plugin-config.xml");
        mojo.execute();

        URL reportURL = getTestFile("target/licenses/licenses.html").toURI().toURL();
        assertNotNull(reportURL);

        // HTTPUnit
        WebRequest request = new GetMethodWebRequest(reportURL.toString());
        WebResponse response = WEB_CONVERSATION.getResponse(request);

        // Basic HTML tests
        assertTrue(response.isHTML());
        assertTrue(response.getContentLength() > 0);

        // Test the Page title
        String expectedTitle = prepareTitle("licenses project info", getString("report.licenses.title"));
        assertEquals(expectedTitle, response.getTitle());

        // Test the texts
        TextBlock[] textBlocks = response.getTextBlocks();
        assertEquals(getString("report.licenses.overview.title"), textBlocks[1].getText());
        assertEquals(getString("report.licenses.overview.intro"), textBlocks[2].getText());
        assertEquals(getString("report.licenses.title"), textBlocks[3].getText());
        assertEquals("The Apache Software License, Version 2.0", textBlocks[4].getText());

        // a remote license is linked by default, not downloaded
        final WebLink[] links = response.getLinks();
        assertEquals(3, links.length);
        assertEquals("https://www.apache.org/licenses/LICENSE-2.0.txt", links[1].getURLString());
    }

    @Test
    @InjectMojo(goal = "licenses", pom = "licenses-plugin-config-download.xml")
    void testReportDownloadsRemoteLicenseWhenAskedTo(LicensesReport mojo) throws Exception {
        readMavenProjectModel(mavenProject, "licenses-plugin-config-download.xml");
        mojo.execute();

        URL reportURL =
                getTestFile("target/licenses-download/licenses.html").toURI().toURL();
        WebResponse response = WEB_CONVERSATION.getResponse(new GetMethodWebRequest(reportURL.toString()));
        assertTrue(response.isHTML());

        // the license text is inlined: the only link left is the license's own one inside the text
        final WebLink[] links = response.getLinks();
        assertEquals(2, links.length);
        assertEquals("https://maven.apache.org/", links[1].getURLString());
    }

    @Test
    @InjectMojo(goal = "licenses", pom = "licenses-plugin-config-linkonly.xml")
    void testReportLinksOnly(LicensesReport mojo) throws Exception {
        readMavenProjectModel(mavenProject, "licenses-plugin-config-linkonly.xml");
        mojo.execute();

        URL reportURL =
                getTestFile("target/licenses-linkonly/licenses.html").toURI().toURL();
        assertNotNull(reportURL);

        // HTTPUnit
        WebRequest request = new GetMethodWebRequest(reportURL.toString());
        WebResponse response = WEB_CONVERSATION.getResponse(request);

        // Basic HTML tests
        assertTrue(response.isHTML());
        assertTrue(response.getContentLength() > 0);

        // Test the Page title
        String expectedTitle = prepareTitle("licenses project info", getString("report.licenses.title"));
        assertEquals(expectedTitle, response.getTitle());

        // Test the texts
        TextBlock[] textBlocks = response.getTextBlocks();
        assertEquals(getString("report.licenses.overview.title"), textBlocks[1].getText());
        assertEquals(getString("report.licenses.overview.intro"), textBlocks[2].getText());
        assertEquals(getString("report.licenses.title"), textBlocks[3].getText());
        assertEquals("The Apache Software License, Version 2.0", textBlocks[4].getText());

        // here's our specific test
        final WebLink[] links = response.getLinks();
        assertEquals(3, links.length);
        assertEquals("http://maven.apache.org", links[0].getURLString());
        assertEquals("https://www.apache.org/licenses/LICENSE-2.0.txt", links[1].getURLString());
        assertEquals("https://www.apache.org/licenses/LICENSE-2.0.txt", links[1].getText());
    }

    /**
     * A later module of the same build must not download a license text the build already has: the report renders
     * whatever the session-scoped cache holds for the URL.
     */
    @Test
    @InjectMojo(goal = "licenses", pom = "licenses-plugin-config-download.xml")
    void testLicenseContentComesFromSessionCache(LicensesReport mojo) throws Exception {
        readMavenProjectModel(mavenProject, "licenses-plugin-config-download.xml");

        String cachedText = "License text cached earlier in this build (MPIR-586)";
        Map<String, Object> cache = new ConcurrentHashMap<>();
        cache.put(
                LicensesReport.licenseContentCacheKey(new URL("https://www.apache.org/licenses/LICENSE-2.0.txt"), null),
                cachedText);
        mavenSession.getRepositorySession().getData().set(LicensesReport.LICENSE_CONTENT_CACHE_KEY, cache);

        mojo.execute();

        URL reportURL =
                getTestFile("target/licenses-download/licenses.html").toURI().toURL();
        WebResponse response = WEB_CONVERSATION.getResponse(new GetMethodWebRequest(reportURL.toString()));
        assertTrue(response.getText().contains(cachedText), "report should render the cached license text");
        assertEquals(1, cache.size(), "no other URL should have been fetched");
    }

    /**
     * A downloaded license that is an HTML page is linked, and none of its markup is copied into the report.
     */
    @Test
    @InjectMojo(goal = "licenses", pom = "licenses-plugin-config-download.xml")
    void testDownloadedHtmlLicenseIsLinked(LicensesReport mojo) throws Exception {
        readMavenProjectModel(mavenProject, "licenses-plugin-config-download.xml");

        Map<String, Object> cache = new ConcurrentHashMap<>();
        cache.put(
                LicensesReport.licenseContentCacheKey(new URL("https://www.apache.org/licenses/LICENSE-2.0.txt"), null),
                "<!DOCTYPE html><html><head><title>License</title></head>"
                        + "<body><p id=\"downloaded-license-text\">Downloaded license text</p></body></html>");
        mavenSession.getRepositorySession().getData().set(LicensesReport.LICENSE_CONTENT_CACHE_KEY, cache);

        mojo.execute();

        String html = new String(
                Files.readAllBytes(
                        getTestFile("target/licenses-download/licenses.html").toPath()),
                StandardCharsets.UTF_8);
        assertFalse(html.contains("downloaded-license-text"), html);
        assertTrue(html.contains("href=\"https://www.apache.org/licenses/LICENSE-2.0.txt\""), html);
    }

    /**
     * A downloaded plain-text license is shown as text, also when a single line of it looks like markup.
     */
    @Test
    @InjectMojo(goal = "licenses", pom = "licenses-plugin-config-download.xml")
    void testDownloadedTextLicenseKeepsMarkupAsText(LicensesReport mojo) throws Exception {
        readMavenProjectModel(mavenProject, "licenses-plugin-config-download.xml");

        Map<String, Object> cache = new ConcurrentHashMap<>();
        cache.put(
                LicensesReport.licenseContentCacheKey(new URL("https://www.apache.org/licenses/LICENSE-2.0.txt"), null),
                "Plain license<b id=\"downloaded-markup\">text</b>.");
        mavenSession.getRepositorySession().getData().set(LicensesReport.LICENSE_CONTENT_CACHE_KEY, cache);

        mojo.execute();

        String html = new String(
                Files.readAllBytes(
                        getTestFile("target/licenses-download/licenses.html").toPath()),
                StandardCharsets.UTF_8);
        assertFalse(html.contains("<b id="), html);
        assertTrue(html.contains("Plain license&lt;b"), html);
    }

    /**
     * A license that is an HTML file of the project itself is still copied into the report with its markup.
     */
    @Test
    @InjectMojo(goal = "licenses", pom = "licenses-plugin-config-local-html.xml")
    void testLocalHtmlLicenseIsInlined(LicensesReport mojo) throws Exception {
        readMavenProjectModel(mavenProject, "licenses-plugin-config-local-html.xml");
        mavenSession.getRepositorySession().getData().set(LicensesReport.LICENSE_CONTENT_CACHE_KEY, null);

        mojo.execute();

        String html = new String(
                Files.readAllBytes(
                        getTestFile("target/licenses-local-html/licenses.html").toPath()),
                StandardCharsets.UTF_8);
        assertTrue(html.contains("<p id=\"local-license-text\">Local license text in <em>HTML</em></p>"), html);
    }

    /**
     * The first render of a license URL in a build puts its text into the session-scoped cache, under the key later
     * modules will look up. Uses a local license file so the test needs no network.
     */
    @Test
    @InjectMojo(goal = "licenses", pom = "licenses-plugin-config-local.xml")
    @SuppressWarnings("unchecked")
    void testLicenseContentIsCachedForLaterModules(LicensesReport mojo) throws Exception {
        readMavenProjectModel(mavenProject, "licenses-plugin-config-local.xml");
        SessionData sessionData = mavenSession.getRepositorySession().getData();
        sessionData.set(LicensesReport.LICENSE_CONTENT_CACHE_KEY, null);

        mojo.execute();

        Map<String, Object> cache = (Map<String, Object>) sessionData.get(LicensesReport.LICENSE_CONTENT_CACHE_KEY);
        assertNotNull(cache, "the first render should create the session cache");
        URL licenseUrl = new File(mavenProject.getBasedir(), "licenses-local-LICENSE.txt")
                .toURI()
                .toURL();
        String expectedKey = LicensesReport.licenseContentCacheKey(licenseUrl, null);
        assertEquals(1, cache.size(), cache.keySet().toString());
        assertTrue(
                ((String) cache.get(expectedKey)).contains("Local license text for MPIR-586"),
                "cached text should be the license file content");
    }

    /**
     * MPIR-242: a license file in a non-UTF-8 encoding is decoded with licenseFileEncoding. Doxia writes the Cyrillic
     * text as character references, so the report has the same characters whatever the platform encoding is.
     */
    @Test
    @InjectMojo(goal = "licenses", pom = "licenses-plugin-config-encoding.xml")
    void testLicenseFileEncodingIsHonoured(LicensesReport mojo) throws Exception {
        readMavenProjectModel(mavenProject, "licenses-plugin-config-encoding.xml");

        mojo.execute();

        String html = new String(
                Files.readAllBytes(
                        getTestFile("target/licenses-encoding/licenses.html").toPath()),
                StandardCharsets.UTF_8);
        // "Свобода всему коду!"
        assertTrue(
                html.contains("&#x421;&#x432;&#x43e;&#x431;&#x43e;&#x434;&#x430; "
                        + "&#x432;&#x441;&#x435;&#x43c;&#x443; &#x43a;&#x43e;&#x434;&#x443;!"),
                html);
    }
}
