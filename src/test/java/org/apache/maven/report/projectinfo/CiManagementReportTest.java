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

import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

import com.meterware.httpunit.GetMethodWebRequest;
import com.meterware.httpunit.TextBlock;
import com.meterware.httpunit.WebConversation;
import com.meterware.httpunit.WebRequest;
import com.meterware.httpunit.WebResponse;
import org.apache.maven.api.plugin.testing.Basedir;
import org.apache.maven.api.plugin.testing.InjectMojo;
import org.apache.maven.api.plugin.testing.MojoTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.w3c.dom.html.HTMLAnchorElement;

import static org.apache.maven.api.plugin.testing.MojoExtension.getTestFile;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * @author Edwin Punzalan
 * @author <a href="mailto:vincent.siveton@gmail.com">Vincent Siveton</a>
 * @version $Id$
 */
@MojoTest(realRepositorySession = true)
@Basedir("/plugin-configs")
class CiManagementReportTest extends AbstractProjectInfoTest {
    /**
     * WebConversation object
     */
    private static final WebConversation WEB_CONVERSATION = new WebConversation();

    private static final Locale HEBREW = Locale.forLanguageTag("he");

    /**
     * Test report
     *
     * @throws Exception if any
     */
    @Test
    @InjectMojo(goal = "ci-management", pom = "ci-management-plugin-config.xml")
    void testReport(CiManagementReport mojo) throws Exception {
        readMavenProjectModel(mavenProject, "ci-management-plugin-config.xml");
        mojo.execute();

        URL reportURL =
                getTestFile("target/ci-mangement/ci-management.html").toURI().toURL();
        assertNotNull(reportURL);

        // HTTPUnit
        WebRequest request = new GetMethodWebRequest(reportURL.toString());
        WebResponse response = WEB_CONVERSATION.getResponse(request);

        // Basic HTML tests
        assertTrue(response.isHTML());
        assertTrue(response.getContentLength() > 0);

        // Test the Page title
        String expectedTitle = prepareTitle("ci mangement project info", getString("report.ci-management.title"));
        assertEquals(expectedTitle, response.getTitle());

        // Test the texts
        TextBlock[] textBlocks = response.getTextBlocks();
        assertEquals(getString("report.ci-management.name"), textBlocks[1].getText());
        assertEquals(getString("report.ci-management.nocim"), textBlocks[2].getText());
    }

    /**
     * When a ciManagement section is present, test that the correct name and link text are chosen
     * from the 'system' property.
     *
     * @throws Exception if any
     */
    @Test
    @InjectMojo(goal = "ci-management", pom = "ci-management-plugin-with-ci-section-config.xml")
    void testCiNameReport(CiManagementReport mojo) throws Exception {
        readMavenProjectModel(mavenProject, "ci-management-plugin-with-ci-section-config.xml");
        mojo.execute();

        URL reportURL = getTestFile("target/ci-management-with-ci-section/ci-management.html")
                .toURI()
                .toURL();
        assertNotNull(reportURL);

        // HTTPUnit
        WebRequest request = new GetMethodWebRequest(reportURL.toString());
        WebResponse response = WEB_CONVERSATION.getResponse(request);

        // Basic HTML tests
        assertTrue(response.isHTML());
        assertTrue(response.getContentLength() > 0);

        // Test the texts
        TextBlock[] textBlocks = response.getTextBlocks();
        TextBlock textBlock = textBlocks[2];
        assertTrue(textBlock.getText().startsWith("This project uses "));
        assertEquals(3, textBlock.getNode().getChildNodes().getLength());
        HTMLAnchorElement anchor =
                (HTMLAnchorElement) textBlock.getNode().getChildNodes().item(1);
        assertEquals("https://www.jetbrains.com/teamcity/", anchor.getAttribute("href"));
        assertEquals("TeamCity", anchor.getFirstChild().getNodeValue());
    }

    /**
     * A locale without a bundle falls back to the root bundle, not to the JVM default locale. This covers the
     * plexus-i18n path, used when no custom bundle is configured.
     */
    @Test
    @InjectMojo(goal = "ci-management", pom = "ci-management-plugin-config.xml")
    void testLocaleWithoutBundleIgnoresJvmDefault(CiManagementReport mojo) {
        withDefaultLocale(Locale.GERMAN, () -> {
            // the plugin ships no Hebrew bundle
            assertEquals("CI Management", mojo.getName(HEBREW));
            assertEquals("Continuous-Integration", mojo.getName(Locale.GERMAN));
        });
    }

    /**
     * The same holds for a custom bundle.
     */
    @Test
    @InjectMojo(goal = "ci-management", pom = "ci-management-plugin-config.xml")
    void testCustomBundleLocaleWithoutBundleIgnoresJvmDefault(CiManagementReport mojo, @TempDir Path dir)
            throws Exception {
        Path custom = dir.resolve("project-info-reports.properties");
        Files.write(custom, "report.ci-management.name = Custom CI\n".getBytes(StandardCharsets.ISO_8859_1));
        Files.write(
                dir.resolve("project-info-reports_de.properties"),
                "report.ci-management.name = Eigene CI\n".getBytes(StandardCharsets.ISO_8859_1));
        mojo.customBundle = custom.toString();

        withDefaultLocale(Locale.GERMAN, () -> {
            assertEquals("Eigene CI", mojo.getName(Locale.GERMAN));
            assertEquals("Custom CI", mojo.getName(HEBREW));
        });
    }

    private static void withDefaultLocale(Locale locale, Runnable test) {
        Locale jvmDefault = Locale.getDefault();
        try {
            Locale.setDefault(locale);
            test.run();
        } finally {
            Locale.setDefault(jvmDefault);
        }
    }
}
