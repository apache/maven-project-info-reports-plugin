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

import com.meterware.httpunit.GetMethodWebRequest;
import com.meterware.httpunit.TextBlock;
import com.meterware.httpunit.WebConversation;
import com.meterware.httpunit.WebRequest;
import com.meterware.httpunit.WebResponse;
import org.apache.maven.api.plugin.testing.Basedir;
import org.apache.maven.api.plugin.testing.InjectMojo;
import org.apache.maven.api.plugin.testing.MojoTest;
import org.apache.maven.project.MavenProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.apache.maven.api.plugin.testing.MojoExtension.getTestFile;
import static org.apache.maven.api.plugin.testing.MojoExtension.setVariableValueToObject;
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
class IndexReportTest extends AbstractProjectInfoTest {
    /**
     * WebConversation object
     */
    private static final WebConversation WEB_CONVERSATION = new WebConversation();

    /**
     * Test report
     *
     * @throws Exception if any
     */
    @Test
    @InjectMojo(goal = "index", pom = "index-plugin-config.xml")
    void testReport(IndexReport mojo) throws Exception {
        readMavenProjectModel(mavenProject, "index-plugin-config.xml");
        mojo.execute();

        URL reportURL = getTestFile("target/index/index.html").toURI().toURL();
        assertNotNull(reportURL);

        // HTTPUnit
        WebRequest request = new GetMethodWebRequest(reportURL.toString());
        WebResponse response = WEB_CONVERSATION.getResponse(request);

        // Basic HTML tests
        assertTrue(response.isHTML());
        assertTrue(response.getContentLength() > 0);

        // Test the Page title
        // Index does not have a 'name' but 'title' only
        String expectedTitle = prepareTitle("index project info", getString("report.index.title"));
        assertEquals(expectedTitle, response.getTitle());

        // Test the texts
        TextBlock[] textBlocks = response.getTextBlocks();
        assertEquals(getString("report.index.title") + " " + mavenProject.getName(), textBlocks[1].getText());
        assertEquals(getString("report.index.nodescription"), textBlocks[2].getText());
        assertFalse(response.getText().contains(getString("report.index.parent")));
    }

    @Test
    @InjectMojo(goal = "index", pom = "index-plugin-config.xml")
    void linksTheSiteOfAParentOutsideTheReactor(IndexReport mojo) throws Exception {
        readMavenProjectModel(mavenProject, "index-plugin-config.xml");
        MavenProject parent = new MavenProject();
        parent.setName("The Parent");
        parent.setUrl("https://parent.example.org/");
        mavenProject.setParent(parent);
        mojo.execute();

        String report = new String(
                Files.readAllBytes(getTestFile("target/index/index.html").toPath()), StandardCharsets.UTF_8);
        assertTrue(report.contains(getString("report.index.parent") + ": <a"), report);
        assertTrue(report.contains("href=\"https://parent.example.org/\">The Parent</a>"), report);
    }

    @Test
    @InjectMojo(goal = "index", pom = "index-plugin-config.xml")
    void movesAsideForAHandWrittenIndexPage(IndexReport mojo, @TempDir Path site) throws Exception {
        setVariableValueToObject(mojo, "siteDirectory", site.toFile());
        Files.createDirectories(site.resolve("resources/css"));
        Files.createFile(site.resolve("resources/css/index.css"));
        assertEquals("index", mojo.getOutputPath());

        Files.createDirectories(site.resolve("markdown"));
        Files.createFile(site.resolve("markdown/index.md"));
        assertEquals("about", mojo.getOutputPath());
    }
}
